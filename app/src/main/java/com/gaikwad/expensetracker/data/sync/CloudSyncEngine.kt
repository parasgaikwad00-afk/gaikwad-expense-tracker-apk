package com.gaikwad.expensetracker.data.sync

import com.gaikwad.expensetracker.data.AppDatabase
import com.gaikwad.expensetracker.data.model.SyncEntityType
import com.gaikwad.expensetracker.data.model.SyncMetadataEntity
import com.gaikwad.expensetracker.data.model.SyncOperation
import com.gaikwad.expensetracker.data.model.SyncQueueEntity
import com.gaikwad.expensetracker.data.model.SyncedKeyEntity
import com.gaikwad.expensetracker.data.model.buildSyncKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class CloudSyncEngine(
    private val database: AppDatabase,
    private val cloudDataSource: CloudSyncDataSource
) {
    private val syncMutex = Mutex()

    private val _syncState = MutableStateFlow(SyncUiState())
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    suspend fun refreshStatus(user: AuthUser?, isOnline: Boolean) = withContext(Dispatchers.IO) {
        val pendingCount = database.syncDao().getQueueCount()
        val meta = database.syncDao().getMetadataSnapshot()
        _syncState.update { current ->
            val nextPhase = when {
                user == null -> SyncPhase.SIGNED_OUT
                current.phase == SyncPhase.SYNCING -> SyncPhase.SYNCING
                !isOnline -> SyncPhase.OFFLINE
                current.lastError != null -> SyncPhase.ERROR
                pendingCount > 0 -> SyncPhase.SYNCED
                else -> SyncPhase.SYNCED
            }
            current.copy(
                phase = nextPhase,
                userUid = user?.uid,
                userEmail = user?.email,
                userDisplayName = user?.displayName,
                pendingCount = pendingCount,
                isOnline = isOnline,
                lastSyncedAt = meta?.lastSyncedAt ?: current.lastSyncedAt
            )
        }
    }

    fun setAuthInProgress(inProgress: Boolean) {
        _syncState.update { it.copy(isAuthInProgress = inProgress) }
    }

    fun clearError() {
        _syncState.update { current ->
            val fallbackPhase = when {
                current.userUid == null -> SyncPhase.SIGNED_OUT
                !current.isOnline -> SyncPhase.OFFLINE
                else -> SyncPhase.SYNCED
            }
            current.copy(phase = fallbackPhase, lastError = null)
        }
    }

    fun onSignedOut() {
        _syncState.update {
            it.copy(
                phase = SyncPhase.SIGNED_OUT,
                userUid = null,
                userEmail = null,
                userDisplayName = null,
                isAuthInProgress = false,
                lastError = null
            )
        }
    }

    suspend fun syncNow(user: AuthUser?, isOnline: Boolean): Result<Unit> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val syncDao = database.syncDao()
            val pendingBefore = syncDao.getQueueCount()

            if (user == null || user.uid.isBlank()) {
                _syncState.update {
                    it.copy(
                        phase = SyncPhase.SIGNED_OUT,
                        userUid = null,
                        userEmail = null,
                        userDisplayName = null,
                        pendingCount = pendingBefore,
                        isOnline = isOnline
                    )
                }
                return@withContext Result.failure(IllegalStateException("Not signed in"))
            }

            if (!isOnline) {
                _syncState.update {
                    it.copy(
                        phase = SyncPhase.OFFLINE,
                        userUid = user.uid,
                        userEmail = user.email,
                        userDisplayName = user.displayName,
                        pendingCount = pendingBefore,
                        isOnline = false,
                        lastError = null
                    )
                }
                return@withContext Result.failure(IllegalStateException("Device is offline"))
            }

            _syncState.update {
                it.copy(
                    phase = SyncPhase.SYNCING,
                    userUid = user.uid,
                    userEmail = user.email,
                    userDisplayName = user.displayName,
                    pendingCount = pendingBefore,
                    isOnline = true,
                    lastError = null
                )
            }

            try {
                // Step 1: Pull cloud state first so newer remote changes are never clobbered by stale offline edits
                val pullResult = cloudDataSource.pullAll(user.uid)
                val bundle = pullResult.getOrElse { error ->
                    val friendly = extractFriendlyFirestoreError(error)
                    val remaining = syncDao.getQueueCount()
                    syncDao.upsertMetadata(
                        SyncMetadataEntity(
                            id = 1,
                            lastSyncedUid = user.uid,
                            lastSyncedAt = syncDao.getMetadataSnapshot()?.lastSyncedAt,
                            lastError = friendly
                        )
                    )
                    _syncState.update {
                        it.copy(
                            phase = SyncPhase.ERROR,
                            pendingCount = remaining,
                            lastError = friendly
                        )
                    }
                    return@withContext Result.failure(error)
                }

                // Step 2: Reconcile cloud vs local + sync_queue + tombstones (Last-Write-Wins)
                reconcilePull(user.uid, bundle)

                // Step 3: Push remaining queued local creates, winning edits, unpushed local records, and deletes
                val pushFailure = pushPendingQueue(user.uid)
                if (pushFailure != null) {
                    val friendly = extractFriendlyFirestoreError(pushFailure)
                    val remaining = syncDao.getQueueCount()
                    syncDao.upsertMetadata(
                        SyncMetadataEntity(
                            id = 1,
                            lastSyncedUid = user.uid,
                            lastSyncedAt = syncDao.getMetadataSnapshot()?.lastSyncedAt,
                            lastError = friendly
                        )
                    )
                    _syncState.update {
                        it.copy(
                            phase = SyncPhase.ERROR,
                            pendingCount = remaining,
                            lastError = friendly
                        )
                    }
                    return@withContext Result.failure(pushFailure)
                }

                val now = System.currentTimeMillis()
                val remaining = syncDao.getQueueCount()
                syncDao.upsertMetadata(
                    SyncMetadataEntity(
                        id = 1,
                        lastSyncedUid = user.uid,
                        lastSyncedAt = now,
                        lastError = null
                    )
                )
                _syncState.update {
                    it.copy(
                        phase = SyncPhase.SYNCED,
                        pendingCount = remaining,
                        lastSyncedAt = now,
                        lastError = null,
                        skippedCorruptCloudCount = bundle.rejectedCount
                    )
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val friendly = extractFriendlyFirestoreError(e)
                val remaining = syncDao.getQueueCount()
                _syncState.update {
                    it.copy(
                        phase = SyncPhase.ERROR,
                        pendingCount = remaining,
                        lastError = friendly
                    )
                }
                Result.failure(e)
            }
        }
    }

    private suspend fun pushPendingQueue(uid: String): Throwable? {
        val syncDao = database.syncDao()
        val items = syncDao.getAllQueueItems()
        for (item in items) {
            val result: Result<Unit> = when (item.operation) {
                SyncOperation.DELETE -> when (item.entityType) {
                    SyncEntityType.TRANSACTION -> cloudDataSource.deleteTransaction(uid, item.entityId)
                    SyncEntityType.GOAL -> cloudDataSource.deleteGoal(uid, item.entityId)
                    SyncEntityType.SHORTCUT -> cloudDataSource.deleteShortcut(uid, item.entityId)
                    SyncEntityType.CATEGORY_BUDGET -> cloudDataSource.deleteCategoryBudget(uid, item.entityId)
                    else -> Result.success(Unit)
                }
                else -> when (item.entityType) {
                    SyncEntityType.TRANSACTION -> {
                        val tx = database.transactionDao().getTransactionById(item.entityId)
                        if (tx == null) Result.success(Unit) else cloudDataSource.pushTransaction(uid, tx)
                    }
                    SyncEntityType.GOAL -> {
                        val goal = database.savingsGoalDao().getGoalById(item.entityId)
                        if (goal == null) Result.success(Unit) else cloudDataSource.pushGoal(uid, goal)
                    }
                    SyncEntityType.SHORTCUT -> {
                        val shortcut = database.quickShortcutDao().getShortcutById(item.entityId)
                        if (shortcut == null) Result.success(Unit) else cloudDataSource.pushShortcut(uid, shortcut)
                    }
                    SyncEntityType.CATEGORY_BUDGET -> {
                        val budget = database.categoryBudgetDao().getBudgetByCategory(item.entityId)
                        if (budget == null) Result.success(Unit) else cloudDataSource.pushCategoryBudget(uid, budget)
                    }
                    SyncEntityType.SETTINGS -> {
                        val settings = database.appSettingsDao().getSettingsSnapshot()
                        if (settings == null) Result.success(Unit) else cloudDataSource.pushPreferences(uid, settings)
                    }
                    else -> Result.success(Unit)
                }
            }

            if (result.isSuccess) {
                syncDao.deleteQueueItem(item.queueKey)
                val syncedKey = buildSyncedKey(uid, item.entityType, item.entityId)
                if (item.operation == SyncOperation.DELETE) {
                    syncDao.deleteSyncedKey(syncedKey)
                } else {
                    syncDao.deleteTombstone(buildSyncKey(item.entityType, item.entityId))
                    syncDao.upsertSyncedKey(
                        SyncedKeyEntity(
                            syncedKey = syncedKey,
                            userUid = uid,
                            entityType = item.entityType,
                            entityId = item.entityId,
                            lastSyncedVersion = item.localUpdatedAt
                        )
                    )
                }
            } else {
                val err = result.exceptionOrNull() ?: IllegalStateException("Sync push failed")
                syncDao.upsertQueueItem(
                    item.copy(
                        retryCount = item.retryCount + 1,
                        lastError = err.localizedMessage ?: "Sync error"
                    )
                )
                return err
            }
        }
        return null
    }

    private suspend fun reconcilePull(uid: String, bundle: CloudPullBundle): Int {
        val syncDao = database.syncDao()
        val txDao = database.transactionDao()
        val goalDao = database.savingsGoalDao()
        val shortcutDao = database.quickShortcutDao()
        val budgetDao = database.categoryBudgetDao()
        val settingsDao = database.appSettingsDao()

        var enqueuedForUpload = 0
        val now = System.currentTimeMillis()

        // 1. Transactions
        val localTxs = txDao.getAllTransactionsSnapshot().associateBy { it.id }
        val remoteTxIds = bundle.transactions.map { it.id }.toSet()
        for (remote in bundle.transactions) {
            val key = buildSyncKey(SyncEntityType.TRANSACTION, remote.id)
            val queueItem = syncDao.getQueueItem(key)
            val tombstone = syncDao.getTombstone(key)
            val local = localTxs[remote.id]
            when (
                val decision = ConflictResolver.resolveTransaction(
                    local = local,
                    remote = remote,
                    pendingQueueTimestamp = queueItem?.localUpdatedAt,
                    pendingQueueIsDelete = queueItem?.operation == SyncOperation.DELETE,
                    tombstoneDeletedAt = tombstone?.deletedAt
                )
            ) {
                is ConflictDecision.ApplyRemote -> {
                    txDao.insert(decision.entity)
                    syncDao.deleteQueueItem(key)
                    syncDao.deleteTombstone(key)
                    syncDao.upsertSyncedKey(
                        SyncedKeyEntity(
                            syncedKey = buildSyncedKey(uid, SyncEntityType.TRANSACTION, remote.id),
                            userUid = uid,
                            entityType = SyncEntityType.TRANSACTION,
                            entityId = remote.id,
                            lastSyncedVersion = ConflictResolver.effectiveTimestamp(decision.entity)
                        )
                    )
                }
                is ConflictDecision.KeepLocalAndQueuePush -> {
                    syncDao.upsertQueueItem(
                        SyncQueueEntity(
                            queueKey = key,
                            entityType = SyncEntityType.TRANSACTION,
                            entityId = remote.id,
                            operation = SyncOperation.UPSERT,
                            localUpdatedAt = ConflictResolver.effectiveTimestamp(decision.entity),
                            queuedAt = now
                        )
                    )
                    enqueuedForUpload++
                }
                ConflictDecision.KeepDeletedLocally, ConflictDecision.NoOp -> {
                    if (local != null && tombstone == null) {
                        syncDao.upsertSyncedKey(
                            SyncedKeyEntity(
                                syncedKey = buildSyncedKey(uid, SyncEntityType.TRANSACTION, remote.id),
                                userUid = uid,
                                entityType = SyncEntityType.TRANSACTION,
                                entityId = remote.id,
                                lastSyncedVersion = ConflictResolver.effectiveTimestamp(local)
                            )
                        )
                    }
                }
            }
        }
        // Only reconcile deletions when cloud fetch was complete from server and zero docs failed validation
        if (bundle.isComplete && bundle.rejectedCount == 0) {
            val syncedTxKeys = syncDao.getSyncedKeys(uid, SyncEntityType.TRANSACTION)
            for (synced in syncedTxKeys) {
                if (synced.entityId !in remoteTxIds) {
                    val key = buildSyncKey(SyncEntityType.TRANSACTION, synced.entityId)
                    val pending = syncDao.getQueueItem(key)
                    if (pending == null || pending.operation == SyncOperation.DELETE) {
                        txDao.deleteById(synced.entityId)
                        syncDao.deleteSyncedKey(synced.syncedKey)
                    }
                }
            }
            // Any local-only transaction not on server and not synced before -> upload cleanly (never overwrite/delete local)
            val syncedIdSet = syncDao.getSyncedKeys(uid, SyncEntityType.TRANSACTION).map { it.entityId }.toSet()
            for (localTx in localTxs.values) {
                if (localTx.id !in remoteTxIds && localTx.id !in syncedIdSet) {
                    val key = buildSyncKey(SyncEntityType.TRANSACTION, localTx.id)
                    if (syncDao.getQueueItem(key) == null && syncDao.getTombstone(key) == null) {
                        syncDao.upsertQueueItem(
                            SyncQueueEntity(
                                queueKey = key,
                                entityType = SyncEntityType.TRANSACTION,
                                entityId = localTx.id,
                                operation = SyncOperation.UPSERT,
                                localUpdatedAt = ConflictResolver.effectiveTimestamp(localTx),
                                queuedAt = now
                            )
                        )
                        enqueuedForUpload++
                    }
                }
            }
        }

        // 2. Goals
        val localGoals = goalDao.getAllGoalsSnapshot().associateBy { it.id }
        val remoteGoalIds = bundle.goals.map { it.id }.toSet()
        for (remote in bundle.goals) {
            val key = buildSyncKey(SyncEntityType.GOAL, remote.id)
            val queueItem = syncDao.getQueueItem(key)
            val tombstone = syncDao.getTombstone(key)
            val local = localGoals[remote.id]
            when (
                val decision = ConflictResolver.resolveTimestamped(
                    local = local,
                    localUpdatedAt = local?.updatedAt ?: 0L,
                    remote = remote,
                    remoteUpdatedAt = remote.updatedAt,
                    pendingQueueTimestamp = queueItem?.localUpdatedAt,
                    pendingQueueIsDelete = queueItem?.operation == SyncOperation.DELETE,
                    tombstoneDeletedAt = tombstone?.deletedAt
                )
            ) {
                is ConflictDecision.ApplyRemote -> {
                    goalDao.insert(decision.entity)
                    syncDao.deleteQueueItem(key)
                    syncDao.deleteTombstone(key)
                    syncDao.upsertSyncedKey(
                        SyncedKeyEntity(
                            syncedKey = buildSyncedKey(uid, SyncEntityType.GOAL, remote.id),
                            userUid = uid,
                            entityType = SyncEntityType.GOAL,
                            entityId = remote.id,
                            lastSyncedVersion = remote.updatedAt
                        )
                    )
                }
                is ConflictDecision.KeepLocalAndQueuePush -> {
                    syncDao.upsertQueueItem(
                        SyncQueueEntity(
                            queueKey = key,
                            entityType = SyncEntityType.GOAL,
                            entityId = remote.id,
                            operation = SyncOperation.UPSERT,
                            localUpdatedAt = decision.entity.updatedAt,
                            queuedAt = now
                        )
                    )
                    enqueuedForUpload++
                }
                ConflictDecision.KeepDeletedLocally, ConflictDecision.NoOp -> {
                    if (local != null && tombstone == null) {
                        syncDao.upsertSyncedKey(
                            SyncedKeyEntity(
                                syncedKey = buildSyncedKey(uid, SyncEntityType.GOAL, remote.id),
                                userUid = uid,
                                entityType = SyncEntityType.GOAL,
                                entityId = remote.id,
                                lastSyncedVersion = local.updatedAt
                            )
                        )
                    }
                }
            }
        }
        if (bundle.isComplete && bundle.rejectedCount == 0) {
            val syncedGoalKeys = syncDao.getSyncedKeys(uid, SyncEntityType.GOAL)
            for (synced in syncedGoalKeys) {
                if (synced.entityId !in remoteGoalIds) {
                    val key = buildSyncKey(SyncEntityType.GOAL, synced.entityId)
                    val pending = syncDao.getQueueItem(key)
                    if (pending == null || pending.operation == SyncOperation.DELETE) {
                        goalDao.deleteById(synced.entityId)
                        syncDao.deleteSyncedKey(synced.syncedKey)
                    }
                }
            }
            val syncedIdSet = syncDao.getSyncedKeys(uid, SyncEntityType.GOAL).map { it.entityId }.toSet()
            for (localGoal in localGoals.values) {
                if (localGoal.id !in remoteGoalIds && localGoal.id !in syncedIdSet) {
                    val key = buildSyncKey(SyncEntityType.GOAL, localGoal.id)
                    if (syncDao.getQueueItem(key) == null && syncDao.getTombstone(key) == null) {
                        syncDao.upsertQueueItem(
                            SyncQueueEntity(
                                queueKey = key,
                                entityType = SyncEntityType.GOAL,
                                entityId = localGoal.id,
                                operation = SyncOperation.UPSERT,
                                localUpdatedAt = localGoal.updatedAt,
                                queuedAt = now
                            )
                        )
                        enqueuedForUpload++
                    }
                }
            }
        }

        // 3. Shortcuts
        val localShortcuts = shortcutDao.getAllShortcutsSnapshot().associateBy { it.id }
        val remoteShortcutIds = bundle.shortcuts.map { it.id }.toSet()
        for (remote in bundle.shortcuts) {
            val key = buildSyncKey(SyncEntityType.SHORTCUT, remote.id)
            val queueItem = syncDao.getQueueItem(key)
            val tombstone = syncDao.getTombstone(key)
            val local = localShortcuts[remote.id]
            when (
                val decision = ConflictResolver.resolveTimestamped(
                    local = local,
                    localUpdatedAt = local?.updatedAt ?: 0L,
                    remote = remote,
                    remoteUpdatedAt = remote.updatedAt,
                    pendingQueueTimestamp = queueItem?.localUpdatedAt,
                    pendingQueueIsDelete = queueItem?.operation == SyncOperation.DELETE,
                    tombstoneDeletedAt = tombstone?.deletedAt
                )
            ) {
                is ConflictDecision.ApplyRemote -> {
                    shortcutDao.insert(decision.entity)
                    syncDao.deleteQueueItem(key)
                    syncDao.deleteTombstone(key)
                    syncDao.upsertSyncedKey(
                        SyncedKeyEntity(
                            syncedKey = buildSyncedKey(uid, SyncEntityType.SHORTCUT, remote.id),
                            userUid = uid,
                            entityType = SyncEntityType.SHORTCUT,
                            entityId = remote.id,
                            lastSyncedVersion = remote.updatedAt
                        )
                    )
                }
                is ConflictDecision.KeepLocalAndQueuePush -> {
                    syncDao.upsertQueueItem(
                        SyncQueueEntity(
                            queueKey = key,
                            entityType = SyncEntityType.SHORTCUT,
                            entityId = remote.id,
                            operation = SyncOperation.UPSERT,
                            localUpdatedAt = decision.entity.updatedAt,
                            queuedAt = now
                        )
                    )
                    enqueuedForUpload++
                }
                ConflictDecision.KeepDeletedLocally, ConflictDecision.NoOp -> {
                    if (local != null && tombstone == null) {
                        syncDao.upsertSyncedKey(
                            SyncedKeyEntity(
                                syncedKey = buildSyncedKey(uid, SyncEntityType.SHORTCUT, remote.id),
                                userUid = uid,
                                entityType = SyncEntityType.SHORTCUT,
                                entityId = remote.id,
                                lastSyncedVersion = local.updatedAt
                            )
                        )
                    }
                }
            }
        }
        if (bundle.isComplete && bundle.rejectedCount == 0) {
            val syncedShortcutKeys = syncDao.getSyncedKeys(uid, SyncEntityType.SHORTCUT)
            for (synced in syncedShortcutKeys) {
                if (synced.entityId !in remoteShortcutIds) {
                    val key = buildSyncKey(SyncEntityType.SHORTCUT, synced.entityId)
                    val pending = syncDao.getQueueItem(key)
                    if (pending == null || pending.operation == SyncOperation.DELETE) {
                        shortcutDao.deleteById(synced.entityId)
                        syncDao.deleteSyncedKey(synced.syncedKey)
                    }
                }
            }
            val syncedIdSet = syncDao.getSyncedKeys(uid, SyncEntityType.SHORTCUT).map { it.entityId }.toSet()
            for (localShortcut in localShortcuts.values) {
                if (localShortcut.id !in remoteShortcutIds && localShortcut.id !in syncedIdSet) {
                    val key = buildSyncKey(SyncEntityType.SHORTCUT, localShortcut.id)
                    if (syncDao.getQueueItem(key) == null && syncDao.getTombstone(key) == null) {
                        syncDao.upsertQueueItem(
                            SyncQueueEntity(
                                queueKey = key,
                                entityType = SyncEntityType.SHORTCUT,
                                entityId = localShortcut.id,
                                operation = SyncOperation.UPSERT,
                                localUpdatedAt = localShortcut.updatedAt,
                                queuedAt = now
                            )
                        )
                        enqueuedForUpload++
                    }
                }
            }
        }

        // 4. Category Budgets
        val localBudgets = budgetDao.getAllCategoryBudgetsSnapshot().associateBy { it.category }
        val remoteBudgetCats = bundle.categoryBudgets.map { it.category }.toSet()
        for (remote in bundle.categoryBudgets) {
            val key = buildSyncKey(SyncEntityType.CATEGORY_BUDGET, remote.category)
            val queueItem = syncDao.getQueueItem(key)
            val tombstone = syncDao.getTombstone(key)
            val local = localBudgets[remote.category]
            when (
                val decision = ConflictResolver.resolveTimestamped(
                    local = local,
                    localUpdatedAt = local?.updatedAt ?: 0L,
                    remote = remote,
                    remoteUpdatedAt = remote.updatedAt,
                    pendingQueueTimestamp = queueItem?.localUpdatedAt,
                    pendingQueueIsDelete = queueItem?.operation == SyncOperation.DELETE,
                    tombstoneDeletedAt = tombstone?.deletedAt
                )
            ) {
                is ConflictDecision.ApplyRemote -> {
                    budgetDao.insert(decision.entity)
                    syncDao.deleteQueueItem(key)
                    syncDao.deleteTombstone(key)
                    syncDao.upsertSyncedKey(
                        SyncedKeyEntity(
                            syncedKey = buildSyncedKey(uid, SyncEntityType.CATEGORY_BUDGET, remote.category),
                            userUid = uid,
                            entityType = SyncEntityType.CATEGORY_BUDGET,
                            entityId = remote.category,
                            lastSyncedVersion = remote.updatedAt
                        )
                    )
                }
                is ConflictDecision.KeepLocalAndQueuePush -> {
                    syncDao.upsertQueueItem(
                        SyncQueueEntity(
                            queueKey = key,
                            entityType = SyncEntityType.CATEGORY_BUDGET,
                            entityId = remote.category,
                            operation = SyncOperation.UPSERT,
                            localUpdatedAt = decision.entity.updatedAt,
                            queuedAt = now
                        )
                    )
                    enqueuedForUpload++
                }
                ConflictDecision.KeepDeletedLocally, ConflictDecision.NoOp -> {
                    if (local != null && tombstone == null) {
                        syncDao.upsertSyncedKey(
                            SyncedKeyEntity(
                                syncedKey = buildSyncedKey(uid, SyncEntityType.CATEGORY_BUDGET, remote.category),
                                userUid = uid,
                                entityType = SyncEntityType.CATEGORY_BUDGET,
                                entityId = remote.category,
                                lastSyncedVersion = local.updatedAt
                            )
                        )
                    }
                }
            }
        }
        if (bundle.isComplete && bundle.rejectedCount == 0) {
            val syncedBudgetKeys = syncDao.getSyncedKeys(uid, SyncEntityType.CATEGORY_BUDGET)
            for (synced in syncedBudgetKeys) {
                if (synced.entityId !in remoteBudgetCats) {
                    val key = buildSyncKey(SyncEntityType.CATEGORY_BUDGET, synced.entityId)
                    val pending = syncDao.getQueueItem(key)
                    if (pending == null || pending.operation == SyncOperation.DELETE) {
                        budgetDao.deleteByCategory(synced.entityId)
                        syncDao.deleteSyncedKey(synced.syncedKey)
                    }
                }
            }
            val syncedIdSet = syncDao.getSyncedKeys(uid, SyncEntityType.CATEGORY_BUDGET).map { it.entityId }.toSet()
            for (localBudget in localBudgets.values) {
                if (localBudget.category !in remoteBudgetCats && localBudget.category !in syncedIdSet) {
                    val key = buildSyncKey(SyncEntityType.CATEGORY_BUDGET, localBudget.category)
                    if (syncDao.getQueueItem(key) == null && syncDao.getTombstone(key) == null) {
                        syncDao.upsertQueueItem(
                            SyncQueueEntity(
                                queueKey = key,
                                entityType = SyncEntityType.CATEGORY_BUDGET,
                                entityId = localBudget.category,
                                operation = SyncOperation.UPSERT,
                                localUpdatedAt = localBudget.updatedAt,
                                queuedAt = now
                            )
                        )
                        enqueuedForUpload++
                    }
                }
            }
        }

        // 5. Non-sensitive Settings (never overwrite PIN / lock state)
        val localSettings = settingsDao.getSettingsSnapshot()
        if (bundle.preferences != null) {
            val prefsKey = buildSyncKey(SyncEntityType.SETTINGS, "preferences")
            val decision = ConflictResolver.resolvePreferences(localSettings, bundle.preferences)
            if (decision is ConflictDecision.ApplyRemote) {
                AppDatabase.ensureDefaultSettings(database)
                settingsDao.updateSyncablePreferences(
                    trackerName = decision.entity.trackerName,
                    currency = decision.entity.currency,
                    monthlyBudgetINR = decision.entity.monthlyBudgetINR,
                    privacyMode = decision.entity.privacyMode,
                    selectedTheme = decision.entity.selectedTheme,
                    updatedAt = decision.entity.clientUpdatedAt
                )
                syncDao.deleteQueueItem(prefsKey)
            }
        } else if (localSettings != null && bundle.isComplete) {
            // Upload initial preferences if cloud has none yet
            val key = buildSyncKey(SyncEntityType.SETTINGS, "preferences")
            if (syncDao.getQueueItem(key) == null) {
                syncDao.upsertQueueItem(
                    SyncQueueEntity(
                        queueKey = key,
                        entityType = SyncEntityType.SETTINGS,
                        entityId = "preferences",
                        operation = SyncOperation.UPSERT,
                        localUpdatedAt = localSettings.updatedAt,
                        queuedAt = now
                    )
                )
                enqueuedForUpload++
            }
        }

        return enqueuedForUpload
    }

    private fun buildSyncedKey(uid: String, entityType: String, entityId: String): String {
        return "$uid:$entityType:$entityId"
    }
}

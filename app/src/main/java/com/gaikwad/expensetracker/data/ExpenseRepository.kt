package com.gaikwad.expensetracker.data

import androidx.room.withTransaction
import com.gaikwad.expensetracker.data.dao.AppSettingsDao
import com.gaikwad.expensetracker.data.dao.CategoryBudgetDao
import com.gaikwad.expensetracker.data.dao.QuickShortcutDao
import com.gaikwad.expensetracker.data.dao.SavingsGoalDao
import com.gaikwad.expensetracker.data.dao.SyncDao
import com.gaikwad.expensetracker.data.dao.TransactionDao
import com.gaikwad.expensetracker.data.dao.UpiDetectionDao
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.PaymentMethods
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.SyncEntityType
import com.gaikwad.expensetracker.data.model.SyncOperation
import com.gaikwad.expensetracker.data.model.SyncQueueEntity
import com.gaikwad.expensetracker.data.model.SyncTombstoneEntity
import com.gaikwad.expensetracker.data.model.SyncedKeyEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionStatus
import com.gaikwad.expensetracker.data.model.buildSyncKey
import com.gaikwad.expensetracker.upi.ParsedUpiTransaction
import com.gaikwad.expensetracker.util.FinancialBackupPayload
import com.gaikwad.expensetracker.util.PinSecurity
import com.gaikwad.expensetracker.util.PinVerifyResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

class ExpenseRepository(
    private val database: AppDatabase,
    private val transactionDao: TransactionDao = database.transactionDao(),
    private val goalDao: SavingsGoalDao = database.savingsGoalDao(),
    private val shortcutDao: QuickShortcutDao = database.quickShortcutDao(),
    private val budgetDao: CategoryBudgetDao = database.categoryBudgetDao(),
    private val settingsDao: AppSettingsDao = database.appSettingsDao(),
    private val syncDao: SyncDao = database.syncDao(),
    private val upiDetectionDao: UpiDetectionDao = database.upiDetectionDao()
) {
    private val upiDedupeMutex = Mutex()

    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    val allGoals: Flow<List<SavingsGoalEntity>> = goalDao.getAllGoals()
    val allShortcuts: Flow<List<QuickShortcutEntity>> = shortcutDao.getAllShortcuts()
    val allCategoryBudgets: Flow<List<CategoryBudgetEntity>> = budgetDao.getAllCategoryBudgets()
    val appSettings: Flow<AppSettingsEntity?> = settingsDao.getSettings()
    val pendingSyncCount: Flow<Int> = syncDao.observeQueueCount()
    val pendingUpiDetections: Flow<List<UpiDetectionEntity>> = upiDetectionDao.observePendingDetections()
    val upiDetectionHistory: Flow<List<UpiDetectionEntity>> = upiDetectionDao.observeDetectionHistory()

    suspend fun getPendingSyncQueue(): List<SyncQueueEntity> = withContext(Dispatchers.IO) {
        syncDao.getAllQueueItems()
    }

    suspend fun getTransactionById(id: String): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getTransactionById(id)
    }

    private suspend fun enqueueUpsert(entityType: String, entityId: String, localUpdatedAt: Long) {
        val key = buildSyncKey(entityType, entityId)
        syncDao.deleteTombstone(key)
        syncDao.upsertQueueItem(
            SyncQueueEntity(
                queueKey = key,
                entityType = entityType,
                entityId = entityId,
                operation = SyncOperation.UPSERT,
                localUpdatedAt = localUpdatedAt,
                queuedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun enqueueDelete(entityType: String, entityId: String) {
        val now = System.currentTimeMillis()
        val key = buildSyncKey(entityType, entityId)
        syncDao.upsertTombstone(
            SyncTombstoneEntity(
                tombstoneKey = key,
                entityType = entityType,
                entityId = entityId,
                deletedAt = now
            )
        )
        syncDao.upsertQueueItem(
            SyncQueueEntity(
                queueKey = key,
                entityType = entityType,
                entityId = entityId,
                operation = SyncOperation.DELETE,
                localUpdatedAt = now,
                queuedAt = now
            )
        )
    }

    suspend fun upsertTransaction(
        transaction: TransactionEntity,
        isEdit: Boolean
    ): TransactionEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = if (isEdit) transactionDao.getTransactionById(transaction.id) else null
        val toSave = transaction.copy(
            receiptImage = transaction.receiptImage ?: existing?.receiptImage,
            createdAt = existing?.createdAt ?: transaction.createdAt,
            updatedAt = if (isEdit) now else null
        )
        transactionDao.insert(toSave)
        enqueueUpsert(SyncEntityType.TRANSACTION, toSave.id, toSave.updatedAt ?: toSave.createdAt)
        toSave
    }

    suspend fun insertTransaction(transaction: TransactionEntity) = withContext(Dispatchers.IO) {
        transactionDao.insert(transaction)
        enqueueUpsert(
            SyncEntityType.TRANSACTION,
            transaction.id,
            transaction.updatedAt ?: transaction.createdAt
        )
    }

    suspend fun updateTransaction(transaction: TransactionEntity) = withContext(Dispatchers.IO) {
        val updated = if (transaction.updatedAt == null) {
            transaction.copy(updatedAt = System.currentTimeMillis())
        } else {
            transaction
        }
        transactionDao.update(updated)
        enqueueUpsert(SyncEntityType.TRANSACTION, updated.id, updated.updatedAt ?: updated.createdAt)
    }

    suspend fun deleteTransaction(id: String) = withContext(Dispatchers.IO) {
        transactionDao.deleteById(id)
        enqueueDelete(SyncEntityType.TRANSACTION, id)
    }

    suspend fun insertGoal(goal: SavingsGoalEntity) = withContext(Dispatchers.IO) {
        val stamped = if (goal.updatedAt == 0L) goal.copy(updatedAt = System.currentTimeMillis()) else goal
        goalDao.insert(stamped)
        enqueueUpsert(SyncEntityType.GOAL, stamped.id, stamped.updatedAt)
    }

    suspend fun updateGoal(goal: SavingsGoalEntity) = withContext(Dispatchers.IO) {
        val stamped = goal.copy(updatedAt = System.currentTimeMillis())
        goalDao.update(stamped)
        enqueueUpsert(SyncEntityType.GOAL, stamped.id, stamped.updatedAt)
    }

    suspend fun deleteGoal(id: String) = withContext(Dispatchers.IO) {
        goalDao.deleteById(id)
        enqueueDelete(SyncEntityType.GOAL, id)
    }

    suspend fun addMoneyToGoal(id: String, amount: Double) = withContext(Dispatchers.IO) {
        val currentGoals = goalDao.getAllGoals().firstOrNull() ?: emptyList()
        val target = currentGoals.find { it.id == id } ?: return@withContext
        val now = System.currentTimeMillis()
        val updated = target.copy(savedINR = target.savedINR + amount, updatedAt = now)
        goalDao.update(updated)
        enqueueUpsert(SyncEntityType.GOAL, updated.id, now)
    }

    suspend fun insertShortcut(shortcut: QuickShortcutEntity) = withContext(Dispatchers.IO) {
        val stamped = if (shortcut.updatedAt == 0L) shortcut.copy(updatedAt = System.currentTimeMillis()) else shortcut
        shortcutDao.insert(stamped)
        enqueueUpsert(SyncEntityType.SHORTCUT, stamped.id, stamped.updatedAt)
    }

    suspend fun deleteShortcut(id: String) = withContext(Dispatchers.IO) {
        shortcutDao.deleteById(id)
        enqueueDelete(SyncEntityType.SHORTCUT, id)
    }

    suspend fun setCategoryBudget(category: String, amount: Double) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        budgetDao.insert(CategoryBudgetEntity(category, amount, now))
        enqueueUpsert(SyncEntityType.CATEGORY_BUDGET, category, now)
    }

    suspend fun deleteCategoryBudget(category: String) = withContext(Dispatchers.IO) {
        budgetDao.deleteByCategory(category)
        enqueueDelete(SyncEntityType.CATEGORY_BUDGET, category)
    }

    suspend fun updateSettings(settings: AppSettingsEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val stamped = if (settings.updatedAt == 0L) settings.copy(updatedAt = now) else settings
        settingsDao.insertOrUpdate(stamped)
        enqueueUpsert(SyncEntityType.SETTINGS, "preferences", stamped.updatedAt)
    }

    suspend fun setPrivacyMode(enabled: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        AppDatabase.ensureDefaultSettings(database)
        settingsDao.setPrivacyMode(enabled, now)
        enqueueUpsert(SyncEntityType.SETTINGS, "preferences", now)
    }

    suspend fun setCurrency(currencyCode: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        AppDatabase.ensureDefaultSettings(database)
        settingsDao.setCurrency(currencyCode, now)
        enqueueUpsert(SyncEntityType.SETTINGS, "preferences", now)
    }

    suspend fun setMonthlyBudget(amountINR: Double) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        AppDatabase.ensureDefaultSettings(database)
        settingsDao.setMonthlyBudget(amountINR, now)
        enqueueUpsert(SyncEntityType.SETTINGS, "preferences", now)
    }

    suspend fun setUpiDetectionEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        AppDatabase.ensureDefaultSettings(database)
        settingsDao.setUpiDetectionEnabled(enabled)
    }

    suspend fun setBiometricEnabled(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        AppDatabase.ensureDefaultSettings(database)
        if (enabled) {
            val current = settingsDao.getSettingsSnapshot()
            if (current?.pinHash.isNullOrBlank()) {
                return@withContext false
            }
        }
        settingsDao.setBiometricEnabled(enabled)
        true
    }

    suspend fun isUpiDetectionEnabled(): Boolean = withContext(Dispatchers.IO) {
        settingsDao.getSettingsSnapshot()?.upiDetectionEnabled == true
    }

    /**
     * Records a parsed UPI transaction into the unconfirmed queue (upi_detections) ONLY if
     * it passes primary UPI Ref ID deduplication and fallback amount/counterparty/time-window checks.
     * Unconfirmed detections are NEVER automatically saved to the transactions ledger.
     */
    suspend fun recordParsedUpiDetectionIfUnique(parsed: ParsedUpiTransaction): UpiDetectionEntity? =
        upiDedupeMutex.withLock {
            withContext(Dispatchers.IO) {
                val normRef = parsed.upiRefId?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotEmpty() }
                if (normRef != null) {
                    if (upiDetectionDao.findByUpiRefId(normRef) != null) return@withContext null
                }
                if (upiDetectionDao.findByFingerprint(parsed.dedupeFingerprint) != null) {
                    return@withContext null
                }

                val windowMs = 180_000L // 3-minute duplicate notification guard window
                val normParty = parsed.counterparty.trim().lowercase(Locale.US)
                val nearbyDetection = upiDetectionDao.findRecentMatchingFallback(
                    type = parsed.type,
                    minAmount = parsed.amountINR - 0.01,
                    maxAmount = parsed.amountINR + 0.01,
                    counterpartyLower = normParty,
                    windowStartMillis = parsed.detectedAt - windowMs,
                    windowEndMillis = parsed.detectedAt + windowMs
                )
                if (nearbyDetection != null) return@withContext null

                // Cross-check confirmed transactions to avoid duplicating already recorded UPI Ref IDs
                val existingTransactions = transactionDao.getAllTransactionsSnapshot()
                if (normRef != null) {
                    val hasRefMatch = existingTransactions.any { tx ->
                        tx.notes?.contains("UPI Ref: $normRef", ignoreCase = true) == true
                    }
                    if (hasRefMatch) return@withContext null
                }
                val hasRecentConfirmedMatch = existingTransactions.any { tx ->
                    tx.type == parsed.type &&
                        tx.paymentMethod == PaymentMethods.UPI &&
                        abs(tx.amountINR - parsed.amountINR) < 0.01 &&
                        tx.date == parsed.transactionDate &&
                        abs(tx.createdAt - parsed.detectedAt) <= windowMs &&
                        tx.title.contains(parsed.counterparty, ignoreCase = true)
                }
                if (hasRecentConfirmedMatch) return@withContext null

                val entity = parsed.toEntity()
                upiDetectionDao.insert(entity)
                entity
            }
        }

    suspend fun confirmUpiDetection(
        detectionId: String,
        title: String,
        amountINR: Double,
        type: String,
        category: String,
        date: String,
        notes: String?
    ): TransactionEntity? = withContext(Dispatchers.IO) {
        database.withTransaction {
            val detection = upiDetectionDao.getById(detectionId) ?: return@withTransaction null
            if (detection.status != UpiDetectionStatus.PENDING) return@withTransaction null

            val now = System.currentTimeMillis()
            val refTag = detection.upiRefId?.let { "UPI Ref: $it" }
            val sourceTag = "Detected via ${detection.appName} (${detection.transactionTime})"
            val mergedNotes = listOfNotNull(
                notes?.trim()?.takeIf { it.isNotEmpty() },
                sourceTag,
                refTag
            ).distinct().joinToString(" • ")

            val tx = TransactionEntity(
                id = "tx_upi_${now}_${UUID.randomUUID().toString().take(5)}",
                title = title.trim().ifBlank { detection.suggestedTitle },
                amountINR = amountINR,
                type = type,
                category = category,
                paymentMethod = PaymentMethods.UPI,
                date = date.trim().ifBlank { detection.transactionDate },
                recurringMonthly = false,
                notes = mergedNotes,
                taxDeductible = false,
                reimbursable = false,
                createdAt = detection.detectedAt.takeIf { it > 0L } ?: now,
                updatedAt = null
            )
            transactionDao.insert(tx)
            enqueueUpsert(SyncEntityType.TRANSACTION, tx.id, tx.updatedAt ?: tx.createdAt)
            upiDetectionDao.updateStatus(
                id = detectionId,
                status = UpiDetectionStatus.CONFIRMED,
                confirmedTransactionId = tx.id,
                resolvedAt = now
            )
            tx
        }
    }

    suspend fun dismissUpiDetection(detectionId: String) = withContext(Dispatchers.IO) {
        val detection = upiDetectionDao.getById(detectionId) ?: return@withContext
        if (detection.status != UpiDetectionStatus.PENDING) return@withContext
        upiDetectionDao.updateStatus(
            id = detectionId,
            status = UpiDetectionStatus.DISMISSED,
            confirmedTransactionId = null,
            resolvedAt = System.currentTimeMillis()
        )
    }

    suspend fun clearResolvedUpiHistory() = withContext(Dispatchers.IO) {
        upiDetectionDao.clearResolvedHistory()
    }

    suspend fun setAppLocked(locked: Boolean) = withContext(Dispatchers.IO) {
        AppDatabase.ensureDefaultSettings(database)
        settingsDao.setLocked(locked)
    }

    suspend fun enforceStartupLockIfPinSet(): AppSettingsEntity = withContext(Dispatchers.IO) {
        AppDatabase.ensureDefaultSettings(database)
        val settings = settingsDao.getSettingsSnapshot() ?: AppSettingsEntity()
        if (!settings.pinHash.isNullOrBlank() && !settings.isLocked) {
            settingsDao.setLocked(true)
            settings.copy(isLocked = true)
        } else {
            settings
        }
    }

    suspend fun setPin(pin: String): Boolean = withContext(Dispatchers.IO) {
        if (!PinSecurity.isValidPinFormat(pin)) return@withContext false
        AppDatabase.ensureDefaultSettings(database)
        val salt = PinSecurity.generateSalt()
        val hash = PinSecurity.hashPin(pin, salt)
        settingsDao.setPin(salt, hash)
        settingsDao.setLocked(false)
        true
    }

    suspend fun removePin(): Boolean = withContext(Dispatchers.IO) {
        AppDatabase.ensureDefaultSettings(database)
        settingsDao.setPin(null, null)
        settingsDao.setLocked(false)
        settingsDao.setBiometricEnabled(false)
        true
    }

    suspend fun verifyPinDetailed(
        pin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinVerifyResult = withContext(Dispatchers.IO) {
        val settings = settingsDao.getSettingsSnapshot()
            ?: return@withContext PinVerifyResult.NoPinConfigured
        val salt = settings.pinSalt
        val expectedHash = settings.pinHash
        if (salt.isNullOrBlank() || expectedHash.isNullOrBlank()) {
            return@withContext PinVerifyResult.NoPinConfigured
        }

        if (settings.pinLockoutUntilMillis > nowMillis) {
            return@withContext PinVerifyResult.LockedOut(
                remainingMillis = settings.pinLockoutUntilMillis - nowMillis
            )
        }

        val isMatch = PinSecurity.verifyHash(pin, salt, expectedHash)
        if (isMatch) {
            if (PinSecurity.needsRehash(expectedHash)) {
                val upgradedSalt = PinSecurity.generateSalt()
                val upgradedHash = PinSecurity.hashPin(pin, upgradedSalt)
                settingsDao.setPin(upgradedSalt, upgradedHash)
            } else if (settings.failedPinAttempts > 0 || settings.pinLockoutUntilMillis > 0L) {
                settingsDao.updatePinAttempts(0, 0L)
            }
            settingsDao.setLocked(false)
            PinVerifyResult.Success
        } else {
            val newAttempts = settings.failedPinAttempts + 1
            val lockoutDuration = PinSecurity.computeLockoutDurationMillis(newAttempts)
            val lockoutUntil = if (lockoutDuration > 0L) nowMillis + lockoutDuration else 0L
            settingsDao.updatePinAttempts(newAttempts, lockoutUntil)
            if (lockoutDuration > 0L) {
                PinVerifyResult.LockedOut(remainingMillis = lockoutDuration)
            } else {
                PinVerifyResult.InvalidPin(
                    failedAttempts = newAttempts,
                    attemptsRemainingBeforeLockout = (PinSecurity.MAX_ATTEMPTS_BEFORE_LOCKOUT - newAttempts).coerceAtLeast(0)
                )
            }
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        return verifyPinDetailed(pin) is PinVerifyResult.Success
    }

    suspend fun restoreBackup(
        payload: FinancialBackupPayload,
        replaceExisting: Boolean
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            if (replaceExisting) {
                val oldTxs = transactionDao.getAllTransactionsSnapshot()
                val oldGoals = goalDao.getAllGoalsSnapshot()
                val oldShortcuts = shortcutDao.getAllShortcutsSnapshot()
                val oldBudgets = budgetDao.getAllCategoryBudgetsSnapshot()

                val newTxIds = payload.transactions.map { it.id }.toSet()
                val newGoalIds = payload.savingsGoals.map { it.id }.toSet()
                val newShortcutIds = payload.quickShortcuts.map { it.id }.toSet()
                val newBudgetCats = payload.categoryBudgets.map { it.category }.toSet()

                oldTxs.filter { it.id !in newTxIds }.forEach { enqueueDelete(SyncEntityType.TRANSACTION, it.id) }
                oldGoals.filter { it.id !in newGoalIds }.forEach { enqueueDelete(SyncEntityType.GOAL, it.id) }
                oldShortcuts.filter { it.id !in newShortcutIds }.forEach { enqueueDelete(SyncEntityType.SHORTCUT, it.id) }
                oldBudgets.filter { it.category !in newBudgetCats }.forEach { enqueueDelete(SyncEntityType.CATEGORY_BUDGET, it.category) }

                transactionDao.deleteAll()
                goalDao.deleteAll()
                shortcutDao.deleteAll()
                budgetDao.deleteAll()
            }

            if (payload.transactions.isNotEmpty()) {
                transactionDao.insertAll(payload.transactions)
                payload.transactions.forEach { tx ->
                    enqueueUpsert(SyncEntityType.TRANSACTION, tx.id, tx.updatedAt ?: tx.createdAt)
                }
            }
            if (payload.savingsGoals.isNotEmpty()) {
                val stampedGoals = payload.savingsGoals.map { g ->
                    if (g.updatedAt == 0L) g.copy(updatedAt = now) else g
                }
                goalDao.insertAll(stampedGoals)
                stampedGoals.forEach { g -> enqueueUpsert(SyncEntityType.GOAL, g.id, g.updatedAt) }
            }
            if (payload.quickShortcuts.isNotEmpty()) {
                val stampedShortcuts = payload.quickShortcuts.map { s ->
                    if (s.updatedAt == 0L) s.copy(updatedAt = now) else s
                }
                shortcutDao.insertAll(stampedShortcuts)
                stampedShortcuts.forEach { s -> enqueueUpsert(SyncEntityType.SHORTCUT, s.id, s.updatedAt) }
            }
            if (payload.categoryBudgets.isNotEmpty()) {
                val stampedBudgets = payload.categoryBudgets.map { b ->
                    if (b.updatedAt == 0L) b.copy(updatedAt = now) else b
                }
                budgetDao.insertAll(stampedBudgets)
                stampedBudgets.forEach { b -> enqueueUpsert(SyncEntityType.CATEGORY_BUDGET, b.category, b.updatedAt) }
            }

            // Preserve local PIN security unconditionally; restore only display/budget settings
            AppDatabase.ensureDefaultSettings(database)
            settingsDao.updateSyncablePreferences(
                trackerName = payload.trackerName,
                currency = payload.currency,
                monthlyBudgetINR = payload.monthlyBudgetINR,
                privacyMode = payload.privacyMode,
                selectedTheme = payload.selectedTheme,
                updatedAt = now
            )
            enqueueUpsert(SyncEntityType.SETTINGS, "preferences", now)
        }
    }

    suspend fun getSnapshotForExport(): ExportSnapshot = withContext(Dispatchers.IO) {
        AppDatabase.ensureDefaultSettings(database)
        ExportSnapshot(
            settings = settingsDao.getSettingsSnapshot() ?: AppSettingsEntity(),
            transactions = transactionDao.getAllTransactionsSnapshot(),
            goals = goalDao.getAllGoalsSnapshot(),
            shortcuts = shortcutDao.getAllShortcutsSnapshot(),
            categoryBudgets = budgetDao.getAllCategoryBudgetsSnapshot()
        )
    }

    suspend fun resetDemoData() = withContext(Dispatchers.IO) {
        database.withTransaction {
            val oldTxs = transactionDao.getAllTransactionsSnapshot()
            val oldGoals = goalDao.getAllGoalsSnapshot()
            val oldShortcuts = shortcutDao.getAllShortcutsSnapshot()
            val oldBudgets = budgetDao.getAllCategoryBudgetsSnapshot()

            oldTxs.forEach { enqueueDelete(SyncEntityType.TRANSACTION, it.id) }
            oldGoals.forEach { enqueueDelete(SyncEntityType.GOAL, it.id) }
            oldShortcuts.forEach { enqueueDelete(SyncEntityType.SHORTCUT, it.id) }
            oldBudgets.forEach { enqueueDelete(SyncEntityType.CATEGORY_BUDGET, it.category) }

            transactionDao.deleteAll()
            goalDao.deleteAll()
            shortcutDao.deleteAll()
            budgetDao.deleteAll()
            AppDatabase.ensureDefaultSettings(database)
            AppDatabase.populateDemoContent(database)

            transactionDao.getAllTransactionsSnapshot().forEach {
                enqueueUpsert(SyncEntityType.TRANSACTION, it.id, it.updatedAt ?: it.createdAt)
            }
            goalDao.getAllGoalsSnapshot().forEach {
                enqueueUpsert(SyncEntityType.GOAL, it.id, it.updatedAt)
            }
            shortcutDao.getAllShortcutsSnapshot().forEach {
                enqueueUpsert(SyncEntityType.SHORTCUT, it.id, it.updatedAt)
            }
            budgetDao.getAllCategoryBudgetsSnapshot().forEach {
                enqueueUpsert(SyncEntityType.CATEGORY_BUDGET, it.category, it.updatedAt)
            }
        }
    }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.getAllTransactionsSnapshot().forEach { enqueueDelete(SyncEntityType.TRANSACTION, it.id) }
            goalDao.getAllGoalsSnapshot().forEach { enqueueDelete(SyncEntityType.GOAL, it.id) }
            shortcutDao.getAllShortcutsSnapshot().forEach { enqueueDelete(SyncEntityType.SHORTCUT, it.id) }
            budgetDao.getAllCategoryBudgetsSnapshot().forEach { enqueueDelete(SyncEntityType.CATEGORY_BUDGET, it.category) }

            transactionDao.deleteAll()
            goalDao.deleteAll()
            shortcutDao.deleteAll()
            budgetDao.deleteAll()
        }
    }

    suspend fun resetAppSecurityAndData() = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.deleteAll()
            goalDao.deleteAll()
            shortcutDao.deleteAll()
            budgetDao.deleteAll()
            upiDetectionDao.deleteAll()
            syncDao.clearQueue()
            syncDao.clearTombstones()
            AppDatabase.ensureDefaultSettings(database)
            settingsDao.setPin(null, null)
            settingsDao.setLocked(false)
            settingsDao.setBiometricEnabled(false)
        }
    }
}

data class ExportSnapshot(
    val settings: AppSettingsEntity,
    val transactions: List<TransactionEntity>,
    val goals: List<SavingsGoalEntity>,
    val shortcuts: List<QuickShortcutEntity>,
    val categoryBudgets: List<CategoryBudgetEntity>
)

package com.gaikwad.expensetracker.data.sync

import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations

enum class SyncPhase(val label: String) {
    SIGNED_OUT("Local Only"),
    OFFLINE("Offline"),
    SYNCING("Syncing"),
    SYNCED("Synced"),
    ERROR("Sync Error")
}

data class SyncUiState(
    val phase: SyncPhase = SyncPhase.SIGNED_OUT,
    val userUid: String? = null,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val pendingCount: Int = 0,
    val isOnline: Boolean = true,
    val isAuthInProgress: Boolean = false,
    val lastSyncedAt: Long? = null,
    val lastError: String? = null,
    val skippedCorruptCloudCount: Int = 0
)

data class CloudPreferencesRecord(
    val trackerName: String,
    val currency: String,
    val monthlyBudgetINR: Double,
    val privacyMode: Boolean,
    val selectedTheme: String,
    val clientUpdatedAt: Long
)

data class CloudPullBundle(
    val transactions: List<TransactionEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val shortcuts: List<QuickShortcutEntity> = emptyList(),
    val categoryBudgets: List<CategoryBudgetEntity> = emptyList(),
    val preferences: CloudPreferencesRecord? = null,
    val rejectedCount: Int = 0,
    val isComplete: Boolean = true
)

object CategorySlugCodec {
    private val validIdRegex = Regex("^[a-zA-Z0-9_-]{1,128}$")

    fun toDocId(category: String): String {
        val trimmed = category.trim()
        val slug = trimmed.lowercase()
            .replace("&", "and")
            .replace("/", "_")
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(64)
        val hashSuffix = trimmed.hashCode().toUInt().toString(16)
        val candidate = if (slug.isNotEmpty()) "${slug}_$hashSuffix" else "cat_$hashSuffix"
        return if (validIdRegex.matches(candidate)) candidate else "cat_$hashSuffix"
    }

    fun isValidDocId(id: String): Boolean = validIdRegex.matches(id)
}

object CloudSyncValidator {
    fun validateAndMapTransaction(docId: String, data: Map<String, Any?>): TransactionEntity? {
        if (!CategorySlugCodec.isValidDocId(docId)) return null
        val title = (data["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 160 } ?: return null
        val amountINR = (data["amountINR"] as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it > 0.0 && it <= 100_000_000.0 } ?: return null
        val type = (data["type"] as? String)?.takeIf { it == "expense" || it == "income" } ?: return null
        val category = (data["category"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 } ?: return null
        val paymentMethod = (data["paymentMethod"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 } ?: return null
        val date = (data["date"] as? String)?.trim()?.takeIf { ExpenseCalculations.isValidIsoDate(it) } ?: return null
        val createdAt = (data["createdAt"] as? Number)?.toLong()?.takeIf { it > 0L } ?: return null
        val clientUpdatedAt = (data["clientUpdatedAt"] as? Number)?.toLong()?.takeIf { it > 0L } ?: return null
        val recurringMonthly = data["recurringMonthly"] as? Boolean ?: false
        val notes = (data["notes"] as? String)?.take(1000)
        val taxDeductible = data["taxDeductible"] as? Boolean ?: false
        val reimbursable = data["reimbursable"] as? Boolean ?: false

        return TransactionEntity(
            id = docId,
            title = title,
            amountINR = amountINR,
            type = type,
            category = category,
            paymentMethod = paymentMethod,
            date = date,
            recurringMonthly = recurringMonthly,
            notes = notes,
            receiptImage = null,
            taxDeductible = taxDeductible,
            reimbursable = reimbursable,
            createdAt = createdAt,
            updatedAt = if (clientUpdatedAt > createdAt) clientUpdatedAt else null
        )
    }

    fun validateAndMapGoal(docId: String, data: Map<String, Any?>): SavingsGoalEntity? {
        if (!CategorySlugCodec.isValidDocId(docId)) return null
        val name = (data["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 120 } ?: return null
        val targetINR = (data["targetINR"] as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it > 0.0 && it <= 1_000_000_000.0 } ?: return null
        val savedINR = (data["savedINR"] as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it >= 0.0 && it <= 1_000_000_000.0 } ?: return null
        val deadline = (data["deadline"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 20 }
        val color = (data["color"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 20 } ?: "#10B981"
        val clientUpdatedAt = (data["clientUpdatedAt"] as? Number)?.toLong()?.takeIf { it >= 0L } ?: return null

        return SavingsGoalEntity(
            id = docId,
            name = name,
            targetINR = targetINR,
            savedINR = savedINR,
            deadline = deadline,
            color = color,
            updatedAt = clientUpdatedAt
        )
    }

    fun validateAndMapShortcut(docId: String, data: Map<String, Any?>): QuickShortcutEntity? {
        if (!CategorySlugCodec.isValidDocId(docId)) return null
        val label = (data["label"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 } ?: return null
        val amountINR = (data["amountINR"] as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it > 0.0 && it <= 100_000_000.0 } ?: return null
        val category = (data["category"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 } ?: return null
        val paymentMethod = (data["paymentMethod"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 } ?: return null
        val clientUpdatedAt = (data["clientUpdatedAt"] as? Number)?.toLong()?.takeIf { it >= 0L } ?: return null

        return QuickShortcutEntity(
            id = docId,
            label = label,
            amountINR = amountINR,
            category = category,
            paymentMethod = paymentMethod,
            updatedAt = clientUpdatedAt
        )
    }

    fun validateAndMapCategoryBudget(data: Map<String, Any?>): CategoryBudgetEntity? {
        val category = (data["category"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 } ?: return null
        val budgetINR = (data["budgetINR"] as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it > 0.0 && it <= 1_000_000_000.0 } ?: return null
        val clientUpdatedAt = (data["clientUpdatedAt"] as? Number)?.toLong()?.takeIf { it >= 0L } ?: return null

        return CategoryBudgetEntity(
            category = category,
            budgetINR = budgetINR,
            updatedAt = clientUpdatedAt
        )
    }

    fun validateAndMapPreferences(data: Map<String, Any?>): CloudPreferencesRecord? {
        val trackerName = (data["trackerName"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 100 } ?: return null
        val currency = (data["currency"] as? String)?.trim()?.takeIf { it in CurrencyUtils.CURRENCIES.keys } ?: return null
        val monthlyBudgetINR = (data["monthlyBudgetINR"] as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it > 0.0 && it <= 1_000_000_000.0 } ?: return null
        val privacyMode = data["privacyMode"] as? Boolean ?: return null
        val selectedTheme = (data["selectedTheme"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 60 } ?: "emerald-finance"
        val clientUpdatedAt = (data["clientUpdatedAt"] as? Number)?.toLong()?.takeIf { it >= 0L } ?: return null

        return CloudPreferencesRecord(
            trackerName = trackerName,
            currency = currency,
            monthlyBudgetINR = monthlyBudgetINR,
            privacyMode = privacyMode,
            selectedTheme = selectedTheme,
            clientUpdatedAt = clientUpdatedAt
        )
    }
}

sealed interface ConflictDecision<out T> {
    data class ApplyRemote<T>(val entity: T) : ConflictDecision<T>
    data class KeepLocalAndQueuePush<T>(val entity: T) : ConflictDecision<T>
    data object KeepDeletedLocally : ConflictDecision<Nothing>
    data object NoOp : ConflictDecision<Nothing>
}

object ConflictResolver {
    fun effectiveTimestamp(tx: TransactionEntity): Long = tx.updatedAt ?: tx.createdAt

    fun resolveTransaction(
        local: TransactionEntity?,
        remote: TransactionEntity,
        pendingQueueTimestamp: Long?,
        pendingQueueIsDelete: Boolean,
        tombstoneDeletedAt: Long?
    ): ConflictDecision<TransactionEntity> {
        val remoteTs = effectiveTimestamp(remote)

        if (pendingQueueIsDelete || tombstoneDeletedAt != null) {
            val deleteTs = maxOf(pendingQueueTimestamp ?: 0L, tombstoneDeletedAt ?: 0L)
            return if (remoteTs > deleteTs) {
                ConflictDecision.ApplyRemote(remote)
            } else {
                ConflictDecision.KeepDeletedLocally
            }
        }

        if (local == null) {
            return ConflictDecision.ApplyRemote(remote)
        }

        val localTs = maxOf(effectiveTimestamp(local), pendingQueueTimestamp ?: 0L)
        return when {
            remoteTs > localTs -> {
                // Preserve local receiptImage attachment if remote has none
                ConflictDecision.ApplyRemote(
                    remote.copy(receiptImage = local.receiptImage)
                )
            }
            localTs > remoteTs -> ConflictDecision.KeepLocalAndQueuePush(local)
            else -> ConflictDecision.NoOp
        }
    }

    fun <T> resolveTimestamped(
        local: T?,
        localUpdatedAt: Long,
        remote: T,
        remoteUpdatedAt: Long,
        pendingQueueTimestamp: Long?,
        pendingQueueIsDelete: Boolean,
        tombstoneDeletedAt: Long?
    ): ConflictDecision<T> {
        if (pendingQueueIsDelete || tombstoneDeletedAt != null) {
            val deleteTs = maxOf(pendingQueueTimestamp ?: 0L, tombstoneDeletedAt ?: 0L)
            return if (remoteUpdatedAt > deleteTs) {
                ConflictDecision.ApplyRemote(remote)
            } else {
                ConflictDecision.KeepDeletedLocally
            }
        }

        if (local == null) {
            return ConflictDecision.ApplyRemote(remote)
        }

        val effectiveLocalTs = maxOf(localUpdatedAt, pendingQueueTimestamp ?: 0L)
        return when {
            remoteUpdatedAt > effectiveLocalTs -> ConflictDecision.ApplyRemote(remote)
            effectiveLocalTs > remoteUpdatedAt -> ConflictDecision.KeepLocalAndQueuePush(local)
            else -> ConflictDecision.NoOp
        }
    }

    fun resolvePreferences(
        local: AppSettingsEntity?,
        remote: CloudPreferencesRecord
    ): ConflictDecision<CloudPreferencesRecord> {
        if (local == null) return ConflictDecision.ApplyRemote(remote)
        val localTs = local.updatedAt
        return when {
            remote.clientUpdatedAt > localTs -> ConflictDecision.ApplyRemote(remote)
            localTs > remote.clientUpdatedAt -> ConflictDecision.NoOp
            else -> ConflictDecision.NoOp
        }
    }
}

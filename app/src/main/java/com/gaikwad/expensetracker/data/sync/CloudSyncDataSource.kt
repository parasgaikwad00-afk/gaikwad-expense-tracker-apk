package com.gaikwad.expensetracker.data.sync

import android.content.Context
import com.gaikwad.expensetracker.R
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

interface CloudSyncDataSource {
    suspend fun pushTransaction(uid: String, tx: TransactionEntity): Result<Unit>
    suspend fun deleteTransaction(uid: String, id: String): Result<Unit>
    suspend fun pushGoal(uid: String, goal: SavingsGoalEntity): Result<Unit>
    suspend fun deleteGoal(uid: String, id: String): Result<Unit>
    suspend fun pushShortcut(uid: String, shortcut: QuickShortcutEntity): Result<Unit>
    suspend fun deleteShortcut(uid: String, id: String): Result<Unit>
    suspend fun pushCategoryBudget(uid: String, budget: CategoryBudgetEntity): Result<Unit>
    suspend fun deleteCategoryBudget(uid: String, category: String): Result<Unit>
    suspend fun pushPreferences(uid: String, settings: AppSettingsEntity): Result<Unit>
    suspend fun pullAll(uid: String): Result<CloudPullBundle>
    fun observeRemoteChanges(uid: String): Flow<Unit>
}

class FirestoreCloudSyncDataSource(
    private val db: FirebaseFirestore
) : CloudSyncDataSource {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override suspend fun pushTransaction(uid: String, tx: TransactionEntity): Result<Unit> {
        val docPath = "users/$uid/transactions/${tx.id}"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            require(CategorySlugCodec.isValidDocId(tx.id)) { "Invalid transaction ID for Firestore" }
            val clientUpdatedAt = (tx.updatedAt ?: tx.createdAt).coerceAtLeast(1L)
            val createdAt = tx.createdAt.coerceAtLeast(1L)
            val payload = mapOf<String, Any?>(
                "ownerId" to uid,
                "title" to tx.title.trim().ifBlank { "Expense" }.take(160),
                "amountINR" to tx.amountINR.coerceIn(0.01, 100_000_000.0),
                "type" to if (tx.type == "income") "income" else "expense",
                "category" to tx.category.trim().ifBlank { "Shopping" }.take(80),
                "paymentMethod" to tx.paymentMethod.trim().ifBlank { "Cash" }.take(80),
                "date" to tx.date.trim(),
                "recurringMonthly" to tx.recurringMonthly,
                "notes" to tx.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "taxDeductible" to tx.taxDeductible,
                "reimbursable" to tx.reimbursable,
                "createdAt" to createdAt,
                "clientUpdatedAt" to clientUpdatedAt,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            userDoc(uid).collection("transactions").document(tx.id).set(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTransaction(uid: String, id: String): Result<Unit> {
        val docPath = "users/$uid/transactions/$id"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            require(CategorySlugCodec.isValidDocId(id)) { "Invalid transaction ID for Firestore" }
            userDoc(uid).collection("transactions").document(id).delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun pushGoal(uid: String, goal: SavingsGoalEntity): Result<Unit> {
        val docPath = "users/$uid/goals/${goal.id}"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            require(CategorySlugCodec.isValidDocId(goal.id)) { "Invalid goal ID for Firestore" }
            val payload = mapOf<String, Any?>(
                "ownerId" to uid,
                "name" to goal.name.trim().ifBlank { "Savings Goal" }.take(120),
                "targetINR" to goal.targetINR.coerceIn(0.01, 1_000_000_000.0),
                "savedINR" to goal.savedINR.coerceIn(0.0, 1_000_000_000.0),
                "deadline" to goal.deadline?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
                "color" to goal.color.trim().ifBlank { "#10B981" }.take(20),
                "clientUpdatedAt" to goal.updatedAt.coerceAtLeast(0L),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            userDoc(uid).collection("goals").document(goal.id).set(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteGoal(uid: String, id: String): Result<Unit> {
        val docPath = "users/$uid/goals/$id"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            require(CategorySlugCodec.isValidDocId(id)) { "Invalid goal ID for Firestore" }
            userDoc(uid).collection("goals").document(id).delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun pushShortcut(uid: String, shortcut: QuickShortcutEntity): Result<Unit> {
        val docPath = "users/$uid/shortcuts/${shortcut.id}"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            require(CategorySlugCodec.isValidDocId(shortcut.id)) { "Invalid shortcut ID for Firestore" }
            val payload = mapOf<String, Any?>(
                "ownerId" to uid,
                "label" to shortcut.label.trim().ifBlank { "Shortcut" }.take(80),
                "amountINR" to shortcut.amountINR.coerceIn(0.01, 100_000_000.0),
                "category" to shortcut.category.trim().ifBlank { "Shopping" }.take(80),
                "paymentMethod" to shortcut.paymentMethod.trim().ifBlank { "Cash" }.take(80),
                "clientUpdatedAt" to shortcut.updatedAt.coerceAtLeast(0L),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )

            userDoc(uid).collection("shortcuts").document(shortcut.id).set(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteShortcut(uid: String, id: String): Result<Unit> {
        val docPath = "users/$uid/shortcuts/$id"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            require(CategorySlugCodec.isValidDocId(id)) { "Invalid shortcut ID for Firestore" }
            userDoc(uid).collection("shortcuts").document(id).delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun pushCategoryBudget(uid: String, budget: CategoryBudgetEntity): Result<Unit> {
        val docId = CategorySlugCodec.toDocId(budget.category)
        val docPath = "users/$uid/categoryBudgets/$docId"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            val payload = mapOf<String, Any?>(
                "ownerId" to uid,
                "category" to budget.category.trim().take(80),
                "budgetINR" to budget.budgetINR.coerceIn(0.01, 1_000_000_000.0),
                "clientUpdatedAt" to budget.updatedAt.coerceAtLeast(0L),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )

            userDoc(uid).collection("categoryBudgets").document(docId).set(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteCategoryBudget(uid: String, category: String): Result<Unit> {
        val docId = CategorySlugCodec.toDocId(category)
        val docPath = "users/$uid/categoryBudgets/$docId"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            userDoc(uid).collection("categoryBudgets").document(docId).delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun pushPreferences(uid: String, settings: AppSettingsEntity): Result<Unit> {
        val docPath = "users/$uid/settings/preferences"
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }
            // Never upload PIN hash, PIN salt, or lockout counters to Firestore
            val payload = mapOf<String, Any?>(
                "ownerId" to uid,
                "trackerName" to settings.trackerName.trim().ifBlank { "Gaikwad Expense Tracker" }.take(100),
                "currency" to settings.currency.trim().ifBlank { "INR" }.take(10),
                "monthlyBudgetINR" to settings.monthlyBudgetINR.coerceIn(0.01, 1_000_000_000.0),
                "privacyMode" to settings.privacyMode,
                "selectedTheme" to settings.selectedTheme.trim().ifBlank { "emerald-finance" }.take(60),
                "clientUpdatedAt" to settings.updatedAt.coerceAtLeast(0L),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )

            userDoc(uid).collection("settings").document("preferences").set(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun pullAll(uid: String): Result<CloudPullBundle> {
        return try {
            require(uid.isNotBlank()) { "Authenticated UID required" }

            var rejected = 0

            val txSnap = userDoc(uid).collection("transactions").get(Source.SERVER).awaitResult()
            val transactions = mutableListOf<TransactionEntity>()
            for (doc in txSnap.documents) {
                val mapped = doc.data?.let { CloudSyncValidator.validateAndMapTransaction(doc.id, it) }
                if (mapped != null) transactions.add(mapped) else rejected++
            }

            val goalSnap = userDoc(uid).collection("goals").get(Source.SERVER).awaitResult()
            val goals = mutableListOf<SavingsGoalEntity>()
            for (doc in goalSnap.documents) {
                val mapped = doc.data?.let { CloudSyncValidator.validateAndMapGoal(doc.id, it) }
                if (mapped != null) goals.add(mapped) else rejected++
            }

            val shortcutSnap = userDoc(uid).collection("shortcuts").get(Source.SERVER).awaitResult()
            val shortcuts = mutableListOf<QuickShortcutEntity>()
            for (doc in shortcutSnap.documents) {
                val mapped = doc.data?.let { CloudSyncValidator.validateAndMapShortcut(doc.id, it) }
                if (mapped != null) shortcuts.add(mapped) else rejected++
            }

            val budgetSnap = userDoc(uid).collection("categoryBudgets").get(Source.SERVER).awaitResult()
            val budgets = mutableListOf<CategoryBudgetEntity>()
            for (doc in budgetSnap.documents) {
                val mapped = doc.data?.let { CloudSyncValidator.validateAndMapCategoryBudget(it) }
                if (mapped != null) budgets.add(mapped) else rejected++
            }

            val prefsSnap = userDoc(uid).collection("settings").document("preferences").get(Source.SERVER).awaitResult()
            val prefs = if (prefsSnap.exists()) {
                val mapped = prefsSnap.data?.let { CloudSyncValidator.validateAndMapPreferences(it) }
                if (mapped == null) rejected++
                mapped
            } else {
                null
            }

            val isComplete = !txSnap.metadata.isFromCache &&
                !goalSnap.metadata.isFromCache &&
                !shortcutSnap.metadata.isFromCache &&
                !budgetSnap.metadata.isFromCache &&
                !prefsSnap.metadata.isFromCache

            Result.success(
                CloudPullBundle(
                    transactions = transactions,
                    goals = goals,
                    shortcuts = shortcuts,
                    categoryBudgets = budgets,
                    preferences = prefs,
                    rejectedCount = rejected,
                    isComplete = isComplete
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
            Result.failure(e)
        }
    }

    override fun observeRemoteChanges(uid: String): Flow<Unit> {
        if (uid.isBlank()) return emptyFlow()
        val txFlow = userDoc(uid).collection("transactions").snapshots()
            .map { Unit }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.LIST, "users/$uid/transactions")
            }

        val goalFlow = userDoc(uid).collection("goals").snapshots()
            .map { Unit }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.LIST, "users/$uid/goals")
            }

        return merge(txFlow, goalFlow)
    }
}

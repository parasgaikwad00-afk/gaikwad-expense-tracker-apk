package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.ExpenseRepository
import com.example.data.model.AppSettingsEntity
import com.example.data.model.Categories
import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.ChartTimeframe
import com.example.data.model.PaymentMethods
import com.example.data.model.QuickShortcutEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionFilterState
import com.example.data.sync.AuthActionResult
import com.example.data.sync.AuthProvider
import com.example.data.sync.AuthUser
import com.example.data.sync.CloudPullBundle
import com.example.data.sync.CloudSyncDataSource
import com.example.data.sync.CloudSyncEngine
import com.example.data.sync.FirebaseAuthProvider
import com.example.data.sync.FirestoreCloudSyncDataSource
import com.example.data.sync.SyncUiState
import com.example.util.CurrencyUtils
import com.example.util.DataPortabilityManager
import com.example.util.ExpenseCalculations
import com.example.util.FinancialBackupPayload
import com.example.util.PinVerifyResult
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class ScreenTab(val title: String) {
    HOME("Home"),
    TRANSACTIONS("Transactions"),
    ANALYTICS("Analytics"),
    CALENDAR("Calendar"),
    BUDGET("Budget & Goals"),
    SETTINGS("Settings")
}

data class ExpenseUiState(
    val activeTab: ScreenTab = ScreenTab.HOME,
    val selectedMonthKey: String = ExpenseCalculations.getCurrentMonthKey(),
    val filters: TransactionFilterState = TransactionFilterState(),
    val chartTimeframe: ChartTimeframe = ChartTimeframe.MONTH,
    val isAddTxOpen: Boolean = false,
    val editingTransaction: TransactionEntity? = null,
    val detailTransaction: TransactionEntity? = null,
    val isSmartAddOpen: Boolean = false,
    val isGoalModalOpen: Boolean = false,
    val editingGoal: SavingsGoalEntity? = null,
    val isPinSetupOpen: Boolean = false,
    val toastMessage: String? = null,
    val isSettingsLoaded: Boolean = false,
    val isSessionUnlocked: Boolean = false,
    val pendingBackupPreview: FinancialBackupPayload? = null,
    val isExportingOrImporting: Boolean = false
)

private object UnavailableCloudDataSource : CloudSyncDataSource {
    private fun unavailable(): Result<Nothing> =
        Result.failure(IllegalStateException("Cloud service is not configured."))

    override suspend fun pushTransaction(uid: String, tx: TransactionEntity) = unavailable()
    override suspend fun deleteTransaction(uid: String, id: String) = unavailable()
    override suspend fun pushGoal(uid: String, goal: SavingsGoalEntity) = unavailable()
    override suspend fun deleteGoal(uid: String, id: String) = unavailable()
    override suspend fun pushShortcut(uid: String, shortcut: QuickShortcutEntity) = unavailable()
    override suspend fun deleteShortcut(uid: String, id: String) = unavailable()
    override suspend fun pushCategoryBudget(uid: String, budget: CategoryBudgetEntity) = unavailable()
    override suspend fun deleteCategoryBudget(uid: String, category: String) = unavailable()
    override suspend fun pushPreferences(uid: String, settings: AppSettingsEntity) = unavailable()
    override suspend fun pullAll(uid: String): Result<CloudPullBundle> = unavailable()
    override fun observeRemoteChanges(uid: String): Flow<Unit> = emptyFlow()
}

class ExpenseViewModel @JvmOverloads constructor(
    application: Application,
    private val database: AppDatabase = AppDatabase.getDatabase(application),
    private val authProvider: AuthProvider = FirebaseAuthProvider(),
    injectedCloudDataSource: CloudSyncDataSource? = null,
    private val observeNetworkChanges: Boolean = true
) : AndroidViewModel(application) {

    private val repository = ExpenseRepository(database)
    private val cloudDataSource: CloudSyncDataSource = injectedCloudDataSource ?: createDefaultCloudDataSource(application)
    private val syncEngine = CloudSyncEngine(database, cloudDataSource)

    private val _uiState = MutableStateFlow(ExpenseUiState())
    val uiState: StateFlow<ExpenseUiState> = _uiState.asStateFlow()

    val syncState: StateFlow<SyncUiState> = syncEngine.syncState

    val allTransactions: StateFlow<List<TransactionEntity>>
    val allGoals: StateFlow<List<SavingsGoalEntity>>
    val allShortcuts: StateFlow<List<QuickShortcutEntity>>
    val allCategoryBudgets: StateFlow<List<CategoryBudgetEntity>>
    val appSettings: StateFlow<AppSettingsEntity>

    private var remoteListenerJob: Job? = null
    private var autoSignInAttempted = false
    private var currentOnlineStatus: Boolean = true
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        allTransactions = repository.allTransactions
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allGoals = repository.allGoals
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allShortcuts = repository.allShortcuts
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allCategoryBudgets = repository.allCategoryBudgets
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        appSettings = repository.appSettings
            .filterNotNull()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsEntity())

        if (observeNetworkChanges) {
            setupNetworkMonitoring(application)
        }

        viewModelScope.launch {
            val startupSettings = repository.enforceStartupLockIfPinSet()
            _uiState.update {
                it.copy(
                    isSettingsLoaded = true,
                    isSessionUnlocked = startupSettings.pinHash.isNullOrBlank()
                )
            }
        }

        // Keep pending queue count reflected in SyncUiState even when offline/signed out
        viewModelScope.launch {
            repository.pendingSyncCount.collect {
                syncEngine.refreshStatus(authProvider.currentUser(), currentOnlineStatus)
            }
        }

        // Observe Firebase Auth state for user-scoped listener & sync management
        viewModelScope.launch {
            authProvider.authStateFlow().collectLatest { user ->
                handleAuthUserChange(user)
            }
        }
    }

    private fun createDefaultCloudDataSource(application: Application): CloudSyncDataSource {
        return try {
            if (FirebaseApp.getApps(application).isNotEmpty()) {
                FirestoreCloudSyncDataSource(application)
            } else {
                UnavailableCloudDataSource
            }
        } catch (_: Exception) {
            UnavailableCloudDataSource
        }
    }

    private fun setupNetworkMonitoring(application: Application) {
        try {
            val cm = application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            connectivityManager = cm
            currentOnlineStatus = isNetworkCurrentlyAvailable(cm)

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    currentOnlineStatus = true
                    viewModelScope.launch {
                        val user = authProvider.currentUser()
                        syncEngine.refreshStatus(user, true)
                        if (user != null) {
                            syncEngine.syncNow(user, true)
                        }
                    }
                }

                override fun onLost(network: Network) {
                    val stillOnline = isNetworkCurrentlyAvailable(cm)
                    currentOnlineStatus = stillOnline
                    viewModelScope.launch {
                        syncEngine.refreshStatus(authProvider.currentUser(), stillOnline)
                    }
                }
            }
            networkCallback = callback
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            currentOnlineStatus = true
        }
    }

    private fun isNetworkCurrentlyAvailable(cm: ConnectivityManager): Boolean {
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun handleAuthUserChange(user: AuthUser?) {
        remoteListenerJob?.cancel()
        remoteListenerJob = null

        if (user == null) {
            syncEngine.onSignedOut()
            syncEngine.refreshStatus(null, currentOnlineStatus)
        } else {
            syncEngine.refreshStatus(user, currentOnlineStatus)
            if (currentOnlineStatus) {
                syncEngine.syncNow(user, true)
            }
            remoteListenerJob = viewModelScope.launch {
                var firstSnapshot = true
                cloudDataSource.observeRemoteChanges(user.uid).collectLatest {
                    if (firstSnapshot) {
                        firstSnapshot = false
                        return@collectLatest
                    }
                    delay(400)
                    if (authProvider.currentUser()?.uid == user.uid && currentOnlineStatus) {
                        syncEngine.syncNow(user, true)
                    }
                }
            }
        }
    }

    private fun triggerBackgroundSyncIfSignedIn() {
        viewModelScope.launch {
            val user = authProvider.currentUser()
            syncEngine.refreshStatus(user, currentOnlineStatus)
            if (user != null && currentOnlineStatus) {
                syncEngine.syncNow(user, true)
            }
        }
    }

    fun setNetworkOnlineForTesting(online: Boolean) {
        currentOnlineStatus = online
        viewModelScope.launch {
            val user = authProvider.currentUser()
            syncEngine.refreshStatus(user, online)
            if (user != null && online) {
                syncEngine.syncNow(user, true)
            }
        }
    }

    fun attemptAutoSignIn(context: Context) {
        if (autoSignInAttempted) return
        autoSignInAttempted = true
        if (authProvider.currentUser() != null) return
        viewModelScope.launch {
            val result = authProvider.attemptAutoSignIn(context)
            if (result is AuthActionResult.Success) {
                handleAuthUserChange(result.user)
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            syncEngine.setAuthInProgress(true)
            val result = try {
                authProvider.signInWithGoogle(context)
            } finally {
                syncEngine.setAuthInProgress(false)
            }
            when (result) {
                is AuthActionResult.Success -> {
                    handleAuthUserChange(result.user)
                    showToast("Signed in as ${result.user.email ?: result.user.displayName ?: "Google User"}")
                }
                AuthActionResult.Cancelled -> {
                    showToast("Google Sign-In cancelled")
                }
                is AuthActionResult.Error -> {
                    showToast(result.message)
                }
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                remoteListenerJob?.cancel()
                remoteListenerJob = null
                authProvider.signOut(context)
                syncEngine.onSignedOut()
                syncEngine.refreshStatus(null, currentOnlineStatus)
            }
            showToast("Signed out safely. Your local records and PIN remain intact.")
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val user = authProvider.currentUser()
            if (user == null) {
                showToast("Sign in with Google in Settings to sync to Cloud Firestore.")
                return@launch
            }
            val result = syncEngine.syncNow(user, currentOnlineStatus)
            if (result.isSuccess) {
                showToast("Cloud sync complete")
            } else {
                showToast(syncState.value.lastError ?: "Sync deferred")
            }
        }
    }

    fun dismissSyncError() {
        syncEngine.clearError()
    }

    fun exportBackupJsonToUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingOrImporting = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val snapshot = repository.getSnapshotForExport()
                    val json = DataPortabilityManager.exportBackupJson(
                        settings = snapshot.settings,
                        transactions = snapshot.transactions,
                        goals = snapshot.goals,
                        shortcuts = snapshot.shortcuts,
                        categoryBudgets = snapshot.categoryBudgets
                    )
                    val os = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: error("Unable to open destination file.")
                    os.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
            }
            _uiState.update { it.copy(isExportingOrImporting = false) }
            if (result.isSuccess) {
                showToast("JSON backup exported (PIN excluded for safety)")
            } else {
                showToast(result.exceptionOrNull()?.localizedMessage ?: "Failed to export backup")
            }
        }
    }

    fun loadBackupPreviewFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingOrImporting = true) }
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: error("Unable to read selected file.")
                    val raw = stream.use { it.bufferedReader(Charsets.UTF_8).readText() }
                    DataPortabilityManager.parseAndValidateBackupJson(raw).getOrThrow()
                }
            }
            _uiState.update { it.copy(isExportingOrImporting = false) }
            parsed.onSuccess { payload ->
                _uiState.update { it.copy(pendingBackupPreview = payload) }
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Invalid JSON backup file")
            }
        }
    }

    fun cancelBackupRestore() {
        _uiState.update { it.copy(pendingBackupPreview = null) }
    }

    fun confirmBackupRestore(replaceExisting: Boolean) {
        val payload = _uiState.value.pendingBackupPreview ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingOrImporting = true, pendingBackupPreview = null) }
            repository.restoreBackup(payload, replaceExisting = replaceExisting)
            _uiState.update { it.copy(isExportingOrImporting = false) }
            triggerBackgroundSyncIfSignedIn()
            showToast(
                if (replaceExisting) {
                    "Restored ${payload.transactions.size} transactions (PIN preserved)"
                } else {
                    "Merged ${payload.transactions.size} transactions (PIN preserved)"
                }
            )
        }
    }

    fun exportTransactionsCsvToUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingOrImporting = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val snapshot = repository.getSnapshotForExport()
                    val csv = DataPortabilityManager.exportTransactionsCsv(
                        transactions = snapshot.transactions,
                        displayCurrency = snapshot.settings.currency
                    )
                    val os = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: error("Unable to open destination file.")
                    os.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                }
            }
            _uiState.update { it.copy(isExportingOrImporting = false) }
            if (result.isSuccess) {
                showToast("CSV transactions exported")
            } else {
                showToast(result.exceptionOrNull()?.localizedMessage ?: "Failed to export CSV")
            }
        }
    }

    fun exportMonthlyPdfToUri(uri: Uri, monthKey: String = _uiState.value.selectedMonthKey) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingOrImporting = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val snapshot = repository.getSnapshotForExport()
                    val os = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: error("Unable to open destination file.")
                    os.use {
                        DataPortabilityManager.generateMonthlyPdfStatement(
                            outputStream = it,
                            monthKey = monthKey,
                            transactions = snapshot.transactions,
                            categoryBudgets = snapshot.categoryBudgets,
                            savingsGoals = snapshot.goals,
                            settings = snapshot.settings
                        ).getOrThrow()
                    }
                }
            }
            _uiState.update { it.copy(isExportingOrImporting = false) }
            if (result.isSuccess) {
                showToast("Monthly PDF statement saved")
            } else {
                showToast(result.exceptionOrNull()?.localizedMessage ?: "Failed to generate PDF")
            }
        }
    }

    fun selectTab(tab: ScreenTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun shiftMonth(deltaMonths: Int) {
        val nextMonth = ExpenseCalculations.shiftMonthKey(_uiState.value.selectedMonthKey, deltaMonths)
        _uiState.update { it.copy(selectedMonthKey = nextMonth) }
    }

    fun updateFilters(newFilters: TransactionFilterState) {
        _uiState.update { it.copy(filters = newFilters) }
    }

    fun setChartTimeframe(timeframe: ChartTimeframe) {
        _uiState.update { it.copy(chartTimeframe = timeframe) }
    }

    fun openAddTransaction(editTx: TransactionEntity? = null) {
        _uiState.update {
            it.copy(
                isAddTxOpen = true,
                editingTransaction = editTx
            )
        }
    }

    fun closeAddTransaction() {
        _uiState.update {
            it.copy(
                isAddTxOpen = false,
                editingTransaction = null
            )
        }
    }

    fun openDetail(tx: TransactionEntity) {
        _uiState.update { it.copy(detailTransaction = tx) }
    }

    fun closeDetail() {
        _uiState.update { it.copy(detailTransaction = null) }
    }

    fun openSmartAdd() {
        _uiState.update { it.copy(isSmartAddOpen = true) }
    }

    fun closeSmartAdd() {
        _uiState.update { it.copy(isSmartAddOpen = false) }
    }

    fun openGoalModal(goal: SavingsGoalEntity? = null) {
        _uiState.update { it.copy(isGoalModalOpen = true, editingGoal = goal) }
    }

    fun closeGoalModal() {
        _uiState.update { it.copy(isGoalModalOpen = false, editingGoal = null) }
    }

    fun openPinSetup() {
        _uiState.update { it.copy(isPinSetupOpen = true) }
    }

    fun closePinSetup() {
        _uiState.update { it.copy(isPinSetupOpen = false) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun dismissToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun saveTransaction(
        id: String?,
        title: String,
        amountINR: Double,
        type: String,
        category: String,
        paymentMethod: String,
        date: String,
        recurringMonthly: Boolean,
        notes: String?,
        taxDeductible: Boolean,
        reimbursable: Boolean,
        receiptImage: String? = null
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val tx = TransactionEntity(
                id = id ?: "tx_${now}_${UUID.randomUUID().toString().take(5)}",
                title = title.trim().ifBlank { "Expense" },
                amountINR = amountINR,
                type = type,
                category = category,
                paymentMethod = paymentMethod,
                date = date.trim(),
                recurringMonthly = recurringMonthly,
                notes = notes,
                taxDeductible = taxDeductible,
                reimbursable = reimbursable,
                receiptImage = receiptImage,
                createdAt = now
            )
            repository.upsertTransaction(tx, isEdit = id != null)
            closeAddTransaction()
            triggerBackgroundSyncIfSignedIn()
            showToast(if (id != null) "Updated transaction successfully!" else "Saved transaction successfully!")
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            closeDetail()
            triggerBackgroundSyncIfSignedIn()
            showToast("Transaction deleted")
        }
    }

    fun quickAddShortcut(shortcut: QuickShortcutEntity) {
        viewModelScope.launch {
            val tx = TransactionEntity(
                id = "sc_tx_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                title = shortcut.label,
                amountINR = shortcut.amountINR,
                type = "expense",
                category = shortcut.category,
                paymentMethod = shortcut.paymentMethod,
                date = ExpenseCalculations.getTodayISO(),
                createdAt = System.currentTimeMillis()
            )
            repository.insertTransaction(tx)
            triggerBackgroundSyncIfSignedIn()
            val formatted = CurrencyUtils.formatCurrency(shortcut.amountINR, appSettings.value.currency)
            showToast("Added ${shortcut.label} ($formatted)")
        }
    }

    fun parseAndAddSmartEntry(rawText: String) {
        val text = rawText.trim()
        val numMatch = Regex("""\b\d+(?:\.\d+)?\b""").find(text)
        val displayAmount = numMatch?.value?.toDoubleOrNull() ?: return
        if (displayAmount <= 0.0) return
        val amountINR = CurrencyUtils.convertToINR(displayAmount, appSettings.value.currency)

        val category = when {
            text.contains("chai", ignoreCase = true) || text.contains("tea", ignoreCase = true) ||
                    text.contains("coffee", ignoreCase = true) || text.contains("lunch", ignoreCase = true) ||
                    text.contains("dinner", ignoreCase = true) || text.contains("food", ignoreCase = true) ||
                    text.contains("snack", ignoreCase = true) || text.contains("grocer", ignoreCase = true) -> Categories.FOOD_DINING
            text.contains("auto", ignoreCase = true) || text.contains("cab", ignoreCase = true) ||
                    text.contains("uber", ignoreCase = true) || text.contains("ola", ignoreCase = true) ||
                    text.contains("metro", ignoreCase = true) || text.contains("fuel", ignoreCase = true) ||
                    text.contains("petrol", ignoreCase = true) -> Categories.TRANSPORT
            text.contains("wifi", ignoreCase = true) || text.contains("bill", ignoreCase = true) ||
                    text.contains("recharge", ignoreCase = true) || text.contains("electric", ignoreCase = true) -> Categories.BILLS_UTILITIES
            text.contains("gym", ignoreCase = true) || text.contains("medicine", ignoreCase = true) ||
                    text.contains("doctor", ignoreCase = true) -> Categories.HEALTH_FITNESS
            text.contains("movie", ignoreCase = true) || text.contains("game", ignoreCase = true) -> Categories.ENTERTAINMENT
            text.contains("salary", ignoreCase = true) || text.contains("income", ignoreCase = true) -> Categories.INCOME_SALARY
            else -> Categories.SHOPPING
        }

        val paymentMethod = when {
            text.contains("cash", ignoreCase = true) -> PaymentMethods.CASH
            text.contains("card", ignoreCase = true) -> PaymentMethods.CARD
            text.contains("transfer", ignoreCase = true) -> PaymentMethods.BANK_TRANSFER
            else -> PaymentMethods.UPI
        }

        val type = if (category == Categories.INCOME_SALARY) "income" else "expense"
        val title = text.replace(numMatch.value, "").replace(Regex("""\s+"""), " ").trim()
            .ifBlank { if (type == "income") "Income Credit" else "Quick Expense" }

        saveTransaction(
            id = null,
            title = title,
            amountINR = amountINR,
            type = type,
            category = category,
            paymentMethod = paymentMethod,
            date = ExpenseCalculations.getTodayISO(),
            recurringMonthly = false,
            notes = "Added via Smart Entry",
            taxDeductible = false,
            reimbursable = false
        )
        closeSmartAdd()
    }

    fun saveGoal(id: String?, name: String, targetINR: Double, savedINR: Double, color: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val goal = SavingsGoalEntity(
                id = id ?: "goal_${now}_${UUID.randomUUID().toString().take(4)}",
                name = name.trim().ifBlank { "Savings Goal" },
                targetINR = targetINR,
                savedINR = savedINR,
                color = color,
                updatedAt = now
            )
            repository.insertGoal(goal)
            closeGoalModal()
            triggerBackgroundSyncIfSignedIn()
            showToast("Goal saved successfully!")
        }
    }

    fun addDepositToGoal(id: String, amountINR: Double) {
        viewModelScope.launch {
            repository.addMoneyToGoal(id, amountINR)
            triggerBackgroundSyncIfSignedIn()
            val formatted = CurrencyUtils.formatCurrency(amountINR, appSettings.value.currency)
            showToast("Deposited $formatted into goal")
        }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch {
            repository.deleteGoal(id)
            triggerBackgroundSyncIfSignedIn()
            showToast("Goal removed")
        }
    }

    fun setCategoryBudget(category: String, amountINR: Double) {
        viewModelScope.launch {
            repository.setCategoryBudget(category, amountINR)
            triggerBackgroundSyncIfSignedIn()
            showToast("Updated budget for $category")
        }
    }

    fun deleteCategoryBudget(category: String) {
        viewModelScope.launch {
            repository.deleteCategoryBudget(category)
            triggerBackgroundSyncIfSignedIn()
            showToast("Removed budget limit for $category")
        }
    }

    fun setMonthlyBudget(amountINR: Double) {
        viewModelScope.launch {
            repository.setMonthlyBudget(amountINR)
            triggerBackgroundSyncIfSignedIn()
            val formatted = CurrencyUtils.formatCurrency(amountINR, appSettings.value.currency)
            showToast("Updated monthly budget to $formatted")
        }
    }

    fun setCurrency(currencyCode: String) {
        viewModelScope.launch {
            repository.setCurrency(currencyCode)
            triggerBackgroundSyncIfSignedIn()
            showToast("Currency set to $currencyCode")
        }
    }

    fun togglePrivacyMode() {
        viewModelScope.launch {
            val current = appSettings.value.privacyMode
            repository.setPrivacyMode(!current)
            triggerBackgroundSyncIfSignedIn()
        }
    }

    fun setPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = repository.setPin(pin)
            if (success) {
                _uiState.update { it.copy(isSessionUnlocked = true) }
                showToast("Security PIN set successfully")
                closePinSetup()
            }
            onResult(success)
        }
    }

    fun removePin() {
        viewModelScope.launch {
            repository.removePin()
            _uiState.update { it.copy(isSessionUnlocked = true) }
            showToast("PIN removed")
        }
    }

    fun verifyPin(pin: String, onResult: (Boolean) -> Unit) {
        verifyPinDetailed(pin) { result ->
            onResult(result is PinVerifyResult.Success)
        }
    }

    fun verifyPinDetailed(pin: String, onResult: (PinVerifyResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.verifyPinDetailed(pin)
            if (result is PinVerifyResult.Success || result is PinVerifyResult.NoPinConfigured) {
                _uiState.update { it.copy(isSessionUnlocked = true) }
            }
            onResult(result)
        }
    }

    fun lockApp() {
        _uiState.update { it.copy(isSessionUnlocked = false) }
        viewModelScope.launch {
            repository.setAppLocked(true)
        }
    }

    fun onAppBackgrounded() {
        if (!appSettings.value.pinHash.isNullOrBlank()) {
            _uiState.update { it.copy(isSessionUnlocked = false) }
            viewModelScope.launch {
                repository.setAppLocked(true)
            }
        }
    }

    fun unlockApp() {
        _uiState.update { it.copy(isSessionUnlocked = true) }
        viewModelScope.launch {
            repository.setAppLocked(false)
        }
    }

    fun resetAppAfterForgottenPin() {
        viewModelScope.launch {
            repository.resetAppSecurityAndData()
            _uiState.update { it.copy(isSessionUnlocked = true) }
            showToast("App reset. PIN removed and local records cleared.")
        }
    }

    fun resetDemoData() {
        viewModelScope.launch {
            repository.resetDemoData()
            triggerBackgroundSyncIfSignedIn()
            showToast("Reset to demo data!")
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            triggerBackgroundSyncIfSignedIn()
            showToast("All data cleared")
        }
    }

    override fun onCleared() {
        super.onCleared()
        remoteListenerJob?.cancel()
        val cb = networkCallback
        val cm = connectivityManager
        if (cb != null && cm != null) {
            try {
                cm.unregisterNetworkCallback(cb)
            } catch (_: Exception) {
            }
        }
    }
}

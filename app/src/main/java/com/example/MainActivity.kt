package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.sync.SyncPhase
import com.example.ui.ExpenseViewModel
import com.example.ui.ScreenTab
import com.example.ui.components.AddEditGoalDialog
import com.example.ui.components.AddEditTransactionDialog
import com.example.ui.components.PinLockScreen
import com.example.ui.components.PinSettingsModal
import com.example.ui.components.SmartEntryDialog
import com.example.ui.components.TransactionDetailDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BudgetScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.ExpenseCalculations

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(viewModel: ExpenseViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val goals by viewModel.allGoals.collectAsStateWithLifecycle()
    val shortcuts by viewModel.allShortcuts.collectAsStateWithLifecycle()
    val categoryBudgets by viewModel.allCategoryBudgets.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    // SAF Document Launchers for Data Portability (zero broad storage permissions)
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupJsonToUri(uri)
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadBackupPreviewFromUri(uri)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportTransactionsCsvToUri(uri)
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.exportMonthlyPdfToUri(uri, uiState.selectedMonthKey)
    }

    // Re-lock app when returning from background (but never on orientation/config changes)
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val isConfigChange = (context as? ComponentActivity)?.isChangingConfigurations == true
                if (!isConfigChange) {
                    viewModel.onAppBackgrounded()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Toast notification
    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.dismissToast()
        }
    }

    // Handle Android system back press: if on secondary tab, return to Home
    BackHandler(enabled = uiState.activeTab != ScreenTab.HOME) {
        viewModel.selectTab(ScreenTab.HOME)
    }

    // Security PIN Lock check (hold splash surface until initial settings load completes)
    val isAppLocked = !settings.pinHash.isNullOrBlank() && (settings.isLocked || !uiState.isSessionUnlocked)

    // Attempt silent Google Auto-Sign-In only after PIN check passes
    LaunchedEffect(uiState.isSettingsLoaded, isAppLocked) {
        if (uiState.isSettingsLoaded && !isAppLocked) {
            viewModel.attemptAutoSignIn(context)
        }
    }

    if (!uiState.isSettingsLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EmeraldDark)
                .testTag("startup_loading_screen")
        )
    } else if (isAppLocked) {
        PinLockScreen(
            lockoutUntilMillis = settings.pinLockoutUntilMillis,
            failedAttempts = settings.failedPinAttempts,
            onVerifyPin = { pin, callback ->
                viewModel.verifyPinDetailed(pin, callback)
            },
            onForgotPinReset = {
                viewModel.resetAppAfterForgottenPin()
            }
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = settings.trackerName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            ),
                            maxLines = 1
                        )
                    },
                    actions = {
                        // Cloud Sync Status Indicator Pill
                        if (!syncState.userUid.isNullOrBlank() || syncState.pendingCount > 0) {
                            val (tintColor, iconVec, statusLabel) = when (syncState.phase) {
                                SyncPhase.SYNCING -> Triple(EmeraldPrimary, Icons.Default.CloudSync, "Syncing")
                                SyncPhase.SYNCED -> Triple(SuccessGreen, Icons.Default.CloudDone, "Synced")
                                SyncPhase.OFFLINE -> Triple(WarningAmber, Icons.Default.CloudOff, "${syncState.pendingCount}q")
                                SyncPhase.ERROR -> Triple(ErrorRed, Icons.Default.ErrorOutline, "Error")
                                SyncPhase.SIGNED_OUT -> Triple(WarningAmber, Icons.Default.CloudOff, "${syncState.pendingCount}q")
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tintColor.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        if (syncState.userUid != null) {
                                            viewModel.syncNow()
                                        } else {
                                            viewModel.selectTab(ScreenTab.SETTINGS)
                                        }
                                    }
                                    .testTag("topbar_sync_status")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = "Cloud sync status: $statusLabel",
                                        tint = tintColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = tintColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }

                        // Privacy Mode Toggle Icon
                        IconButton(
                            onClick = { viewModel.togglePrivacyMode() },
                            modifier = Modifier.testTag("app_bar_privacy_btn")
                        ) {
                            Icon(
                                imageVector = if (settings.privacyMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Privacy Mode",
                                tint = EmeraldPrimary
                            )
                        }

                        // If PIN is enabled, allow locking
                        if (!settings.pinHash.isNullOrBlank()) {
                            IconButton(
                                onClick = { viewModel.lockApp() },
                                modifier = Modifier.testTag("app_bar_lock_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Lock App",
                                    tint = EmeraldPrimary
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    val tabs = listOf(
                        ScreenTab.HOME to Icons.Default.Home,
                        ScreenTab.TRANSACTIONS to Icons.Default.CreditCard,
                        ScreenTab.ANALYTICS to Icons.Default.BarChart,
                        ScreenTab.CALENDAR to Icons.Default.CalendarMonth,
                        ScreenTab.BUDGET to Icons.Default.Savings,
                        ScreenTab.SETTINGS to Icons.Default.Settings
                    )

                    tabs.forEach { (tab, icon) ->
                        val isSelected = uiState.activeTab == tab
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tab.title,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = LimeAccent,
                                selectedTextColor = EmeraldPrimary,
                                indicatorColor = EmeraldPrimary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_item_${tab.name.lowercase()}")
                        )
                    }
                }
            },
            floatingActionButton = {
                if (uiState.activeTab != ScreenTab.SETTINGS) {
                    FloatingActionButton(
                        onClick = { viewModel.openAddTransaction(null) },
                        containerColor = EmeraldPrimary,
                        contentColor = LimeAccent,
                        modifier = Modifier.testTag("fab_add_transaction")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Transaction")
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = uiState.activeTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tab_animation"
                ) { targetTab ->
                    when (targetTab) {
                        ScreenTab.HOME -> HomeScreen(
                            transactions = transactions,
                            shortcuts = shortcuts,
                            settings = settings,
                            selectedMonthKey = uiState.selectedMonthKey,
                            onShiftMonth = { viewModel.shiftMonth(it) },
                            onNavigateTab = { viewModel.selectTab(it) },
                            onSelectTransaction = { viewModel.openDetail(it) },
                            onQuickAddShortcut = { viewModel.quickAddShortcut(it) },
                            onOpenSmartAdd = { viewModel.openSmartAdd() },
                            onOpenAddTransaction = { viewModel.openAddTransaction(null) }
                        )

                        ScreenTab.TRANSACTIONS -> TransactionsScreen(
                            transactions = transactions,
                            filters = uiState.filters,
                            currencyCode = settings.currency,
                            isPrivacyMode = settings.privacyMode,
                            onUpdateFilters = { viewModel.updateFilters(it) },
                            onSelectTransaction = { viewModel.openDetail(it) },
                            onOpenAddTransaction = { viewModel.openAddTransaction(null) }
                        )

                        ScreenTab.ANALYTICS -> AnalyticsScreen(
                            transactions = transactions,
                            categoryBudgets = categoryBudgets,
                            settings = settings,
                            selectedTimeframe = uiState.chartTimeframe,
                            selectedMonthKey = uiState.selectedMonthKey,
                            onSelectTimeframe = { viewModel.setChartTimeframe(it) }
                        )

                        ScreenTab.CALENDAR -> CalendarScreen(
                            transactions = transactions,
                            settings = settings,
                            selectedMonthKey = uiState.selectedMonthKey,
                            onShiftMonth = { viewModel.shiftMonth(it) },
                            onSelectTransaction = { viewModel.openDetail(it) }
                        )

                        ScreenTab.BUDGET -> BudgetScreen(
                            categoryBudgets = categoryBudgets,
                            savingsGoals = goals,
                            transactions = transactions,
                            settings = settings,
                            selectedMonthKey = uiState.selectedMonthKey,
                            onSetMonthlyBudget = { viewModel.setMonthlyBudget(it) },
                            onSetCategoryBudget = { cat, amt -> viewModel.setCategoryBudget(cat, amt) },
                            onDeleteCategoryBudget = { viewModel.deleteCategoryBudget(it) },
                            onOpenAddGoal = { viewModel.openGoalModal(null) },
                            onEditGoal = { viewModel.openGoalModal(it) },
                            onDeleteGoal = { viewModel.deleteGoal(it) },
                            onAddDepositToGoal = { id, amt -> viewModel.addDepositToGoal(id, amt) }
                        )

                        ScreenTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            syncState = syncState,
                            selectedMonthKey = uiState.selectedMonthKey,
                            pendingBackupPreview = uiState.pendingBackupPreview,
                            isPortabilityBusy = uiState.isExportingOrImporting,
                            onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
                            onSignOut = { viewModel.signOut(context) },
                            onSyncNow = { viewModel.syncNow() },
                            onDismissSyncError = { viewModel.dismissSyncError() },
                            onExportBackupJson = {
                                exportJsonLauncher.launch("gaikwad-backup-${ExpenseCalculations.getTodayISO()}.json")
                            },
                            onPickBackupJson = {
                                restoreJsonLauncher.launch(arrayOf("application/json", "text/plain"))
                            },
                            onConfirmRestoreBackup = { replace -> viewModel.confirmBackupRestore(replace) },
                            onCancelRestoreBackup = { viewModel.cancelBackupRestore() },
                            onExportCsv = {
                                exportCsvLauncher.launch("gaikwad-transactions-${ExpenseCalculations.getTodayISO()}.csv")
                            },
                            onExportMonthlyPdf = {
                                exportPdfLauncher.launch("gaikwad-statement-${uiState.selectedMonthKey}.pdf")
                            },
                            onSetCurrency = { viewModel.setCurrency(it) },
                            onTogglePrivacy = { viewModel.togglePrivacyMode() },
                            onOpenPinSetup = { viewModel.openPinSetup() },
                            onLockApp = { viewModel.lockApp() },
                            onResetDemoData = { viewModel.resetDemoData() },
                            onClearAllData = { viewModel.clearAllData() }
                        )
                    }
                }
            }
        }

        // Modals & Dialogs
        if (uiState.isAddTxOpen) {
            AddEditTransactionDialog(
                transaction = uiState.editingTransaction,
                currencyCode = settings.currency,
                onDismiss = { viewModel.closeAddTransaction() },
                onSave = { id, title, amountINR, type, category, paymentMethod, date, recurringMonthly, notes, taxDeductible, reimbursable ->
                    viewModel.saveTransaction(
                        id = id,
                        title = title,
                        amountINR = amountINR,
                        type = type,
                        category = category,
                        paymentMethod = paymentMethod,
                        date = date,
                        recurringMonthly = recurringMonthly,
                        notes = notes,
                        taxDeductible = taxDeductible,
                        reimbursable = reimbursable
                    )
                }
            )
        }

        if (uiState.isSmartAddOpen) {
            SmartEntryDialog(
                onDismiss = { viewModel.closeSmartAdd() },
                onParseAndAdd = { text -> viewModel.parseAndAddSmartEntry(text) }
            )
        }

        if (uiState.detailTransaction != null) {
            TransactionDetailDialog(
                transaction = uiState.detailTransaction!!,
                currencyCode = settings.currency,
                onDismiss = { viewModel.closeDetail() },
                onEdit = {
                    val tx = uiState.detailTransaction!!
                    viewModel.closeDetail()
                    viewModel.openAddTransaction(tx)
                },
                onDelete = {
                    viewModel.deleteTransaction(uiState.detailTransaction!!.id)
                }
            )
        }

        if (uiState.isGoalModalOpen) {
            AddEditGoalDialog(
                goal = uiState.editingGoal,
                currencyCode = settings.currency,
                onDismiss = { viewModel.closeGoalModal() },
                onSave = { id, name, target, saved, color ->
                    viewModel.saveGoal(id, name, target, saved, color)
                }
            )
        }

        if (uiState.isPinSetupOpen) {
            PinSettingsModal(
                hasPin = !settings.pinHash.isNullOrBlank(),
                onDismiss = { viewModel.closePinSetup() },
                onSetPin = { pin ->
                    viewModel.setPin(pin) {}
                },
                onRemovePin = {
                    viewModel.removePin()
                    viewModel.closePinSetup()
                }
            )
        }
    }
}

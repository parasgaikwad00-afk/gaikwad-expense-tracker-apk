package com.gaikwad.expensetracker

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gaikwad.expensetracker.data.sync.SyncPhase
import com.gaikwad.expensetracker.ui.ExpenseViewModel
import com.gaikwad.expensetracker.ui.ScreenTab
import com.gaikwad.expensetracker.ui.components.AddEditGoalDialog
import com.gaikwad.expensetracker.ui.components.AddEditTransactionDialog
import com.gaikwad.expensetracker.ui.components.PinLockScreen
import com.gaikwad.expensetracker.ui.components.PinSettingsModal
import com.gaikwad.expensetracker.ui.components.SmartEntryDialog
import com.gaikwad.expensetracker.ui.components.TransactionDetailDialog
import com.gaikwad.expensetracker.ui.components.UpiConfirmationDialog
import com.gaikwad.expensetracker.ui.components.VerifyPinForBiometricDialog
import com.gaikwad.expensetracker.ui.screens.AnalyticsScreen
import com.gaikwad.expensetracker.ui.screens.BudgetScreen
import com.gaikwad.expensetracker.ui.screens.CalendarScreen
import com.gaikwad.expensetracker.ui.screens.HomeScreen
import com.gaikwad.expensetracker.ui.screens.SettingsScreen
import com.gaikwad.expensetracker.ui.screens.ThemeStudioScreen
import com.gaikwad.expensetracker.ui.screens.TransactionsScreen
import com.gaikwad.expensetracker.ui.screens.UpiDetectionScreen
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.ui.theme.AppThemeTokens
import com.gaikwad.expensetracker.ui.theme.GaikwadExpenseTrackerTheme
import com.gaikwad.expensetracker.ui.theme.NavVisualStyle
import com.gaikwad.expensetracker.util.BiometricAuthHelper
import com.gaikwad.expensetracker.util.ExpenseCalculations
import com.gaikwad.expensetracker.util.findFragmentActivity

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MainApp()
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
    val pendingUpiDetections by viewModel.pendingUpiDetections.collectAsStateWithLifecycle()
    val upiDetectionHistory by viewModel.upiDetectionHistory.collectAsStateWithLifecycle()
    val themeCustomization by viewModel.themeCustomization.collectAsStateWithLifecycle()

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

    // Re-lock app when returning from background and refresh notification listener permission on resume
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshNotificationAccess(context)
                    viewModel.refreshBiometricCapability(context)
                }
                Lifecycle.Event.ON_STOP -> {
                    val isConfigChange = (context as? ComponentActivity)?.isChangingConfigurations == true
                    if (!isConfigChange) {
                        viewModel.onAppBackgrounded()
                    }
                }
                else -> Unit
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

    // Trigger BiometricPrompt after 4-digit PIN authentication succeeds when enabling biometrics
    LaunchedEffect(uiState.pendingBiometricEnrollmentAfterPin) {
        if (uiState.pendingBiometricEnrollmentAfterPin) {
            viewModel.consumePendingBiometricEnrollmentAfterPin()
            val activity = context.findFragmentActivity()
            if (activity != null) {
                BiometricAuthHelper.promptBiometricUnlock(
                    activity = activity,
                    title = "Enable Biometric Unlock",
                    subtitle = "Confirm your fingerprint or face to enable quick unlock",
                    negativeButtonText = "Cancel",
                    onSuccess = {
                        viewModel.setBiometricEnabled(true)
                    },
                    onError = { errorCode, err ->
                        if (errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                            errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE
                        ) {
                            viewModel.refreshBiometricCapability(context)
                        }
                        viewModel.showToast("Biometric verification failed: $err")
                    },
                    onCancelled = {
                        viewModel.showToast("Biometric setup cancelled")
                    }
                )
            } else {
                viewModel.showToast("Unable to open biometric prompt from this host.")
            }
        }
    }

    // Handle Android system back press: close theme preview -> theme studio -> UPI center -> return to Home
    BackHandler(enabled = uiState.previewThemeId != null) {
        viewModel.clearThemePreview()
    }
    BackHandler(enabled = uiState.previewThemeId == null && uiState.isThemeStudioOpen) {
        viewModel.closeThemeStudio()
    }
    BackHandler(enabled = uiState.previewThemeId == null && !uiState.isThemeStudioOpen && uiState.isUpiCenterOpen) {
        viewModel.closeUpiCenter()
    }
    BackHandler(
        enabled = uiState.previewThemeId == null &&
            !uiState.isThemeStudioOpen &&
            !uiState.isUpiCenterOpen &&
            uiState.activeTab != ScreenTab.HOME
    ) {
        viewModel.selectTab(ScreenTab.HOME)
    }

    // Security PIN Lock check (hold splash surface until initial settings & theme load complete)
    val isAppLocked = !settings.pinHash.isNullOrBlank() && (settings.isLocked || !uiState.isSessionUnlocked)

    // Attempt silent Google Auto-Sign-In only after PIN check passes
    LaunchedEffect(uiState.isSettingsLoaded, isAppLocked) {
        if (uiState.isSettingsLoaded && !isAppLocked) {
            viewModel.attemptAutoSignIn(context)
        }
    }

    GaikwadExpenseTrackerTheme(customization = themeCustomization) {
        val tokens = AppTheme.tokens
        val hostActivity = context as? ComponentActivity
        SideEffect {
            try {
                hostActivity?.enableEdgeToEdge(
                    statusBarStyle = if (tokens.isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (tokens.isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            } catch (_: Throwable) {
            }
        }

        if (!uiState.isSettingsLoaded || !uiState.isThemeLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(tokens.canvasGradientColors))
                    .testTag("startup_loading_screen")
            )
        } else if (isAppLocked) {
            PinLockScreen(
                lockoutUntilMillis = settings.pinLockoutUntilMillis,
                failedAttempts = settings.failedPinAttempts,
                biometricEnabled = settings.biometricEnabled && uiState.biometricCapability.isAvailable,
                biometricNotice = uiState.biometricNotice,
                onUnlockWithBiometric = {
                    val act = context.findFragmentActivity()
                    if (act != null) {
                        BiometricAuthHelper.promptBiometricUnlock(
                            activity = act,
                            onSuccess = { viewModel.unlockApp() },
                            onError = { errorCode, err ->
                                if (errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                                    errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE ||
                                    errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT
                                ) {
                                    viewModel.refreshBiometricCapability(context)
                                } else {
                                    viewModel.showToast(err.ifBlank { "Use your 4-digit PIN to unlock" })
                                }
                            }
                        )
                    }
                },
                onVerifyPin = { pin, callback ->
                    viewModel.verifyPinDetailed(pin, callback)
                },
                onForgotPinReset = {
                    viewModel.resetAppAfterForgottenPin()
                }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(tokens.canvasGradientColors))
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    topBar = {
                        if (!uiState.isThemeStudioOpen) {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = settings.trackerName,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.primary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                actions = {
                                    // Pending UPI Detections Pill
                                    if (pendingUpiDetections.isNotEmpty() && !uiState.isUpiCenterOpen) {
                                        Surface(
                                            shape = tokens.chipShape,
                                            color = tokens.primary.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.30f)),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clickable { viewModel.openUpiCenter() }
                                                .testTag("topbar_upi_pending_btn")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.NotificationsActive,
                                                    contentDescription = "${pendingUpiDetections.size} pending UPI transactions",
                                                    tint = tokens.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "${pendingUpiDetections.size} UPI",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = tokens.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    // Cloud Sync Status Indicator Pill
                                    if (!syncState.userUid.isNullOrBlank() || syncState.pendingCount > 0) {
                                        val (tintColor, iconVec, statusLabel) = when (syncState.phase) {
                                            SyncPhase.SYNCING -> Triple(tokens.primary, Icons.Default.CloudSync, "Syncing")
                                            SyncPhase.SYNCED -> Triple(tokens.success, Icons.Default.CloudDone, "Synced")
                                            SyncPhase.OFFLINE -> Triple(tokens.warning, Icons.Default.CloudOff, "${syncState.pendingCount}q")
                                            SyncPhase.ERROR -> Triple(tokens.error, Icons.Default.ErrorOutline, "Error")
                                            SyncPhase.SIGNED_OUT -> Triple(tokens.warning, Icons.Default.CloudOff, "${syncState.pendingCount}q")
                                        }
                                        Surface(
                                            shape = tokens.chipShape,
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
                                            tint = tokens.primary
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
                                                tint = tokens.primary
                                            )
                                        }
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    scrolledContainerColor = tokens.surface.copy(alpha = 0.92f)
                                )
                            )
                        }
                    },
                    bottomBar = {
                        if (!uiState.isUpiCenterOpen && !uiState.isThemeStudioOpen) {
                            ThemedBottomNavigationBar(
                                activeTab = uiState.activeTab,
                                tokens = tokens,
                                onSelectTab = { viewModel.selectTab(it) }
                            )
                        }
                    },
                    floatingActionButton = {
                        if (!uiState.isUpiCenterOpen &&
                            !uiState.isThemeStudioOpen &&
                            uiState.activeTab != ScreenTab.SETTINGS
                        ) {
                            FloatingActionButton(
                                onClick = { viewModel.openAddTransaction(null) },
                                shape = tokens.buttonShape,
                                containerColor = tokens.primary,
                                contentColor = tokens.onPrimary,
                                modifier = Modifier.testTag("fab_add_transaction")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add Transaction")
                            }
                        }
                    },
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = tokens.dialogBackground,
                                contentColor = tokens.textPrimary,
                                actionColor = tokens.primary,
                                shape = tokens.dialogShape
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (uiState.isThemeStudioOpen) {
                            ThemeStudioScreen(
                                customization = themeCustomization,
                                previewThemeId = uiState.previewThemeId,
                                previewAppearanceMode = uiState.previewAppearanceMode,
                                onBack = { viewModel.closeThemeStudio() },
                                onSelectTheme = { viewModel.selectTheme(it) },
                                onPreviewTheme = { id, mode -> viewModel.previewTheme(id, mode) },
                                onClearPreview = { viewModel.clearThemePreview() },
                                onApplyPreview = { viewModel.applyPreviewedTheme() },
                                onSetAppearanceMode = { viewModel.setAppearanceMode(it) },
                                onSetReducedMotion = { viewModel.setReducedMotion(it) },
                                onSetGlassEffects = { viewModel.setGlassEffectsEnabled(it) },
                                onSaveCustomTheme = { name, baseId, hex, preferDark, radiusDp, editingId ->
                                    viewModel.saveCustomTheme(name, baseId, hex, preferDark, radiusDp, editingId)
                                },
                                onRenameCustomTheme = { id, newName -> viewModel.renameCustomTheme(id, newName) },
                                onDuplicateTheme = { viewModel.duplicateThemeAsCustom(it) },
                                onDeleteCustomTheme = { viewModel.deleteCustomTheme(it) },
                                onResetToDefault = { viewModel.resetToDefaultTheme() }
                            )
                        } else if (uiState.isUpiCenterOpen) {
                            UpiDetectionScreen(
                                settings = settings,
                                hasNotificationAccess = uiState.hasNotificationAccess,
                                pendingDetections = pendingUpiDetections,
                                historyDetections = upiDetectionHistory,
                                onBack = { viewModel.closeUpiCenter() },
                                onToggleUpiDetection = { enabled ->
                                    viewModel.setUpiDetectionEnabled(enabled, context)
                                },
                                onOpenNotificationAccessSettings = {
                                    viewModel.openNotificationAccessSettings(context)
                                },
                                onQuickConfirmDetection = { detection ->
                                    viewModel.quickConfirmUpiDetection(detection)
                                },
                                onEditDetection = { detection ->
                                    viewModel.openUpiReview(detection)
                                },
                                onDismissDetection = { id ->
                                    viewModel.dismissUpiDetection(id)
                                },
                                onClearHistory = {
                                    viewModel.clearUpiHistory()
                                }
                            )
                        } else {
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
                                        onOpenAddTransaction = { viewModel.openAddTransaction(null) },
                                        pendingUpiDetections = pendingUpiDetections,
                                        hasNotificationAccess = uiState.hasNotificationAccess,
                                        onOpenUpiCenter = { viewModel.openUpiCenter() },
                                        onQuickConfirmUpi = { viewModel.quickConfirmUpiDetection(it) },
                                        onEditUpi = { viewModel.openUpiReview(it) },
                                        onDismissUpi = { viewModel.dismissUpiDetection(it) }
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
                                        onClearAllData = { viewModel.clearAllData() },
                                        hasNotificationAccess = uiState.hasNotificationAccess,
                                        pendingUpiCount = pendingUpiDetections.size,
                                        onToggleUpiDetection = { enabled ->
                                            viewModel.setUpiDetectionEnabled(enabled, context)
                                        },
                                        onOpenUpiCenter = { viewModel.openUpiCenter() },
                                        onOpenNotificationAccessSettings = {
                                            viewModel.openNotificationAccessSettings(context)
                                        },
                                        biometricCapability = uiState.biometricCapability,
                                        biometricNotice = uiState.biometricNotice,
                                        onOpenBiometricEnrollmentSettings = {
                                            if (!BiometricAuthHelper.openBiometricEnrollmentSettings(context)) {
                                                viewModel.showToast("Open Android Settings -> Security to enroll fingerprint or face")
                                            }
                                        },
                                        onToggleBiometric = { enabled ->
                                            if (enabled) {
                                                viewModel.requestEnableBiometricUnlock(context)
                                            } else {
                                                viewModel.setBiometricEnabled(false)
                                            }
                                        },
                                        appearanceMode = themeCustomization.appearanceMode,
                                        onOpenThemeStudio = { viewModel.openThemeStudio() }
                                    )
                                }
                            }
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

        if (uiState.isVerifyPinForBiometricOpen) {
            VerifyPinForBiometricDialog(
                lockoutUntilMillis = settings.pinLockoutUntilMillis,
                onDismiss = { viewModel.cancelVerifyPinForBiometric() },
                onVerifyPin = { pin, callback ->
                    viewModel.verifyPinToEnableBiometric(pin, callback)
                }
            )
        }

        if (uiState.reviewingUpiDetection != null) {
            UpiConfirmationDialog(
                detection = uiState.reviewingUpiDetection!!,
                currencyCode = settings.currency,
                onDismissDialog = { viewModel.closeUpiReview() },
                onDismissDetection = { id -> viewModel.dismissUpiDetection(id) },
                onConfirm = { detectionId, title, amountINR, type, category, date, notes ->
                    viewModel.confirmUpiDetection(
                        detectionId = detectionId,
                        title = title,
                        amountINR = amountINR,
                        type = type,
                        category = category,
                        date = date,
                        notes = notes
                    )
                }
            )
        }
        }
    }
}

@Composable
private fun ThemedBottomNavigationBar(
    activeTab: ScreenTab,
    tokens: AppThemeTokens,
    onSelectTab: (ScreenTab) -> Unit
) {
    val tabs = listOf(
        ScreenTab.HOME to Icons.Default.Home,
        ScreenTab.TRANSACTIONS to Icons.Default.CreditCard,
        ScreenTab.ANALYTICS to Icons.Default.BarChart,
        ScreenTab.CALENDAR to Icons.Default.CalendarMonth,
        ScreenTab.BUDGET to Icons.Default.Savings,
        ScreenTab.SETTINGS to Icons.Default.Settings
    )

    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = tokens.navSelectedIcon,
        selectedTextColor = tokens.navSelectedText,
        indicatorColor = tokens.navIndicator,
        unselectedIconColor = tokens.navUnselectedIcon,
        unselectedTextColor = tokens.navUnselectedText
    )

    val barContent: @Composable () -> Unit = {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp
        ) {
            tabs.forEach { (tab, icon) ->
                val isSelected = activeTab == tab
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelectTab(tab) },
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
                    colors = itemColors,
                    modifier = Modifier.testTag("nav_item_${tab.name.lowercase()}")
                )
            }
        }
    }

    when (tokens.navVisualStyle) {
        NavVisualStyle.FLOATING_PILL -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = tokens.navBackground,
                    border = BorderStroke(1.dp, tokens.navBorder),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    barContent()
                }
            }
        }

        NavVisualStyle.GLASS_BAR -> {
            Surface(
                color = tokens.navBackground,
                border = BorderStroke(1.dp, tokens.navBorder),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                barContent()
            }
        }

        NavVisualStyle.MINIMAL_HAIRLINE -> {
            Surface(
                color = tokens.navBackground,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    HorizontalDivider(color = tokens.divider, thickness = 1.dp)
                    barContent()
                }
            }
        }

        NavVisualStyle.BOTTOM_DOCKED -> {
            Surface(
                color = tokens.navBackground,
                border = BorderStroke(0.5.dp, tokens.navBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                barContent()
            }
        }
    }
}


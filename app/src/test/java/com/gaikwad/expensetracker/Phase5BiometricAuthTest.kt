package com.gaikwad.expensetracker

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.biometric.BiometricManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gaikwad.expensetracker.data.AppDatabase
import com.gaikwad.expensetracker.data.ExpenseRepository
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.sync.SyncUiState
import com.gaikwad.expensetracker.ui.ExpenseViewModel
import com.gaikwad.expensetracker.ui.components.PinLockScreen
import com.gaikwad.expensetracker.ui.components.VerifyPinForBiometricDialog
import com.gaikwad.expensetracker.ui.screens.SettingsScreen
import com.gaikwad.expensetracker.ui.theme.MyApplicationTheme
import com.gaikwad.expensetracker.util.BiometricAuthHelper
import com.gaikwad.expensetracker.util.BiometricCapability
import com.gaikwad.expensetracker.util.BiometricPreferenceStore
import com.gaikwad.expensetracker.util.PinVerifyResult
import com.gaikwad.expensetracker.util.findFragmentActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5BiometricAuthTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var application: Application
    private val storesToClear = mutableListOf<ViewModelStore>()
    private val dbsToClose = mutableListOf<AppDatabase>()

    @Before
    fun setup() {
        application = ApplicationProvider.getApplicationContext()
        context = application
        runBlocking {
            BiometricPreferenceStore(context).setBiometricEnabled(false)
        }
    }

    @After
    fun tearDown() {
        storesToClear.forEach { it.clear() }
        storesToClear.clear()
        ShadowLooper.idleMainLooper()
        dbsToClose.forEach { it.close() }
        dbsToClose.clear()
        runBlocking {
            BiometricPreferenceStore(context).setBiometricEnabled(false)
        }
    }

    private fun openInMemoryDb(): AppDatabase {
        return Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also { dbsToClose.add(it) }
    }

    private fun createManagedViewModel(
        db: AppDatabase,
        capProvider: (Context) -> BiometricCapability
    ): ExpenseViewModel {
        val store = ViewModelStore().also { storesToClear.add(it) }
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ExpenseViewModel(
                    application = application,
                    database = db,
                    observeNetworkChanges = false,
                    biometricCapabilityChecker = capProvider
                ) as T
            }
        }
        return ViewModelProvider(store, factory)[ExpenseViewModel::class.java]
    }

    @Test
    fun mainActivityIsFragmentActivityForBiometricPromptSupport() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(activity is FragmentActivity)
        assertNotNull(activity.findFragmentActivity())
        controller.pause().stop().destroy()
    }

    @Test
    fun cannotEnableBiometricWithoutPinSetup() {
        val db = openInMemoryDb()
        val repo = ExpenseRepository(db)
        runBlocking {
            AppDatabase.ensureDefaultSettings(db)
            assertFalse(repo.setBiometricEnabled(true))
            assertFalse(db.appSettingsDao().getSettingsSnapshot()!!.biometricEnabled)
        }

        val readyCap = BiometricCapability(
            isAvailable = true,
            canEnroll = false,
            hasHardware = true,
            hasFingerprint = true,
            hasFace = true,
            statusCode = BiometricManager.BIOMETRIC_SUCCESS,
            statusDescription = "Biometric authentication is ready on this device"
        )
        val vm = createManagedViewModel(db) { readyCap }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.uiState.value.isSettingsLoaded
        }

        vm.requestEnableBiometricUnlock(context)
        ShadowLooper.idleMainLooper()

        assertTrue(vm.uiState.value.isPinSetupOpen)
        assertFalse(vm.uiState.value.isVerifyPinForBiometricOpen)
        assertFalse(runBlocking { BiometricPreferenceStore(context).isBiometricEnabled() })
    }

    @Test
    fun requiresPinAuthenticationAndPreservesLockoutBeforeEnablingBiometrics() {
        val db = openInMemoryDb()
        val repo = ExpenseRepository(db)
        runBlocking {
            repo.setPin("2580")
        }

        val readyCap = BiometricCapability(
            isAvailable = true,
            canEnroll = false,
            hasHardware = true,
            hasFingerprint = true,
            hasFace = true,
            statusCode = BiometricManager.BIOMETRIC_SUCCESS,
            statusDescription = "Biometric authentication is ready on this device"
        )
        val vm = createManagedViewModel(db) { readyCap }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.uiState.value.isSettingsLoaded && !vm.appSettings.value.pinHash.isNullOrBlank()
        }

        // Requesting biometric enable requires PIN dialog first
        vm.requestEnableBiometricUnlock(context)
        assertTrue(vm.uiState.value.isVerifyPinForBiometricOpen)
        assertFalse(vm.uiState.value.pendingBiometricEnrollmentAfterPin)

        // Wrong PIN fails and does not trigger biometric prompt
        var wrongResult: PinVerifyResult? = null
        vm.verifyPinToEnableBiometric("9999") { wrongResult = it }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            wrongResult != null
        }
        assertTrue(wrongResult is PinVerifyResult.InvalidPin)
        assertTrue(vm.uiState.value.isVerifyPinForBiometricOpen)
        assertFalse(vm.uiState.value.pendingBiometricEnrollmentAfterPin)

        // Valid PIN unlocks biometric prompt step
        var okResult: PinVerifyResult? = null
        vm.verifyPinToEnableBiometric("2580") { okResult = it }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            okResult != null
        }
        assertEquals(PinVerifyResult.Success, okResult)
        assertFalse(vm.uiState.value.isVerifyPinForBiometricOpen)
        assertTrue(vm.uiState.value.pendingBiometricEnrollmentAfterPin)

        // After BiometricPrompt succeeds, DataStore persists enabled preference
        vm.setBiometricEnabled(true)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.appSettings.value.biometricEnabled
        }
        assertTrue(runBlocking { BiometricPreferenceStore(context).isBiometricEnabled() })

        // Removing PIN automatically clears biometric preference
        vm.removePin()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            !vm.appSettings.value.biometricEnabled && vm.appSettings.value.pinHash == null
        }
        assertFalse(runBlocking { BiometricPreferenceStore(context).isBiometricEnabled() })
    }

    @Test
    fun enrollmentChangeSafelyDisablesBiometricAndFallsBackToPin() {
        val db = openInMemoryDb()
        val repo = ExpenseRepository(db)
        runBlocking {
            repo.setPin("1122")
            repo.setBiometricEnabled(true)
            BiometricPreferenceStore(context).setBiometricEnabled(true)
        }

        var currentCap = BiometricCapability(
            isAvailable = true,
            canEnroll = false,
            hasHardware = true,
            hasFingerprint = true,
            hasFace = false,
            statusCode = BiometricManager.BIOMETRIC_SUCCESS,
            statusDescription = "Biometric authentication is ready on this device"
        )
        val vm = createManagedViewModel(db) { currentCap }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.uiState.value.isSettingsLoaded && vm.appSettings.value.biometricEnabled
        }

        // Simulate user removing fingerprints in Android Settings
        currentCap = BiometricCapability(
            isAvailable = false,
            canEnroll = true,
            hasHardware = true,
            hasFingerprint = true,
            hasFace = false,
            statusCode = BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            statusDescription = "No fingerprint or face is enrolled in Android Settings"
        )
        vm.refreshBiometricCapability(context)

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            !vm.appSettings.value.biometricEnabled && vm.uiState.value.biometricNotice != null
        }
        assertFalse(runBlocking { BiometricPreferenceStore(context).isBiometricEnabled() })
        assertNotNull(vm.uiState.value.biometricNotice)
    }

    @Test
    fun settingsScreenDisplaysBiometricAvailabilityAndToggleWorks() {
        val bioCap = BiometricCapability(
            isAvailable = true,
            canEnroll = false,
            hasHardware = true,
            hasFingerprint = true,
            hasFace = true,
            statusCode = BiometricManager.BIOMETRIC_SUCCESS,
            statusDescription = "Biometric authentication is ready on this device"
        )

        var toggleCount = 0
        composeTestRule.setContent {
            MyApplicationTheme {
                SettingsScreen(
                    settings = AppSettingsEntity(pinHash = "hash", biometricEnabled = true),
                    syncState = SyncUiState(),
                    selectedMonthKey = "2026-12",
                    pendingBackupPreview = null,
                    isPortabilityBusy = false,
                    onSignInWithGoogle = {},
                    onSignOut = {},
                    onSyncNow = {},
                    onDismissSyncError = {},
                    onExportBackupJson = {},
                    onPickBackupJson = {},
                    onConfirmRestoreBackup = {},
                    onCancelRestoreBackup = {},
                    onExportCsv = {},
                    onExportMonthlyPdf = {},
                    onSetCurrency = {},
                    onTogglePrivacy = {},
                    onOpenPinSetup = {},
                    onLockApp = {},
                    onResetDemoData = {},
                    onClearAllData = {},
                    biometricCapability = bioCap,
                    onToggleBiometric = { toggleCount++ }
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("biometric_settings_switch"))
        composeTestRule.onNodeWithTag("biometric_settings_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biometric_status_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biometric_methods_availability").assertIsDisplayed()
        composeTestRule.onNodeWithText("Biometric Authentication").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biometric_settings_switch").performClick()
        assertEquals(1, toggleCount)
    }

    @Test
    fun lockScreenDisplaysBiometricButtonAndVerifyPinDialogWorks() {
        var biometricClicked = false
        var verifiedPin: String? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                PinLockScreen(
                    onVerifyPin = { pin, cb ->
                        verifiedPin = pin
                        cb(PinVerifyResult.Success)
                    },
                    biometricEnabled = true,
                    biometricNotice = null,
                    onUnlockWithBiometric = { biometricClicked = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        assertTrue(biometricClicked)
        composeTestRule.onNodeWithTag("biometric_unlock_btn").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("pin_keypad_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_keypad_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_keypad_3").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_keypad_4").performScrollTo().performClick()
        assertEquals("1234", verifiedPin)
    }

    @Test
    fun verifyPinForBiometricDialogValidatesFourDigitPin() {
        var submittedPin: String? = null
        composeTestRule.setContent {
            MyApplicationTheme {
                VerifyPinForBiometricDialog(
                    lockoutUntilMillis = 0L,
                    onDismiss = {},
                    onVerifyPin = { pin, cb ->
                        submittedPin = pin
                        cb(PinVerifyResult.Success)
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("confirm_verify_pin_biometric_btn").performClick()
        composeTestRule.onNodeWithTag("verify_pin_biometric_error").assertIsDisplayed()
        assertEquals(null, submittedPin)

        composeTestRule.onNodeWithTag("verify_pin_biometric_input").performTextInput("4321")
        composeTestRule.onNodeWithTag("confirm_verify_pin_biometric_btn").performClick()
        assertEquals("4321", submittedPin)
    }

    @Test
    fun checkBiometricCapabilityReportsFingerprintAndFaceFeaturesAccurately() {
        val shadowPm = shadowOf(context.packageManager)

        // No biometric hardware features
        shadowPm.setSystemFeature(PackageManager.FEATURE_FINGERPRINT, false)
        shadowPm.setSystemFeature(PackageManager.FEATURE_FACE, false)
        shadowPm.setSystemFeature(PackageManager.FEATURE_IRIS, false)
        val noneCap = BiometricAuthHelper.checkBiometricCapability(context)
        val expectedNoneAuth = BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        assertEquals(expectedNoneAuth, noneCap.statusCode)
        assertEquals(expectedNoneAuth == BiometricManager.BIOMETRIC_SUCCESS, noneCap.isAvailable)
        assertFalse(noneCap.hasFace)

        // Fingerprint + Face hardware declared (actual enrollment/availability still depends on OS)
        shadowPm.setSystemFeature(PackageManager.FEATURE_FINGERPRINT, true)
        shadowPm.setSystemFeature(PackageManager.FEATURE_FACE, true)
        val comboCap = BiometricAuthHelper.checkBiometricCapability(context)
        assertTrue(comboCap.hasFingerprint)
        assertTrue(comboCap.hasFace)
        assertTrue(comboCap.availabilitySummary.contains("Fingerprint"))
        assertTrue(comboCap.availabilitySummary.contains("Face"))
        assertFalse(comboCap.statusDescription.isBlank())
    }

    @Test
    fun onAppBackgroundedLocksWhenPinIsConfiguredAndStaysUnlockedWithoutPin() {
        val db = openInMemoryDb()
        val repo = ExpenseRepository(db)
        val readyCap = BiometricCapability(
            isAvailable = true,
            canEnroll = false,
            hasHardware = true,
            hasFingerprint = true,
            hasFace = true,
            statusCode = BiometricManager.BIOMETRIC_SUCCESS,
            statusDescription = "Biometric authentication is ready on this device"
        )
        val vm = createManagedViewModel(db) { readyCap }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.uiState.value.isSettingsLoaded
        }

        // Without a PIN, backgrounding does not lock the app
        vm.onAppBackgrounded()
        ShadowLooper.idleMainLooper()
        assertTrue(vm.uiState.value.isSessionUnlocked)

        // With a PIN set, backgrounding locks both session state and persisted Room flag
        runBlocking {
            repo.setPin("3579")
            repo.setAppLocked(false)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            !vm.appSettings.value.pinHash.isNullOrBlank()
        }
        vm.unlockApp()
        assertTrue(vm.uiState.value.isSessionUnlocked)

        vm.onAppBackgrounded()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            !vm.uiState.value.isSessionUnlocked && runBlocking { db.appSettingsDao().getSettingsSnapshot()?.isLocked == true }
        }
        assertFalse(vm.uiState.value.isSessionUnlocked)
    }

    @Test
    fun progressivePinLockoutBlocksBothUnlockAndBiometricEnablement() = runBlocking {
        val db = openInMemoryDb()
        val repo = ExpenseRepository(db)
        assertTrue(repo.setPin("6420"))

        val t0 = 1_750_000_000_000L
        // First 4 invalid attempts increment failures without lockout
        repeat(4) { attempt ->
            val r = repo.verifyPinDetailed("0000", nowMillis = t0 + attempt * 100L)
            assertTrue("Attempt ${attempt + 1} should be InvalidPin", r is PinVerifyResult.InvalidPin)
        }

        // 5th invalid attempt triggers 30s lockout
        val fifth = repo.verifyPinDetailed("0000", nowMillis = t0 + 500L)
        assertTrue(fifth is PinVerifyResult.LockedOut)
        assertEquals(30_000L, (fifth as PinVerifyResult.LockedOut).remainingMillis)

        // Correct PIN while locked out must still be rejected
        val correctDuringLockout = repo.verifyPinDetailed("6420", nowMillis = t0 + 1_000L)
        assertTrue(correctDuringLockout is PinVerifyResult.LockedOut)

        // After lockout expires, another wrong attempt escalates to >= 60s lockout
        val sixth = repo.verifyPinDetailed("0000", nowMillis = t0 + 31_000L)
        assertTrue(sixth is PinVerifyResult.LockedOut)
        assertTrue((sixth as PinVerifyResult.LockedOut).remainingMillis >= 60_000L)

        // After escalated lockout expires, valid PIN succeeds and resets failure count
        val recovered = repo.verifyPinDetailed("6420", nowMillis = t0 + 120_000L)
        assertEquals(PinVerifyResult.Success, recovered)
        val settingsAfter = db.appSettingsDao().getSettingsSnapshot()!!
        assertEquals(0, settingsAfter.failedPinAttempts)
        assertEquals(0L, settingsAfter.pinLockoutUntilMillis)

        // Confirm ViewModel biometric enablement path enforces real-time lockout
        val now = System.currentTimeMillis()
        repeat(5) { repo.verifyPinDetailed("0000", nowMillis = now) }
        val vm = createManagedViewModel(db) { BiometricCapability(isAvailable = true) }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.uiState.value.isSettingsLoaded
        }
        var bioVerifyResult: PinVerifyResult? = null
        vm.verifyPinToEnableBiometric("6420") { bioVerifyResult = it }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            bioVerifyResult != null
        }
        assertTrue(bioVerifyResult is PinVerifyResult.LockedOut)
        assertFalse(vm.uiState.value.pendingBiometricEnrollmentAfterPin)
    }
}

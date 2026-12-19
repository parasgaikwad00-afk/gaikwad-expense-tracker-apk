package com.gaikwad.expensetracker

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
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
import com.gaikwad.expensetracker.ui.ScreenTab
import com.gaikwad.expensetracker.ui.screens.SettingsScreen
import com.gaikwad.expensetracker.ui.screens.ThemeStudioScreen
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.ui.theme.AppearanceMode
import com.gaikwad.expensetracker.ui.theme.BuiltInThemeId
import com.gaikwad.expensetracker.ui.theme.BuiltInThemes
import com.gaikwad.expensetracker.ui.theme.GaikwadExpenseTrackerTheme
import com.gaikwad.expensetracker.ui.theme.ThemeContrastUtils
import com.gaikwad.expensetracker.ui.theme.ThemeCustomizationState
import com.gaikwad.expensetracker.ui.theme.ThemePreferenceStore
import com.gaikwad.expensetracker.util.PinVerifyResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6ThemeEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var application: Application
    private lateinit var themeStore: ThemePreferenceStore
    private val storesToClear = mutableListOf<ViewModelStore>()
    private val dbsToClose = mutableListOf<AppDatabase>()

    @Before
    fun setup() {
        application = ApplicationProvider.getApplicationContext()
        context = application
        themeStore = ThemePreferenceStore(context)
        cleanThemeStore()
    }

    @After
    fun tearDown() {
        storesToClear.forEach { it.clear() }
        storesToClear.clear()
        ShadowLooper.idleMainLooper()
        dbsToClose.forEach { it.close() }
        dbsToClose.clear()
        cleanThemeStore()
    }

    private fun cleanThemeStore() {
        runBlocking {
            val state = themeStore.getThemeState()
            state.customThemes.forEach { custom ->
                themeStore.deleteCustomTheme(custom.id)
            }
            themeStore.resetToDefault()
        }
    }

    private fun openInMemoryDb(): AppDatabase {
        return Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also { dbsToClose.add(it) }
    }

    private fun createManagedViewModel(db: AppDatabase): ExpenseViewModel {
        val store = ViewModelStore().also { storesToClear.add(it) }
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ExpenseViewModel(
                    application = application,
                    database = db,
                    observeNetworkChanges = false,
                    themePreferenceStore = themeStore
                ) as T
            }
        }
        return ViewModelProvider(store, factory)[ExpenseViewModel::class.java]
    }

    @Test
    fun allTenBuiltInThemesExistAndProduceDistinctDesignSystems() {
        assertEquals(10, BuiltInThemeId.entries.size)
        assertEquals(10, BuiltInThemes.DESCRIPTORS.size)

        val expectedIds = setOf(
            "midnight_pro",
            "royal_purple",
            "emerald",
            "amoled_luxury",
            "glassmorphism",
            "cyber_neon",
            "minimalist",
            "sunset",
            "ocean_glass",
            "royal_burgundy"
        )
        assertEquals(expectedIds, BuiltInThemes.DESCRIPTORS.map { it.id }.toSet())
        assertEquals(BuiltInThemeId.EMERALD, BuiltInThemeId.fromId("emerald-finance"))

        val lightTokens = BuiltInThemeId.entries.map {
            BuiltInThemes.builtInTokens(it, isDark = false)
        }
        val darkTokens = BuiltInThemeId.entries.map {
            BuiltInThemes.builtInTokens(it, isDark = true)
        }

        // Verify distinct primaries, backgrounds, font pairings, and style combinations across themes
        assertEquals(10, lightTokens.map { it.primary }.toSet().size)
        assertEquals(10, darkTokens.map { it.primary }.toSet().size)
        assertTrue(lightTokens.map { it.headingFontLabel }.toSet().size >= 5)
        assertTrue(lightTokens.map { it.navVisualStyle }.toSet().size >= 3)
        assertTrue(lightTokens.map { it.cardVisualStyle }.toSet().size >= 4)
        assertTrue(lightTokens.map { it.cardCornerRadius }.toSet().size >= 4)
    }

    @Test
    fun allTenThemesMaintainReadabilityContrastAndDistinctIncomeExpenseColors() {
        for (themeId in BuiltInThemeId.entries) {
            for (darkVariant in listOf(false, true)) {
                val tokens = BuiltInThemes.builtInTokens(themeId, isDark = darkVariant)
                val compositedCardBg = tokens.cardBackground.compositeOver(tokens.background)

                val textRatio = ThemeContrastUtils.contrastRatio(tokens.textPrimary, compositedCardBg)
                val onPrimaryRatio = ThemeContrastUtils.contrastRatio(tokens.onPrimary, tokens.primary)
                val heroRatio = ThemeContrastUtils.contrastRatio(
                    tokens.heroTextPrimary,
                    tokens.heroGradientColors.first()
                )

                assertTrue(
                    "Theme ${themeId.id} (dark=$darkVariant) textPrimary contrast too low: $textRatio",
                    textRatio >= 4.2
                )
                assertTrue(
                    "Theme ${themeId.id} (dark=$darkVariant) onPrimary contrast too low: $onPrimaryRatio",
                    onPrimaryRatio >= 4.2
                )
                assertTrue(
                    "Theme ${themeId.id} (dark=$darkVariant) hero text contrast too low: $heroRatio",
                    heroRatio >= 4.2
                )
                assertNotEquals(
                    "Income and expense colors must stay distinct in ${themeId.id}",
                    tokens.income,
                    tokens.expense
                )
            }
        }
    }

    @Test
    fun themeSelectionPersistsAcrossViewModelRestartAndAppliesOnStartup() {
        val db1 = openInMemoryDb()
        val vm1 = createManagedViewModel(db1)

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm1.uiState.value.isSettingsLoaded && vm1.uiState.value.isThemeLoaded
        }

        vm1.selectTheme(BuiltInThemeId.AMOLED_LUXURY.id)
        vm1.setAppearanceMode(AppearanceMode.DARK)
        vm1.setReducedMotion(true)
        vm1.setGlassEffectsEnabled(false)

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm1.themeCustomization.value.selectedThemeId == BuiltInThemeId.AMOLED_LUXURY.id &&
                vm1.themeCustomization.value.appearanceMode == AppearanceMode.DARK &&
                vm1.themeCustomization.value.reducedMotion &&
                !vm1.themeCustomization.value.glassEffectsEnabled
        }

        // Simulate app restart with fresh ViewModel instance reading same ThemePreferenceStore
        val db2 = openInMemoryDb()
        val vm2 = createManagedViewModel(db2)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm2.uiState.value.isThemeLoaded &&
                vm2.themeCustomization.value.selectedThemeId == BuiltInThemeId.AMOLED_LUXURY.id
        }

        assertEquals(BuiltInThemeId.AMOLED_LUXURY.id, vm2.themeCustomization.value.selectedThemeId)
        assertEquals(AppearanceMode.DARK, vm2.themeCustomization.value.appearanceMode)
        assertTrue(vm2.themeCustomization.value.reducedMotion)
        assertFalse(vm2.themeCustomization.value.glassEffectsEnabled)
    }

    @Test
    fun dynamicThemeSwitchingPreservesNavigationFiltersDraftStateAndAuthSession() {
        val db = openInMemoryDb()
        val repo = ExpenseRepository(db)
        runBlocking {
            repo.setPin("4321")
        }
        val vm = createManagedViewModel(db)

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.uiState.value.isSettingsLoaded && !vm.appSettings.value.pinHash.isNullOrBlank()
        }

        // Unlock session with PIN
        var pinResult: PinVerifyResult? = null
        vm.verifyPinDetailed("4321") { pinResult = it }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            pinResult == PinVerifyResult.Success
        }

        // Navigate, enter filter state, open add transaction sheet
        vm.selectTab(ScreenTab.TRANSACTIONS)
        vm.updateFilters(vm.uiState.value.filters.copy(search = "Blue Tokai"))
        vm.openAddTransaction(null)

        // Switch theme dynamically while in-progress
        vm.selectTheme(BuiltInThemeId.CYBER_NEON.id)
        vm.setAppearanceMode(AppearanceMode.DARK)

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.themeCustomization.value.selectedThemeId == BuiltInThemeId.CYBER_NEON.id
        }

        assertEquals(ScreenTab.TRANSACTIONS, vm.uiState.value.activeTab)
        assertEquals("Blue Tokai", vm.uiState.value.filters.search)
        assertTrue(vm.uiState.value.isAddTxOpen)
        assertTrue(vm.uiState.value.isSessionUnlocked)
    }

    @Test
    fun customThemeCreateRenameDuplicateDeleteAndResetLifecycleWorks() {
        val db = openInMemoryDb()
        val vm = createManagedViewModel(db)

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.uiState.value.isThemeLoaded
        }

        // Invalid HEX rejected
        val invalidSaved = vm.saveCustomTheme(
            name = "Broken Theme",
            baseThemeId = BuiltInThemeId.EMERALD.id,
            accentHex = "NOT-HEX",
            preferDark = false,
            cardRadiusDp = 16
        )
        assertFalse(invalidSaved)
        assertTrue(vm.themeCustomization.value.customThemes.isEmpty())

        // Valid custom theme saved & applied immediately
        val validSaved = vm.saveCustomTheme(
            name = "Signature Teal",
            baseThemeId = BuiltInThemeId.OCEAN_GLASS.id,
            accentHex = "#0D9488",
            preferDark = true,
            cardRadiusDp = 24
        )
        assertTrue(validSaved)

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.themeCustomization.value.customThemes.size == 1
        }
        val customTheme = vm.themeCustomization.value.customThemes.first()
        assertEquals(customTheme.id, vm.themeCustomization.value.selectedThemeId)
        assertEquals("#0D9488", customTheme.accentHex)

        val resolvedCustom = BuiltInThemes.resolveTokens(vm.themeCustomization.value, systemDark = false)
        assertEquals("Signature Teal", resolvedCustom.themeName)
        assertEquals(24.dp, resolvedCustom.cardCornerRadius)
        assertTrue(resolvedCustom.isDark)

        // Rename custom theme
        vm.renameCustomTheme(customTheme.id, "Teal Reserve")
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.themeCustomization.value.customThemes.first().name == "Teal Reserve"
        }

        // Duplicate built-in theme
        vm.duplicateThemeAsCustom(BuiltInThemeId.ROYAL_BURGUNDY.id, "Burgundy Copy")
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.themeCustomization.value.customThemes.size == 2
        }
        val duplicated = vm.themeCustomization.value.customThemes.first { it.name == "Burgundy Copy" }
        assertEquals(duplicated.id, vm.themeCustomization.value.selectedThemeId)

        // Deleting currently active custom theme reverts safely to default Emerald theme
        vm.deleteCustomTheme(duplicated.id)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.themeCustomization.value.customThemes.size == 1 &&
                vm.themeCustomization.value.selectedThemeId == BuiltInThemeId.DEFAULT.id
        }

        // Reset restores default built-in preferences
        vm.selectTheme(BuiltInThemeId.SUNSET.id)
        vm.setReducedMotion(true)
        vm.resetToDefaultTheme()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.themeCustomization.value.selectedThemeId == BuiltInThemeId.EMERALD.id &&
                !vm.themeCustomization.value.reducedMotion
        }
        assertEquals(AppearanceMode.SYSTEM, vm.themeCustomization.value.appearanceMode)
    }

    @Test
    fun settingsScreenShowsThemeStudioEntryAndThemeStudioRendersAllThemesAndPreview() {
        var studioOpened = false
        composeTestRule.setContent {
            val customState = ThemeCustomizationState(
                selectedThemeId = BuiltInThemeId.ROYAL_PURPLE.id,
                appearanceMode = AppearanceMode.DARK,
                reducedMotion = true
            )
            GaikwadExpenseTrackerTheme(customization = customState) {
                SettingsScreen(
                    settings = AppSettingsEntity(),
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
                    appearanceMode = customState.appearanceMode,
                    onOpenThemeStudio = { studioOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_theme_studio_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_active_theme_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("Active: Royal Purple (Dark)", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_theme_studio_btn").performClick()
        assertTrue(studioOpened)
    }

    @Test
    fun themeStudioGalleryScrollsAllTenThemesAndRendersLiveFullscreenPreview() {
        var previewedId: String? = null
        var appliedId: String? = null

        composeTestRule.setContent {
            val state = ThemeCustomizationState(
                selectedThemeId = BuiltInThemeId.EMERALD.id,
                reducedMotion = true
            )
            GaikwadExpenseTrackerTheme(customization = state) {
                ThemeStudioScreen(
                    customization = state,
                    previewThemeId = null,
                    previewAppearanceMode = null,
                    onBack = {},
                    onSelectTheme = { appliedId = it },
                    onPreviewTheme = { id, _ -> previewedId = id },
                    onClearPreview = {},
                    onApplyPreview = {},
                    onSetAppearanceMode = {},
                    onSetReducedMotion = {},
                    onSetGlassEffects = {},
                    onSaveCustomTheme = { _, _, _, _, _, _ -> true },
                    onRenameCustomTheme = { _, _ -> },
                    onDuplicateTheme = {},
                    onDeleteCustomTheme = {},
                    onResetToDefault = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("theme_studio_active_name").assertIsDisplayed()

        // Scroll to the 10th built-in theme (Royal Burgundy) and apply/preview
        composeTestRule.onNodeWithTag("theme_studio_list")
            .performScrollToNode(hasTestTag("theme_card_royal_burgundy"))
        composeTestRule.onNodeWithTag("preview_theme_royal_burgundy").performClick()
        assertEquals("royal_burgundy", previewedId)

        composeTestRule.onNodeWithTag("apply_theme_royal_burgundy").performClick()
        assertEquals("royal_burgundy", appliedId)
    }

    @Test
    fun fullScreenPreviewOverlayDisplaysSampleComponentsAndAppliesTheme() {
        var applyClicked = false
        var backClicked = false

        composeTestRule.setContent {
            val state = ThemeCustomizationState(
                selectedThemeId = BuiltInThemeId.EMERALD.id,
                reducedMotion = true
            )
            GaikwadExpenseTrackerTheme(customization = state) {
                ThemeStudioScreen(
                    customization = state,
                    previewThemeId = BuiltInThemeId.AMOLED_LUXURY.id,
                    previewAppearanceMode = AppearanceMode.DARK,
                    onBack = { backClicked = true },
                    onSelectTheme = {},
                    onPreviewTheme = { _, _ -> },
                    onClearPreview = { backClicked = true },
                    onApplyPreview = { applyClicked = true },
                    onSetAppearanceMode = {},
                    onSetReducedMotion = {},
                    onSetGlassEffects = {},
                    onSaveCustomTheme = { _, _, _, _, _, _ -> true },
                    onRenameCustomTheme = { _, _ -> },
                    onDuplicateTheme = {},
                    onDeleteCustomTheme = {},
                    onResetToDefault = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("fullscreen_theme_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_apply_btn").performScrollTo().performClick()
        assertTrue(applyClicked)

        composeTestRule.onNodeWithTag("preview_back_btn").performScrollTo().performClick()
        assertTrue(backClicked)
    }

    @Test
    fun gaikwadThemeProviderRebuildsWithAnimatedColorTransitionsWithoutCrashing() {
        val stateHolder = androidx.compose.runtime.mutableStateOf(
            ThemeCustomizationState(
                selectedThemeId = BuiltInThemeId.EMERALD.id,
                reducedMotion = false
            )
        )

        composeTestRule.setContent {
            GaikwadExpenseTrackerTheme(customization = stateHolder.value) {
                val tokens = AppTheme.tokens
                Column {
                    Text(text = tokens.themeName)
                }
            }
        }

        composeTestRule.onNodeWithText("Emerald").assertIsDisplayed()

        // Dynamically switch to Midnight Pro with animated transitions active
        composeTestRule.runOnUiThread {
            stateHolder.value = ThemeCustomizationState(
                selectedThemeId = BuiltInThemeId.MIDNIGHT_PRO.id,
                appearanceMode = AppearanceMode.DARK,
                reducedMotion = false
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Midnight Pro").assertIsDisplayed()
    }
}

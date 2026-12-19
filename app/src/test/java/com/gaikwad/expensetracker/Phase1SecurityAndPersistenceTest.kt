package com.gaikwad.expensetracker

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.gaikwad.expensetracker.data.AppDatabase
import com.gaikwad.expensetracker.data.ExpenseRepository
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.ChartTimeframe
import com.gaikwad.expensetracker.data.model.PaymentMethods
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.ui.ExpenseViewModel
import com.gaikwad.expensetracker.ui.components.AddEditGoalDialog
import com.gaikwad.expensetracker.ui.components.AddEditTransactionDialog
import com.gaikwad.expensetracker.ui.components.DepositGoalDialog
import com.gaikwad.expensetracker.ui.components.PinSettingsModal
import com.gaikwad.expensetracker.ui.screens.AnalyticsScreen
import com.gaikwad.expensetracker.ui.screens.BudgetScreen
import com.gaikwad.expensetracker.ui.theme.MyApplicationTheme
import com.gaikwad.expensetracker.util.ExpenseCalculations
import com.gaikwad.expensetracker.util.PinSecurity
import com.gaikwad.expensetracker.util.PinVerifyResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1SecurityAndPersistenceTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private val createdDbFiles = mutableListOf<File>()

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        createdDbFiles.forEach { file ->
            file.delete()
            File("${file.path}-wal").delete()
            File("${file.path}-shm").delete()
        }
        createdDbFiles.clear()
    }

    private fun openFileDb(name: String): AppDatabase {
        val dbFile = context.getDatabasePath(name)
        dbFile.parentFile?.mkdirs()
        createdDbFiles.add(dbFile)
        return Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
    }

    private fun resetSingletonDb() {
        val appDb = AppDatabase.getDatabase(context)
        runBlocking {
            appDb.transactionDao().deleteAll()
            appDb.savingsGoalDao().deleteAll()
            appDb.quickShortcutDao().deleteAll()
            appDb.categoryBudgetDao().deleteAll()
            appDb.appSettingsDao().insertOrUpdate(AppSettingsEntity())
        }
    }

    @Test
    fun roomPersistenceSurvivesCloseAndReopen() = runBlocking {
        val dbName = "persist_restart_${System.nanoTime()}.db"
        val db1 = openFileDb(dbName)
        val repo1 = ExpenseRepository(db1)

        repo1.setCurrency("USD")
        repo1.setMonthlyBudget(50000.0)
        assertTrue(repo1.setPin("4321"))
        repo1.insertTransaction(
            TransactionEntity(
                id = "tx_persist_1",
                title = "Persisted Flight",
                amountINR = 12500.0,
                type = "expense",
                category = Categories.TRANSPORT,
                paymentMethod = PaymentMethods.CARD,
                date = "2026-12-15",
                createdAt = 1_700_000_000_000L
            )
        )
        repo1.insertGoal(
            SavingsGoalEntity("goal_p1", "Reserve", 100000.0, 25000.0, null, "#10B981")
        )
        repo1.setCategoryBudget(Categories.SHOPPING, 8000.0)
        db1.close()

        val db2 = openFileDb(dbName)
        val repo2 = ExpenseRepository(db2)

        val settings = db2.appSettingsDao().getSettingsSnapshot()!!
        assertEquals("USD", settings.currency)
        assertEquals(50000.0, settings.monthlyBudgetINR, 0.01)
        assertNotNull(settings.pinHash)
        assertTrue(repo2.verifyPin("4321"))

        val tx = repo2.getTransactionById("tx_persist_1")
        assertNotNull(tx)
        assertEquals("Persisted Flight", tx?.title)
        assertEquals(1_700_000_000_000L, tx?.createdAt)

        val goals = repo2.allGoals.first()
        assertEquals(1, goals.size)
        assertEquals("Reserve", goals[0].name)

        val budgets = repo2.allCategoryBudgets.first()
        assertEquals(8000.0, budgets.first { it.category == Categories.SHOPPING }.budgetINR, 0.01)
        db2.close()
    }

    @Test
    fun roomMigration1To2AddsLockoutColumnsPreservingExistingSettings() {
        val dbName = "migration_1_2_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        createdDbFiles.add(dbFile)

        // Create version 1 schema manually
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS app_settings (
                            id INTEGER NOT NULL PRIMARY KEY,
                            trackerName TEXT NOT NULL,
                            currency TEXT NOT NULL,
                            monthlyBudgetINR REAL NOT NULL,
                            privacyMode INTEGER NOT NULL,
                            pinSalt TEXT,
                            pinHash TEXT,
                            isLocked INTEGER NOT NULL,
                            selectedTheme TEXT NOT NULL,
                            welcomeDismissed INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO app_settings (id, trackerName, currency, monthlyBudgetINR, privacyMode, pinSalt, pinHash, isLocked, selectedTheme, welcomeDismissed)
                        VALUES (1, 'Gaikwad Expense Tracker', 'EUR', 42000.0, 1, 'salt1', 'hash1', 1, 'emerald-finance', 0)
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = factory.create(config)
        val rawDb = helper.writableDatabase
        AppDatabase.MIGRATION_1_2.migrate(rawDb)

        rawDb.query("SELECT currency, monthlyBudgetINR, failedPinAttempts, pinLockoutUntilMillis FROM app_settings WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("EUR", cursor.getString(0))
            assertEquals(42000.0, cursor.getDouble(1), 0.01)
            assertEquals(0, cursor.getInt(2))
            assertEquals(0L, cursor.getLong(3))
        }
        helper.close()
    }

    @Test
    fun pinThrottlingLockoutAndLegacyHashUpgradeWork() = runBlocking {
        val db = openFileDb("pin_throttle_${System.nanoTime()}.db")
        val repo = ExpenseRepository(db)

        // Store legacy SHA-256 hash first
        val salt = "00112233445566778899aabbccddeeff"
        val legacyHash = MessageDigest.getInstance("SHA-256")
            .digest("gaikwad_pin_v1:$salt:2468".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        db.appSettingsDao().insertOrUpdate(
            AppSettingsEntity(id = 1, pinSalt = salt, pinHash = legacyHash, isLocked = true)
        )

        // 4 bad attempts
        val baseTime = 1_000_000L
        for (attempt in 1..4) {
            val res = repo.verifyPinDetailed("0000", nowMillis = baseTime + attempt * 100L)
            assertTrue(res is PinVerifyResult.InvalidPin)
            assertEquals(5 - attempt, (res as PinVerifyResult.InvalidPin).attemptsRemainingBeforeLockout)
        }

        // 5th bad attempt triggers 30s lockout
        val lockoutRes = repo.verifyPinDetailed("0000", nowMillis = baseTime + 500L)
        assertTrue(lockoutRes is PinVerifyResult.LockedOut)
        assertEquals(30_000L, (lockoutRes as PinVerifyResult.LockedOut).remainingMillis)

        // Correct PIN rejected during active lockout
        val blockedCorrect = repo.verifyPinDetailed("2468", nowMillis = baseTime + 5_000L)
        assertTrue(blockedCorrect is PinVerifyResult.LockedOut)

        // Correct PIN succeeds after lockout expires & upgrades legacy hash to PBKDF2
        val successRes = repo.verifyPinDetailed("2468", nowMillis = baseTime + 31_000L)
        assertEquals(PinVerifyResult.Success, successRes)

        val updatedSettings = db.appSettingsDao().getSettingsSnapshot()!!
        assertFalse(updatedSettings.isLocked)
        assertEquals(0, updatedSettings.failedPinAttempts)
        assertEquals(0L, updatedSettings.pinLockoutUntilMillis)
        assertFalse(PinSecurity.needsRehash(updatedSettings.pinHash!!))
        assertNotEquals(legacyHash, updatedSettings.pinHash)
        db.close()
    }

    @Test
    fun demoResetPreservesPinCurrencyPrivacyAndMonthlyBudget() = runBlocking {
        val db = openFileDb("demo_reset_${System.nanoTime()}.db")
        val repo = ExpenseRepository(db)

        assertTrue(repo.setPin("9876"))
        repo.setCurrency("GBP")
        repo.setPrivacyMode(true)
        repo.setMonthlyBudget(77777.0)

        repo.insertTransaction(
            TransactionEntity("custom_1", "Custom User Item", 999.0, "expense", Categories.SHOPPING, PaymentMethods.CARD, "2026-12-10")
        )

        repo.resetDemoData()

        val settings = db.appSettingsDao().getSettingsSnapshot()!!
        assertEquals("GBP", settings.currency)
        assertTrue(settings.privacyMode)
        assertEquals(77777.0, settings.monthlyBudgetINR, 0.01)
        assertNotNull(settings.pinHash)
        assertTrue(repo.verifyPin("9876"))

        val txs = repo.allTransactions.first()
        assertFalse(txs.any { it.id == "custom_1" })
        assertTrue(txs.any { it.id == "demo_income" })
        db.close()
    }

    @Test
    fun viewModelEnforcesStartupLockBackgroundRelockAndPreservesTimestamps() {
        resetSingletonDb()
        val app = context.applicationContext as Application
        val seedRepo = ExpenseRepository(AppDatabase.getDatabase(context))

        runBlocking {
            seedRepo.setPin("1357")
            seedRepo.setAppLocked(false) // simulate stale unlocked DB flag prior to cold start
        }

        // Cold start ViewModel + MainApp must lock when PIN exists
        val vm = ExpenseViewModel(app)
        composeTestRule.setContent {
            MyApplicationTheme {
                MainApp(viewModel = vm)
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("pin_keypad_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("pin_keypad_1").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("nav_item_home").fetchSemanticsNodes().isEmpty())

        // Enter correct PIN 1-3-5-7 via keypad
        composeTestRule.onNodeWithTag("pin_keypad_1").performClick()
        composeTestRule.onNodeWithTag("pin_keypad_3").performClick()
        composeTestRule.onNodeWithTag("pin_keypad_5").performClick()
        composeTestRule.onNodeWithTag("pin_keypad_7").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_home").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("net_balance_text").assertIsDisplayed()

        // Backgrounding re-locks immediately
        vm.onAppBackgrounded()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("pin_keypad_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("pin_keypad_1").assertIsDisplayed()

        // Forgot PIN recovery wipes and unlocks
        composeTestRule.onNodeWithTag("forgot_pin_btn").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("confirm_forgot_pin_reset_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("confirm_forgot_pin_reset_btn").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_home").fetchSemanticsNodes().isNotEmpty()
        }

        // Transaction createdAt preservation & updatedAt update
        vm.saveTransaction(
            id = null,
            title = "Initial Title",
            amountINR = 500.0,
            type = "expense",
            category = Categories.FOOD_DINING,
            paymentMethod = PaymentMethods.UPI,
            date = "2026-12-17",
            recurringMonthly = false,
            notes = null,
            taxDeductible = false,
            reimbursable = false
        )
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking { seedRepo.allTransactions.first().any { it.title == "Initial Title" } }
        }
        val created = runBlocking { seedRepo.allTransactions.first().first { it.title == "Initial Title" } }
        assertNull(created.updatedAt)

        Thread.sleep(20)
        vm.saveTransaction(
            id = created.id,
            title = "Edited Title",
            amountINR = 750.0,
            type = "expense",
            category = Categories.FOOD_DINING,
            paymentMethod = PaymentMethods.CARD,
            date = "2026-12-17",
            recurringMonthly = false,
            notes = "Updated note",
            taxDeductible = true,
            reimbursable = false
        )
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking { seedRepo.getTransactionById(created.id)?.title == "Edited Title" }
        }
        val edited = runBlocking { seedRepo.getTransactionById(created.id)!! }
        assertEquals(created.createdAt, edited.createdAt)
        assertNotNull(edited.updatedAt)
        assertTrue(edited.updatedAt!! >= created.createdAt)

        // Category budget deletion
        vm.setCategoryBudget(Categories.EDUCATION, 4500.0)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking { seedRepo.allCategoryBudgets.first().any { it.category == Categories.EDUCATION } }
        }
        vm.deleteCategoryBudget(Categories.EDUCATION)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking { seedRepo.allCategoryBudgets.first().none { it.category == Categories.EDUCATION } }
        }
    }

    @Test
    fun goalDialogConvertsUsdToInrAndValidatesInputs() {
        var savedTargetINR = 0.0
        var savedInitialINR = 0.0
        val usdGoal = SavingsGoalEntity("g1", "Trip", 10000.0, 2000.0, null, "#10B981")

        composeTestRule.setContent {
            MyApplicationTheme {
                AddEditGoalDialog(
                    goal = usdGoal,
                    currencyCode = "USD",
                    onDismiss = {},
                    onSave = { _, _, target, saved, _ ->
                        savedTargetINR = target
                        savedInitialINR = saved
                    }
                )
            }
        }
        composeTestRule.waitForIdle()
        // Validate invalid target shows error message
        composeTestRule.onNodeWithTag("goal_target_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("goal_target_input").performTextInput("0")
        composeTestRule.onNodeWithTag("save_goal_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("goal_validation_error").performScrollTo().assertIsDisplayed()
        assertEquals(0.0, savedTargetINR, 0.01)

        // Enter valid USD target ($240 -> 20,000 INR) and saved ($36 -> 3,000 INR)
        composeTestRule.onNodeWithTag("goal_target_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("goal_target_input").performTextInput("240")
        composeTestRule.onNodeWithTag("goal_saved_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("goal_saved_input").performTextInput("36")
        composeTestRule.onNodeWithTag("save_goal_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(20000.0, savedTargetINR, 1.0)
        assertEquals(3000.0, savedInitialINR, 1.0)
    }

    @Test
    fun depositDialogConvertsUsdToInrAndValidatesInputs() {
        var depositedINR = 0.0
        val usdGoal = SavingsGoalEntity("g1", "Trip", 10000.0, 2000.0, null, "#10B981")

        composeTestRule.setContent {
            MyApplicationTheme {
                DepositGoalDialog(
                    goal = usdGoal,
                    currencyCode = "USD",
                    onDismiss = {},
                    onDeposit = { depositedINR = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("deposit_amount_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("deposit_amount_input").performTextInput("-5")
        composeTestRule.onNodeWithTag("confirm_deposit_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("deposit_validation_error").performScrollTo().assertIsDisplayed()
        assertEquals(0.0, depositedINR, 0.01)

        composeTestRule.onNodeWithTag("deposit_amount_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("deposit_amount_input").performTextInput("12")
        composeTestRule.onNodeWithTag("confirm_deposit_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1000.0, depositedINR, 1.0)
    }

    @Test
    fun transactionDialogValidatesInputs() {
        var txSaved = false
        composeTestRule.setContent {
            MyApplicationTheme {
                AddEditTransactionDialog(
                    transaction = null,
                    currencyCode = "USD",
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _ -> txSaved = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_transaction_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tx_validation_error").performScrollTo().assertIsDisplayed()
        assertFalse(txSaved)

        composeTestRule.onNodeWithTag("tx_title_input").performScrollTo().performTextInput("Lunch")
        composeTestRule.onNodeWithTag("tx_amount_input").performScrollTo().performTextInput("12")
        composeTestRule.onNodeWithTag("tx_date_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("tx_date_input").performTextInput("2026-02-30")
        composeTestRule.onNodeWithTag("save_transaction_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tx_validation_error").performScrollTo().assertIsDisplayed()
        assertFalse(txSaved)
    }

    @Test
    fun pinSettingsModalValidatesInputs() {
        var pinSaved = false
        composeTestRule.setContent {
            MyApplicationTheme {
                PinSettingsModal(
                    hasPin = false,
                    onDismiss = {},
                    onSetPin = { pinSaved = true },
                    onRemovePin = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pin_setup_input").performTextInput("12")
        composeTestRule.onNodeWithTag("save_pin_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pin_setup_error_text").assertIsDisplayed()
        assertFalse(pinSaved)
    }

    @Test
    fun budgetScreenConvertsCurrencyAndSupportsCategoryDeletion() {
        var deletedCategory: String? = null
        var updatedMonthlyINR = 0.0
        val settings = AppSettingsEntity(currency = "USD", monthlyBudgetINR = 35000.0)

        composeTestRule.setContent {
            MyApplicationTheme {
                BudgetScreen(
                    categoryBudgets = listOf(CategoryBudgetEntity(Categories.FOOD_DINING, 6000.0)),
                    savingsGoals = emptyList(),
                    transactions = emptyList(),
                    settings = settings,
                    selectedMonthKey = ExpenseCalculations.getCurrentMonthKey(),
                    onSetMonthlyBudget = { updatedMonthlyINR = it },
                    onSetCategoryBudget = { _, _ -> },
                    onDeleteCategoryBudget = { deletedCategory = it },
                    onOpenAddGoal = {},
                    onEditGoal = {},
                    onDeleteGoal = {},
                    onAddDepositToGoal = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_monthly_budget_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("monthly_budget_input").performTextClearance()
        composeTestRule.onNodeWithTag("monthly_budget_input").performTextInput("120")
        composeTestRule.onNodeWithTag("save_monthly_budget_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(10000.0, updatedMonthlyINR, 1.0)

        composeTestRule.onNodeWithTag("edit_cat_budget_${Categories.FOOD_DINING}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("remove_cat_budget_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(Categories.FOOD_DINING, deletedCategory)
    }

    @Test
    fun analyticsScreenRespectsWeeklyFilterAndTimeframeKpi() {
        val todayISO = ExpenseCalculations.getTodayISO()
        val txs = listOf(
            TransactionEntity("in_week", "Today Snack", 200.0, "expense", Categories.FOOD_DINING, PaymentMethods.UPI, todayISO),
            TransactionEntity("out_week", "Old Flight", 25000.0, "expense", Categories.TRANSPORT, PaymentMethods.CARD, "2020-01-05")
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                AnalyticsScreen(
                    transactions = txs,
                    categoryBudgets = emptyList(),
                    settings = AppSettingsEntity(currency = "INR"),
                    selectedTimeframe = ChartTimeframe.WEEK,
                    selectedMonthKey = todayISO.take(7),
                    onSelectTimeframe = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Highest single expense in WEEK must be Today Snack (200), not Old Flight (25,000)
        composeTestRule.onNodeWithText("Today Snack").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("timeframe_WEEK").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Old Flight").fetchSemanticsNodes().isEmpty())
    }
}

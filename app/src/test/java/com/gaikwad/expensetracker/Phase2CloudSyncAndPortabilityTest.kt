package com.gaikwad.expensetracker

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.gaikwad.expensetracker.data.model.PaymentMethods
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.SyncOperation
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.sync.AuthActionResult
import com.gaikwad.expensetracker.data.sync.AuthProvider
import com.gaikwad.expensetracker.data.sync.AuthUser
import com.gaikwad.expensetracker.data.sync.CloudPullBundle
import com.gaikwad.expensetracker.data.sync.CloudPreferencesRecord
import com.gaikwad.expensetracker.data.sync.CloudSyncDataSource
import com.gaikwad.expensetracker.data.sync.CloudSyncEngine
import com.gaikwad.expensetracker.data.sync.CloudSyncValidator
import com.gaikwad.expensetracker.data.sync.SyncPhase
import com.gaikwad.expensetracker.ui.ExpenseViewModel
import com.gaikwad.expensetracker.ui.screens.SettingsScreen
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.gaikwad.expensetracker.ui.theme.MyApplicationTheme
import com.gaikwad.expensetracker.util.DataPortabilityManager
import com.gaikwad.expensetracker.util.StatementPdfAdapter
import com.gaikwad.expensetracker.util.StatementPdfPage
import java.io.OutputStream
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2CloudSyncAndPortabilityTest {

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

    private class FakeAuthProvider(
        initialUser: AuthUser? = null,
        private val nextInteractiveUser: AuthUser = AuthUser("uid_alice", "alice@example.com", "Alice")
    ) : AuthProvider {
        private val state = MutableStateFlow(initialUser)

        override fun currentUser(): AuthUser? = state.value

        override fun authStateFlow(): Flow<AuthUser?> = state

        override suspend fun attemptAutoSignIn(context: Context): AuthActionResult =
            state.value?.let { AuthActionResult.Success(it) } ?: AuthActionResult.Cancelled

        override suspend fun signInWithGoogle(context: Context): AuthActionResult {
            state.value = nextInteractiveUser
            return AuthActionResult.Success(nextInteractiveUser)
        }

        override suspend fun signOut(context: Context) {
            state.value = null
        }

        fun setSignedInUser(user: AuthUser?) {
            state.value = user
        }
    }

    private class FakeCloudSyncDataSource : CloudSyncDataSource {
        val transactionsByUser = ConcurrentHashMap<String, ConcurrentHashMap<String, TransactionEntity>>()
        val goalsByUser = ConcurrentHashMap<String, ConcurrentHashMap<String, SavingsGoalEntity>>()
        val shortcutsByUser = ConcurrentHashMap<String, ConcurrentHashMap<String, QuickShortcutEntity>>()
        val budgetsByUser = ConcurrentHashMap<String, ConcurrentHashMap<String, CategoryBudgetEntity>>()
        val prefsByUser = ConcurrentHashMap<String, CloudPreferencesRecord>()
        val changeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 16)

        var failNextOperation: Throwable? = null
        var overridePullResult: CloudPullBundle? = null
        var pushCallCount = 0

        private fun checkFailure(): Throwable? {
            val err = failNextOperation
            failNextOperation = null
            return err
        }

        override suspend fun pushTransaction(uid: String, tx: TransactionEntity): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            pushCallCount++
            transactionsByUser.getOrPut(uid) { ConcurrentHashMap() }[tx.id] = tx
            return Result.success(Unit)
        }

        override suspend fun deleteTransaction(uid: String, id: String): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            transactionsByUser[uid]?.remove(id)
            return Result.success(Unit)
        }

        override suspend fun pushGoal(uid: String, goal: SavingsGoalEntity): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            goalsByUser.getOrPut(uid) { ConcurrentHashMap() }[goal.id] = goal
            return Result.success(Unit)
        }

        override suspend fun deleteGoal(uid: String, id: String): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            goalsByUser[uid]?.remove(id)
            return Result.success(Unit)
        }

        override suspend fun pushShortcut(uid: String, shortcut: QuickShortcutEntity): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            shortcutsByUser.getOrPut(uid) { ConcurrentHashMap() }[shortcut.id] = shortcut
            return Result.success(Unit)
        }

        override suspend fun deleteShortcut(uid: String, id: String): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            shortcutsByUser[uid]?.remove(id)
            return Result.success(Unit)
        }

        override suspend fun pushCategoryBudget(uid: String, budget: CategoryBudgetEntity): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            budgetsByUser.getOrPut(uid) { ConcurrentHashMap() }[budget.category] = budget
            return Result.success(Unit)
        }

        override suspend fun deleteCategoryBudget(uid: String, category: String): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            budgetsByUser[uid]?.remove(category)
            return Result.success(Unit)
        }

        override suspend fun pushPreferences(uid: String, settings: AppSettingsEntity): Result<Unit> {
            checkFailure()?.let { return Result.failure(it) }
            prefsByUser[uid] = CloudPreferencesRecord(
                trackerName = settings.trackerName,
                currency = settings.currency,
                monthlyBudgetINR = settings.monthlyBudgetINR,
                privacyMode = settings.privacyMode,
                selectedTheme = settings.selectedTheme,
                clientUpdatedAt = settings.updatedAt
            )
            return Result.success(Unit)
        }

        override suspend fun pullAll(uid: String): Result<CloudPullBundle> {
            checkFailure()?.let { return Result.failure(it) }
            overridePullResult?.let { return Result.success(it) }
            return Result.success(
                CloudPullBundle(
                    transactions = transactionsByUser[uid]?.values?.toList() ?: emptyList(),
                    goals = goalsByUser[uid]?.values?.toList() ?: emptyList(),
                    shortcuts = shortcutsByUser[uid]?.values?.toList() ?: emptyList(),
                    categoryBudgets = budgetsByUser[uid]?.values?.toList() ?: emptyList(),
                    preferences = prefsByUser[uid],
                    rejectedCount = 0,
                    isComplete = true
                )
            )
        }

        override fun observeRemoteChanges(uid: String): Flow<Unit> = changeEvents
    }

    @Test
    fun roomMigration2To3PreservesFinancialDataAndPinWhileAddingSyncTables() {
        val dbName = "migration_2_3_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        createdDbFiles.add(dbFile)

        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS transactions (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, amountINR REAL NOT NULL, type TEXT NOT NULL, category TEXT NOT NULL, paymentMethod TEXT NOT NULL, date TEXT NOT NULL, recurringMonthly INTEGER NOT NULL, notes TEXT, receiptImage TEXT, taxDeductible INTEGER NOT NULL, reimbursable INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS savings_goals (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, targetINR REAL NOT NULL, savedINR REAL NOT NULL, deadline TEXT, color TEXT NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS quick_shortcuts (id TEXT NOT NULL PRIMARY KEY, label TEXT NOT NULL, amountINR REAL NOT NULL, category TEXT NOT NULL, paymentMethod TEXT NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS category_budgets (category TEXT NOT NULL PRIMARY KEY, budgetINR REAL NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS app_settings (id INTEGER NOT NULL PRIMARY KEY, trackerName TEXT NOT NULL, currency TEXT NOT NULL, monthlyBudgetINR REAL NOT NULL, privacyMode INTEGER NOT NULL, pinSalt TEXT, pinHash TEXT, isLocked INTEGER NOT NULL, failedPinAttempts INTEGER NOT NULL, pinLockoutUntilMillis INTEGER NOT NULL, selectedTheme TEXT NOT NULL, welcomeDismissed INTEGER NOT NULL)")

                    db.execSQL("INSERT INTO transactions VALUES ('tx_v2', 'Lunch', 250.0, 'expense', 'Food & Dining', 'Cash', '2026-12-10', 0, NULL, NULL, 0, 0, 1700000000000, NULL)")
                    db.execSQL("INSERT INTO savings_goals VALUES ('g_v2', 'Car', 500000.0, 50000.0, NULL, '#10B981')")
                    db.execSQL("INSERT INTO app_settings VALUES (1, 'Gaikwad Expense Tracker', 'USD', 40000.0, 0, 'salt_x', 'hash_x', 1, 0, 0, 'emerald-finance', 1)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = factory.create(config)
        val rawDb = helper.writableDatabase
        AppDatabase.MIGRATION_2_3.migrate(rawDb)

        rawDb.query("SELECT id, title FROM transactions WHERE id = 'tx_v2'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Lunch", c.getString(1))
        }
        rawDb.query("SELECT pinHash, updatedAt FROM app_settings WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("hash_x", c.getString(0))
            assertEquals(0L, c.getLong(1))
        }
        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('sync_queue', 'sync_tombstones', 'synced_keys', 'sync_metadata')").use { c ->
            assertEquals(4, c.count)
        }
        helper.close()
    }

    @Test
    fun offlineCreationQueuesAndSyncsWhenBackOnline() = runBlocking {
        val db = openFileDb("offline_queue_${System.nanoTime()}.db")
        val repo = ExpenseRepository(db)
        val cloud = FakeCloudSyncDataSource()
        val engine = CloudSyncEngine(db, cloud)
        val alice = AuthUser("uid_alice", "alice@example.com", "Alice")

        // Create records while offline
        val tx = TransactionEntity(
            id = "tx_offline_1",
            title = "Offline Coffee",
            amountINR = 180.0,
            type = "expense",
            category = Categories.FOOD_DINING,
            paymentMethod = PaymentMethods.UPI,
            date = "2026-12-17",
            createdAt = 1_700_000_001_000L
        )
        repo.upsertTransaction(tx, isEdit = false)
        repo.insertGoal(SavingsGoalEntity("goal_offline_1", "Bike", 60000.0, 5000.0))
        repo.setCategoryBudget(Categories.FOOD_DINING, 5000.0)

        // Attempt sync while offline -> stays queued
        val offlineRes = engine.syncNow(alice, isOnline = false)
        assertTrue(offlineRes.isFailure)
        assertEquals(SyncPhase.OFFLINE, engine.syncState.value.phase)
        assertEquals(3, db.syncDao().getQueueCount())
        assertTrue(cloud.transactionsByUser[alice.uid].isNullOrEmpty())

        // Reconnect and sync -> queue drains to cloud
        val onlineRes = engine.syncNow(alice, isOnline = true)
        assertTrue(onlineRes.isSuccess)
        assertEquals(SyncPhase.SYNCED, engine.syncState.value.phase)
        assertEquals(0, db.syncDao().getQueueCount())
        assertEquals("Offline Coffee", cloud.transactionsByUser[alice.uid]?.get("tx_offline_1")?.title)
        assertEquals("Bike", cloud.goalsByUser[alice.uid]?.get("goal_offline_1")?.name)
        assertEquals(5000.0, cloud.budgetsByUser[alice.uid]?.get(Categories.FOOD_DINING)?.budgetINR ?: 0.0, 0.01)
        db.close()
    }

    @Test
    fun duplicatePreventionCoalescesMultipleEditsAndSerializesConcurrentSyncs() = runBlocking {
        val db = openFileDb("dedupe_${System.nanoTime()}.db")
        val repo = ExpenseRepository(db)
        val cloud = FakeCloudSyncDataSource()
        val engine = CloudSyncEngine(db, cloud)
        val alice = AuthUser("uid_alice", "alice@example.com", "Alice")

        // Create and edit the same transaction 3 times while offline
        val base = TransactionEntity(
            id = "tx_coalesce",
            title = "Draft 1",
            amountINR = 100.0,
            type = "expense",
            category = Categories.SHOPPING,
            paymentMethod = PaymentMethods.CARD,
            date = "2026-12-17",
            createdAt = 1_700_000_000_000L
        )
        repo.upsertTransaction(base, isEdit = false)
        repo.upsertTransaction(base.copy(title = "Draft 2", amountINR = 150.0), isEdit = true)
        repo.upsertTransaction(base.copy(title = "Final Title", amountINR = 200.0), isEdit = true)

        // Queue must contain exactly ONE coalesced item for tx_coalesce
        val queue = db.syncDao().getAllQueueItems()
        assertEquals(1, queue.size)
        assertEquals(SyncOperation.UPSERT, queue[0].operation)

        // Run concurrent sync calls -> Mutex prevents double-pushing
        listOf(
            async { engine.syncNow(alice, true) },
            async { engine.syncNow(alice, true) }
        ).awaitAll()

        assertEquals(1, cloud.pushCallCount)
        assertEquals("Final Title", cloud.transactionsByUser[alice.uid]?.get("tx_coalesce")?.title)
        assertEquals(200.0, cloud.transactionsByUser[alice.uid]?.get("tx_coalesce")?.amountINR ?: 0.0, 0.01)
        db.close()
    }

    @Test
    fun conflictResolutionAndIncompleteCloudProtectionWorkCorrectly() = runBlocking {
        val db = openFileDb("conflicts_${System.nanoTime()}.db")
        val repo = ExpenseRepository(db)
        val cloud = FakeCloudSyncDataSource()
        val engine = CloudSyncEngine(db, cloud)
        val alice = AuthUser("uid_alice", "alice@example.com", "Alice")

        // 1. Local newer than cloud -> local wins and updates cloud
        repo.insertTransaction(
            TransactionEntity(
                id = "tx_local_wins",
                title = "Local Newer",
                amountINR = 900.0,
                type = "expense",
                category = Categories.SHOPPING,
                paymentMethod = PaymentMethods.CARD,
                date = "2026-12-17",
                createdAt = 1000L,
                updatedAt = 5000L
            )
        )
        cloud.transactionsByUser.getOrPut(alice.uid) { ConcurrentHashMap() }["tx_local_wins"] = TransactionEntity(
            id = "tx_local_wins",
            title = "Stale Cloud",
            amountINR = 500.0,
            type = "expense",
            category = Categories.SHOPPING,
            paymentMethod = PaymentMethods.CARD,
            date = "2026-12-17",
            createdAt = 1000L,
            updatedAt = 2000L
        )

        // 2. Cloud newer than local -> cloud wins
        repo.insertTransaction(
            TransactionEntity(
                id = "tx_cloud_wins",
                title = "Local Older",
                amountINR = 300.0,
                type = "expense",
                category = Categories.FOOD_DINING,
                paymentMethod = PaymentMethods.CASH,
                date = "2026-12-17",
                createdAt = 1000L,
                updatedAt = 2000L
            )
        )
        cloud.transactionsByUser[alice.uid]!!["tx_cloud_wins"] = TransactionEntity(
            id = "tx_cloud_wins",
            title = "Cloud Newer",
            amountINR = 450.0,
            type = "expense",
            category = Categories.FOOD_DINING,
            paymentMethod = PaymentMethods.UPI,
            date = "2026-12-17",
            createdAt = 1000L,
            updatedAt = 9000L
        )

        // 3. Local delete tombstone newer than stale cloud -> stays deleted locally and removed from cloud
        repo.insertTransaction(
            TransactionEntity(
                id = "tx_deleted_locally",
                title = "Should Stay Deleted",
                amountINR = 120.0,
                type = "expense",
                category = Categories.TRANSPORT,
                paymentMethod = PaymentMethods.CASH,
                date = "2026-12-17",
                createdAt = 1000L
            )
        )
        repo.deleteTransaction("tx_deleted_locally")
        cloud.transactionsByUser[alice.uid]!!["tx_deleted_locally"] = TransactionEntity(
            id = "tx_deleted_locally",
            title = "Stale Cloud Copy",
            amountINR = 120.0,
            type = "expense",
            category = Categories.TRANSPORT,
            paymentMethod = PaymentMethods.CASH,
            date = "2026-12-17",
            createdAt = 1000L,
            updatedAt = 1500L
        )

        assertTrue(engine.syncNow(alice, isOnline = true).isSuccess)

        assertEquals("Local Newer", repo.getTransactionById("tx_local_wins")?.title)
        assertEquals("Local Newer", cloud.transactionsByUser[alice.uid]?.get("tx_local_wins")?.title)

        assertEquals("Cloud Newer", repo.getTransactionById("tx_cloud_wins")?.title)
        assertEquals("Cloud Newer", cloud.transactionsByUser[alice.uid]?.get("tx_cloud_wins")?.title)
        assertEquals(450.0, repo.getTransactionById("tx_cloud_wins")?.amountINR ?: 0.0, 0.01)

        assertNull(repo.getTransactionById("tx_deleted_locally"))
        assertNull(cloud.transactionsByUser[alice.uid]?.get("tx_deleted_locally"))

        // 4. Incomplete cloud pull / corrupt cloud payload must NEVER wipe or overwrite local records
        assertNull(CloudSyncValidator.validateAndMapTransaction("bad_1", mapOf("title" to "", "amountINR" to -10.0)))
        assertNull(CloudSyncValidator.validateAndMapPreferences(mapOf("currency" to "ZZZ", "monthlyBudgetINR" to -5.0)))

        cloud.overridePullResult = CloudPullBundle(
            transactions = emptyList(),
            rejectedCount = 1,
            isComplete = false
        )
        assertTrue(engine.syncNow(alice, isOnline = true).isSuccess)
        assertEquals(1, engine.syncState.value.skippedCorruptCloudCount)
        assertNotNull(repo.getTransactionById("tx_local_wins"))
        assertNotNull(repo.getTransactionById("tx_cloud_wins"))
        db.close()
    }

    @Test
    fun signInAndSafeSignOutViaUiPreservesLocalRecordsAndPin() {
        val db = openFileDb("auth_signout_${System.nanoTime()}.db")
        val repo = ExpenseRepository(db)
        val auth = FakeAuthProvider(
            initialUser = null,
            nextInteractiveUser = AuthUser("uid_alice", "alice@example.com", "Alice")
        )
        val cloud = FakeCloudSyncDataSource()

        runBlocking {
            assertTrue(repo.setPin("2580"))
            repo.setAppLocked(false)
            repo.insertTransaction(
                TransactionEntity("local_keep_1", "Saved Before SignIn", 500.0, "expense", Categories.FOOD_DINING, PaymentMethods.UPI, "2026-12-17")
            )
        }

        val app = context.applicationContext as Application
        val vm = ExpenseViewModel(
            application = app,
            database = db,
            authProvider = auth,
            injectedCloudDataSource = cloud,
            observeNetworkChanges = false
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                val settings = vm.appSettings.collectAsStateWithLifecycleShim()
                val syncState = vm.syncState.collectAsStateWithLifecycleShim()
                SettingsScreen(
                    settings = settings,
                    syncState = syncState,
                    selectedMonthKey = "2026-12",
                    pendingBackupPreview = null,
                    isPortabilityBusy = false,
                    onSignInWithGoogle = { vm.signInWithGoogle(context) },
                    onSignOut = { vm.signOut(context) },
                    onSyncNow = { vm.syncNow() },
                    onDismissSyncError = { vm.dismissSyncError() },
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
                    onClearAllData = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("google_sign_in_btn").assertIsDisplayed().performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.syncState.value.phase == SyncPhase.SYNCED &&
                cloud.transactionsByUser["uid_alice"]?.containsKey("local_keep_1") == true
        }
        composeTestRule.onNodeWithText("alice@example.com").assertIsDisplayed()

        // Sign out via confirmation dialog
        composeTestRule.onNodeWithTag("google_sign_out_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_sign_out_btn").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            vm.syncState.value.phase == SyncPhase.SIGNED_OUT
        }

        // Local records AND PIN must remain 100% preserved after sign-out!
        runBlocking {
            val localTx = repo.getTransactionById("local_keep_1")
            assertNotNull(localTx)
            assertEquals("Saved Before SignIn", localTx?.title)
            assertTrue(repo.verifyPin("2580"))
        }
        db.close()
    }

    @Test
    fun jsonBackupExportAndRestorePreservesPinAndRejectsMalformedJson() = runBlocking {
        val db = openFileDb("backup_restore_${System.nanoTime()}.db")
        val repo = ExpenseRepository(db)

        assertTrue(repo.setPin("7788"))
        repo.setCurrency("USD")
        repo.setMonthlyBudget(48000.0)
        repo.insertTransaction(
            TransactionEntity("bk_1", "Backup Rent", 18000.0, "expense", Categories.BILLS_UTILITIES, PaymentMethods.BANK_TRANSFER, "2026-12-01")
        )
        repo.insertGoal(SavingsGoalEntity("bk_g1", "House", 1000000.0, 200000.0))
        repo.insertShortcut(QuickShortcutEntity("bk_s1", "Espresso", 150.0, Categories.FOOD_DINING, PaymentMethods.CARD))
        repo.setCategoryBudget(Categories.BILLS_UTILITIES, 20000.0)

        val snapshot = repo.getSnapshotForExport()
        val exportedJson = DataPortabilityManager.exportBackupJson(
            settings = snapshot.settings,
            transactions = snapshot.transactions,
            goals = snapshot.goals,
            shortcuts = snapshot.shortcuts,
            categoryBudgets = snapshot.categoryBudgets
        )

        // Ensure PIN secrets are never leaked into exported JSON
        assertFalse(exportedJson.contains("pinHash"))
        assertFalse(exportedJson.contains("pinSalt"))
        assertFalse(exportedJson.contains("7788"))

        // Reject invalid / corrupt JSON backups
        assertTrue(DataPortabilityManager.parseAndValidateBackupJson("").isFailure)
        assertTrue(DataPortabilityManager.parseAndValidateBackupJson("""{"schemaVersion": 99}""").isFailure)

        // Clear financial records & inject malicious pinHash in JSON to verify restore ignores it and keeps 7788 PIN
        val tamperedRoot = JSONObject(exportedJson)
        tamperedRoot.getJSONObject("settings").put("pinHash", "attacker_override")
        val parsed = DataPortabilityManager.parseAndValidateBackupJson(tamperedRoot.toString()).getOrThrow()

        repo.clearAllData()
        assertTrue(repo.allTransactions.first().isEmpty())

        repo.restoreBackup(parsed, replaceExisting = true)

        assertEquals(1, repo.allTransactions.first().size)
        assertEquals("Backup Rent", repo.getTransactionById("bk_1")?.title)
        assertEquals(1, repo.allGoals.first().size)
        assertEquals(1, repo.allShortcuts.first().size)
        assertEquals(1, repo.allCategoryBudgets.first().size)
        assertTrue(repo.verifyPin("7788"))
        db.close()
    }

    @Test
    fun csvExportAndPdfMonthlyStatementGenerateValidOutputs() {
        val txs = (1..38).map { i ->
            TransactionEntity(
                id = "tx_pdf_$i",
                title = if (i == 1) "=SUM(A1), \"Quote\" Coffee" else "Item $i",
                amountINR = 250.0 * i,
                type = if (i == 2) "income" else "expense",
                category = if (i == 2) Categories.INCOME_SALARY else Categories.FOOD_DINING,
                paymentMethod = PaymentMethods.UPI,
                date = "2026-12-${"%02d".format(((i - 1) % 28) + 1)}",
                notes = if (i == 1) "+formula, note" else null
            )
        }

        val csv = DataPortabilityManager.exportTransactionsCsv(txs, "USD")
        assertTrue(csv.startsWith("ID,Date,Title,Type,Category"))
        // Neutralizes leading '=' and '+' formula characters while escaping quotes
        assertTrue(csv.contains("\"'=SUM(A1), \"\"Quote\"\" Coffee\""))
        assertTrue(csv.contains("\"'"+ "+formula, note\""))

        val pagesStarted = mutableListOf<Int>()
        val pagesFinished = mutableListOf<Int>()
        val drawnTexts = mutableListOf<String>()
        var wroteToStream = false
        var closedDocument = false

        val recordingAdapter = object : StatementPdfAdapter {
            private inner class CanvasPage(val pageNumber: Int, val bitmap: Bitmap) : StatementPdfPage {
                override val canvas: Canvas = object : Canvas(bitmap) {
                    override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                        drawnTexts.add(text)
                        super.drawText(text, x, y, paint)
                    }
                }
            }

            override fun startPage(width: Int, height: Int, pageNumber: Int): StatementPdfPage {
                assertEquals(595, width)
                assertEquals(842, height)
                pagesStarted.add(pageNumber)
                return CanvasPage(pageNumber, Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888))
            }

            override fun finishPage(page: StatementPdfPage) {
                val p = page as CanvasPage
                pagesFinished.add(p.pageNumber)
                p.bitmap.recycle()
            }

            override fun writeTo(outputStream: OutputStream) {
                wroteToStream = true
                outputStream.write("%PDF-1.4\n".toByteArray(Charsets.US_ASCII))
            }

            override fun close() {
                closedDocument = true
            }
        }

        val pdfBytesOut = ByteArrayOutputStream()
        val pdfRes = DataPortabilityManager.generateMonthlyPdfStatement(
            outputStream = pdfBytesOut,
            monthKey = "2026-12",
            transactions = txs,
            categoryBudgets = listOf(CategoryBudgetEntity(Categories.FOOD_DINING, 10000.0)),
            savingsGoals = listOf(SavingsGoalEntity("g1", "Emergency", 50000.0, 25000.0)),
            settings = AppSettingsEntity(currency = "USD", monthlyBudgetINR = 35000.0),
            pdfAdapterFactory = { recordingAdapter }
        )
        assertNull(pdfRes.exceptionOrNull()?.stackTraceToString(), pdfRes.exceptionOrNull())
        val summary = pdfRes.getOrThrow()
        assertTrue(summary.pageCount >= 2)
        assertEquals(38, summary.transactionCount)
        assertEquals(pagesStarted, pagesFinished)
        assertEquals((1..summary.pageCount).toList(), pagesStarted)
        assertTrue(wroteToStream)
        assertTrue(closedDocument)
        assertTrue(drawnTexts.any { it.contains("Executive Summary") })
        assertTrue(drawnTexts.any { it.contains("Category Spending Breakdown") })
        assertTrue(drawnTexts.any { it.contains("Transactions (38)") })
        assertTrue(drawnTexts.any { it.contains("Page ${summary.pageCount}") })
    }

    @Composable
    private fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsStateWithLifecycleShim(): T {
        return collectAsState().value
    }
}

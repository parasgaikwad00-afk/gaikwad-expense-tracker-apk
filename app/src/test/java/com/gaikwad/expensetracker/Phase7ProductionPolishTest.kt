package com.gaikwad.expensetracker

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.gaikwad.expensetracker.data.AppDatabase
import com.gaikwad.expensetracker.data.ExpenseRepository
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.PaymentMethods
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionStatus
import com.gaikwad.expensetracker.data.sync.OperationType
import com.gaikwad.expensetracker.data.sync.handleFirestoreError
import com.gaikwad.expensetracker.upi.UpiNotificationParser
import com.gaikwad.expensetracker.upi.UpiParseResult
import com.gaikwad.expensetracker.util.DataPortabilityManager
import com.gaikwad.expensetracker.util.FinancialBackupPayload
import com.gaikwad.expensetracker.util.PinSecurity
import com.gaikwad.expensetracker.util.PinVerifyResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase7ProductionPolishTest {

    private lateinit var context: Context
    private val createdDbFiles = mutableListOf<File>()

    @Before
    fun setUp() {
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

    private fun openSupportDb(name: String, version: Int): SupportSQLiteOpenHelper {
        val dbFile = context.getDatabasePath(name)
        dbFile.parentFile?.mkdirs()
        createdDbFiles.add(dbFile)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        return FrameworkSQLiteOpenHelperFactory().create(config)
    }

    private fun createV1Schema(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS transactions (
                id TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                amountINR REAL NOT NULL,
                type TEXT NOT NULL,
                category TEXT NOT NULL,
                paymentMethod TEXT NOT NULL,
                date TEXT NOT NULL,
                recurringMonthly INTEGER NOT NULL,
                notes TEXT,
                receiptImage TEXT,
                taxDeductible INTEGER NOT NULL,
                reimbursable INTEGER NOT NULL,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS savings_goals (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                targetINR REAL NOT NULL,
                savedINR REAL NOT NULL,
                deadline TEXT,
                color TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS quick_shortcuts (
                id TEXT NOT NULL PRIMARY KEY,
                label TEXT NOT NULL,
                amountINR REAL NOT NULL,
                category TEXT NOT NULL,
                paymentMethod TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS category_budgets (
                category TEXT NOT NULL PRIMARY KEY,
                budgetINR REAL NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_settings (
                id INTEGER NOT NULL PRIMARY KEY,
                trackerName TEXT NOT NULL,
                currency TEXT NOT NULL,
                monthlyBudgetINR REAL NOT NULL,
                privacyMode INTEGER NOT NULL,
                selectedTheme TEXT NOT NULL,
                pinSalt TEXT,
                pinHash TEXT,
                isLocked INTEGER NOT NULL,
                welcomeDismissed INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    @Test
    fun migration1To6PreservesAllDataAndCreatesTransactionIndexes() = runBlocking {
        val dbName = "migrate_v1_to_v6_${System.nanoTime()}.db"
        val helper = openSupportDb(dbName, 1)
        val rawDb = helper.writableDatabase
        createV1Schema(rawDb)
        rawDb.execSQL(
            """
            INSERT INTO transactions (id, title, amountINR, type, category, paymentMethod, date, recurringMonthly, notes, receiptImage, taxDeductible, reimbursable, createdAt, updatedAt)
            VALUES ('tx_legacy_1', 'Legacy Rent', 12000.0, 'expense', 'Bills & Utilities', 'UPI', '2026-01-05', 1, 'Monthly', NULL, 0, 0, 1700000000000, NULL)
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO app_settings (id, trackerName, currency, monthlyBudgetINR, privacyMode, selectedTheme, pinSalt, pinHash, isLocked, welcomeDismissed)
            VALUES (1, 'Gaikwad Expense Tracker', 'INR', 40000.0, 0, 'emerald-finance', 'salt123', 'hash456', 1, 0)
            """.trimIndent()
        )
        helper.close()

        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()

        val txs = roomDb.transactionDao().getAllTransactionsSnapshot()
        assertEquals(1, txs.size)
        assertEquals("Legacy Rent", txs.first().title)
        assertEquals(12000.0, txs.first().amountINR, 0.001)

        val settings = roomDb.appSettingsDao().getSettingsSnapshot()
        assertNotNull(settings)
        assertEquals("salt123", settings!!.pinSalt)
        assertEquals("hash456", settings.pinHash)
        assertEquals(0, settings.failedPinAttempts)
        assertFalse(settings.biometricEnabled)
        assertFalse(settings.upiDetectionEnabled)

        val indexNames = mutableSetOf<String>()
        roomDb.openHelper.readableDatabase.query("PRAGMA index_list('transactions')").use { cursor ->
            val nameCol = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                indexNames.add(cursor.getString(nameCol))
            }
        }
        assertTrue(indexNames.contains("index_transactions_date_createdAt"))
        assertTrue(indexNames.contains("index_transactions_category"))
        assertTrue(indexNames.contains("index_transactions_type"))
        roomDb.close()
    }

    @Test
    fun atomicRestoreBackupPreservesPinAndHandlesReplaceAndMerge() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = ExpenseRepository(db)
        assertTrue(repo.setPin("2468"))
        val originalSettings = db.appSettingsDao().getSettingsSnapshot()!!
        val originalHash = originalSettings.pinHash
        val originalSalt = originalSettings.pinSalt

        repo.insertTransaction(
            TransactionEntity(
                id = "tx_old",
                title = "Old Coffee",
                amountINR = 120.0,
                type = "expense",
                category = Categories.FOOD_DINING,
                paymentMethod = PaymentMethods.UPI,
                date = "2026-02-01"
            )
        )

        val backupPayload = FinancialBackupPayload(
            exportedAt = 1700000000000L,
            trackerName = "Gaikwad Expense Tracker",
            currency = "USD",
            monthlyBudgetINR = 55000.0,
            privacyMode = true,
            selectedTheme = "midnight-pro",
            transactions = listOf(
                TransactionEntity(
                    id = "tx_new",
                    title = "Imported Salary",
                    amountINR = 80000.0,
                    type = "income",
                    category = Categories.INCOME_SALARY,
                    paymentMethod = PaymentMethods.BANK_TRANSFER,
                    date = "2026-02-02"
                )
            ),
            savingsGoals = listOf(SavingsGoalEntity("g1", "Reserve", 50000.0, 10000.0)),
            quickShortcuts = listOf(QuickShortcutEntity("s1", "Tea", 20.0, Categories.FOOD_DINING, PaymentMethods.UPI)),
            categoryBudgets = listOf(CategoryBudgetEntity(Categories.FOOD_DINING, 5000.0))
        )

        // Merge keeps existing transaction + adds backup transaction
        repo.restoreBackup(backupPayload, replaceExisting = false)
        assertEquals(2, db.transactionDao().getAllTransactionsSnapshot().size)

        // Replace swaps ledger atomically and preserves local PIN hash/salt
        repo.restoreBackup(backupPayload, replaceExisting = true)
        val afterReplace = db.transactionDao().getAllTransactionsSnapshot()
        assertEquals(1, afterReplace.size)
        assertEquals("tx_new", afterReplace.first().id)

        val afterSettings = db.appSettingsDao().getSettingsSnapshot()!!
        assertEquals(originalHash, afterSettings.pinHash)
        assertEquals(originalSalt, afterSettings.pinSalt)
        assertEquals("USD", afterSettings.currency)
        assertTrue(afterSettings.privacyMode)
        db.close()
    }

    @Test
    fun confirmUpiDetectionIsAtomicAndPreventsDoubleConfirm() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = ExpenseRepository(db)

        val detection = UpiDetectionEntity(
            id = "upi_tx_1",
            sourcePackage = "com.google.android.apps.nbu.paisa.user",
            appName = "Google Pay",
            amountINR = 450.0,
            type = "expense",
            counterparty = "Swiggy",
            suggestedTitle = "To Swiggy",
            suggestedCategory = Categories.FOOD_DINING,
            transactionDate = "2026-02-10",
            transactionTime = "13:15",
            detectedAt = 1700001000000L,
            upiRefId = "604123456789",
            dedupeFingerprint = "fp_test_001",
            status = UpiDetectionStatus.PENDING
        )
        db.upiDetectionDao().insert(detection)

        val savedFirst = repo.confirmUpiDetection(
            detectionId = detection.id,
            title = "Swiggy Lunch",
            amountINR = 450.0,
            type = "expense",
            category = Categories.FOOD_DINING,
            date = "2026-02-10",
            notes = "Team lunch"
        )
        assertNotNull(savedFirst)

        // Second confirmation attempt must be ignored
        val savedSecond = repo.confirmUpiDetection(
            detectionId = detection.id,
            title = "Swiggy Lunch",
            amountINR = 450.0,
            type = "expense",
            category = Categories.FOOD_DINING,
            date = "2026-02-10",
            notes = "Team lunch"
        )
        assertNull(savedSecond)
        assertEquals(1, db.transactionDao().getAllTransactionsSnapshot().size)
        assertEquals(UpiDetectionStatus.CONFIRMED, db.upiDetectionDao().getById(detection.id)?.status)
        assertEquals(1, db.syncDao().getQueueCount())
        db.close()
    }

    @Test
    fun backupValidationEnforcesSizeLimitsAndExcludesPin() {
        val settings = AppSettingsEntity(
            pinSalt = "super_secret_salt",
            pinHash = "super_secret_hash"
        )
        val json = DataPortabilityManager.exportBackupJson(
            settings = settings,
            transactions = listOf(
                TransactionEntity(
                    id = "tx_1",
                    title = "Lunch",
                    amountINR = 250.0,
                    type = "expense",
                    category = Categories.FOOD_DINING,
                    paymentMethod = PaymentMethods.UPI,
                    date = "2026-03-01"
                )
            ),
            goals = emptyList(),
            shortcuts = emptyList(),
            categoryBudgets = emptyList()
        )
        assertFalse(json.contains("pinSalt"))
        assertFalse(json.contains("pinHash"))
        assertFalse(json.contains("super_secret"))
        assertTrue(DataPortabilityManager.parseAndValidateBackupJson(json).isSuccess)

        // Reject oversized input
        val hugePayload = " ".repeat(DataPortabilityManager.MAX_BACKUP_BYTES + 16)
        assertTrue(DataPortabilityManager.parseAndValidateBackupJson(hugePayload).isFailure)

        // Reject malformed JSON
        assertTrue(DataPortabilityManager.parseAndValidateBackupJson("{broken").isFailure)

        // Neutralize CSV formula payloads
        val csv = DataPortabilityManager.exportTransactionsCsv(
            transactions = listOf(
                TransactionEntity(
                    id = "tx_csv",
                    title = "=CMD|' /C calc'!A0",
                    amountINR = 100.0,
                    type = "expense",
                    category = Categories.SHOPPING,
                    paymentMethod = PaymentMethods.UPI,
                    date = "2026-03-01",
                    notes = "@SUM(A1:A2)"
                )
            ),
            displayCurrency = "INR"
        )
        assertTrue(csv.contains("\"'=CMD"))
        assertTrue(csv.contains("\"'@SUM"))
    }

    @Test
    fun upiParserFiltersSensitiveMessagesAndNormalizesWhitespace() {
        val otp = UpiNotificationParser.parse(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Verification Code",
            body = "Your OTP for ₹500 payment is 123456. Do not share."
        )
        assertTrue(otp is UpiParseResult.Ignored)

        val valid = UpiNotificationParser.parse(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            body = "Paid ₹250.50 to   Chai   Corner  via UPI. Ref No 123456789012"
        )
        assertTrue(valid is UpiParseResult.Parsed)
        val parsed = (valid as UpiParseResult.Parsed).transaction
        assertEquals(250.50, parsed.amountINR, 0.001)
        assertEquals("expense", parsed.type)
        assertEquals("Chai Corner", parsed.counterparty)
        assertEquals("123456789012", parsed.upiRefId)

        // Ref fingerprint matches regardless of spacing or timestamp bucket
        val fpA = UpiNotificationParser.computeFingerprint("123456789012", "expense", 250.50, "Chai Corner", 1000L)
        val fpB = UpiNotificationParser.computeFingerprint(" 123456789012 ", "expense", 250.50, "Other", 9999999L)
        assertEquals(fpA, fpB)
    }

    @Test
    fun pinSecurityProgressiveLockoutAndFirestoreErrorHandler() {
        val salt = PinSecurity.generateSalt()
        val hash = PinSecurity.hashPin("4321", salt)
        assertTrue(PinSecurity.verifyHash("4321", salt, hash))
        assertFalse(PinSecurity.verifyHash("1234", salt, hash))
        assertEquals(0L, PinSecurity.computeLockoutDurationMillis(4))
        assertEquals(30_000L, PinSecurity.computeLockoutDurationMillis(5))
        assertTrue(PinSecurity.computeLockoutDurationMillis(6) >= 60_000L)

        // Ensure error handler never throws when called without Firebase init
        val errJson = handleFirestoreError(
            exception = IllegalStateException("offline"),
            operationType = OperationType.WRITE,
            path = "users/test/transactions/tx1"
        )
        assertTrue(errJson.contains("write"))
    }
}

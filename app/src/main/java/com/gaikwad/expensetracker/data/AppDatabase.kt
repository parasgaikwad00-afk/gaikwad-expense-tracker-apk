package com.gaikwad.expensetracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gaikwad.expensetracker.data.dao.AppSettingsDao
import com.gaikwad.expensetracker.data.dao.CategoryBudgetDao
import com.gaikwad.expensetracker.data.dao.QuickShortcutDao
import com.gaikwad.expensetracker.data.dao.SavingsGoalDao
import com.gaikwad.expensetracker.data.dao.SyncDao
import com.gaikwad.expensetracker.data.dao.TransactionDao
import com.gaikwad.expensetracker.data.dao.UpiDetectionDao
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.PaymentMethods
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.SyncMetadataEntity
import com.gaikwad.expensetracker.data.model.SyncQueueEntity
import com.gaikwad.expensetracker.data.model.SyncTombstoneEntity
import com.gaikwad.expensetracker.data.model.SyncedKeyEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Database(
    entities = [
        TransactionEntity::class,
        SavingsGoalEntity::class,
        QuickShortcutEntity::class,
        CategoryBudgetEntity::class,
        AppSettingsEntity::class,
        SyncQueueEntity::class,
        SyncTombstoneEntity::class,
        SyncedKeyEntity::class,
        SyncMetadataEntity::class,
        UpiDetectionEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun quickShortcutDao(): QuickShortcutDao
    abstract fun categoryBudgetDao(): CategoryBudgetDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun syncDao(): SyncDao
    abstract fun upiDetectionDao(): UpiDetectionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN failedPinAttempts INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN pinLockoutUntilMillis INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE savings_goals ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE quick_shortcuts ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE category_budgets ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_queue (
                        queueKey TEXT NOT NULL PRIMARY KEY,
                        entityType TEXT NOT NULL,
                        entityId TEXT NOT NULL,
                        operation TEXT NOT NULL,
                        localUpdatedAt INTEGER NOT NULL,
                        queuedAt INTEGER NOT NULL,
                        retryCount INTEGER NOT NULL,
                        lastError TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_tombstones (
                        tombstoneKey TEXT NOT NULL PRIMARY KEY,
                        entityType TEXT NOT NULL,
                        entityId TEXT NOT NULL,
                        deletedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS synced_keys (
                        syncedKey TEXT NOT NULL PRIMARY KEY,
                        userUid TEXT NOT NULL,
                        entityType TEXT NOT NULL,
                        entityId TEXT NOT NULL,
                        lastSyncedVersion INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_metadata (
                        id INTEGER NOT NULL PRIMARY KEY,
                        lastSyncedUid TEXT,
                        lastSyncedAt INTEGER,
                        lastError TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN upiDetectionEnabled INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS upi_detections (
                        id TEXT NOT NULL PRIMARY KEY,
                        sourcePackage TEXT NOT NULL,
                        appName TEXT NOT NULL,
                        amountINR REAL NOT NULL,
                        type TEXT NOT NULL,
                        counterparty TEXT NOT NULL,
                        suggestedTitle TEXT NOT NULL,
                        suggestedCategory TEXT NOT NULL,
                        transactionDate TEXT NOT NULL,
                        transactionTime TEXT NOT NULL,
                        detectedAt INTEGER NOT NULL,
                        upiRefId TEXT,
                        dedupeFingerprint TEXT NOT NULL,
                        status TEXT NOT NULL,
                        confirmedTransactionId TEXT,
                        resolvedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_upi_detections_upiRefId ON upi_detections(upiRefId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_upi_detections_dedupeFingerprint ON upi_detections(dedupeFingerprint)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_upi_detections_status_detectedAt ON upi_detections(status, detectedAt)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN biometricEnabled INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_transactions_date_createdAt ON transactions(date, createdAt)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_transactions_category ON transactions(category)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_transactions_type ON transactions(type)"
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gaikwad_expense_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateSeedData(database)
                    }
                }
            }
        }

        suspend fun ensureDefaultSettings(database: AppDatabase) {
            database.appSettingsDao().insertIfAbsent(
                AppSettingsEntity(
                    id = 1,
                    trackerName = "Gaikwad Expense Tracker",
                    currency = "INR",
                    monthlyBudgetINR = 35000.0,
                    privacyMode = false,
                    isLocked = false
                )
            )
        }

        suspend fun populateSeedData(database: AppDatabase) {
            ensureDefaultSettings(database)
            populateDemoContent(database)
        }

        suspend fun populateDemoContent(database: AppDatabase) {
            val transactionDao = database.transactionDao()
            val goalDao = database.savingsGoalDao()
            val shortcutDao = database.quickShortcutDao()
            val budgetDao = database.categoryBudgetDao()

            shortcutDao.insertAll(
                listOf(
                    QuickShortcutEntity("sc_chai", "Chai", 30.0, Categories.FOOD_DINING, PaymentMethods.UPI),
                    QuickShortcutEntity("sc_lunch", "Lunch", 180.0, Categories.FOOD_DINING, PaymentMethods.UPI),
                    QuickShortcutEntity("sc_auto", "Auto", 60.0, Categories.TRANSPORT, PaymentMethods.CASH),
                    QuickShortcutEntity("sc_groceries", "Groceries", 450.0, Categories.FOOD_DINING, PaymentMethods.UPI),
                    QuickShortcutEntity("sc_fuel", "Fuel", 500.0, Categories.TRANSPORT, PaymentMethods.CARD)
                )
            )

            budgetDao.insertAll(
                listOf(
                    CategoryBudgetEntity(Categories.FOOD_DINING, 6000.0),
                    CategoryBudgetEntity(Categories.TRANSPORT, 3000.0),
                    CategoryBudgetEntity(Categories.SHOPPING, 5000.0),
                    CategoryBudgetEntity(Categories.BILLS_UTILITIES, 4000.0),
                    CategoryBudgetEntity(Categories.ENTERTAINMENT, 2500.0)
                )
            )

            goalDao.insertAll(
                listOf(
                    SavingsGoalEntity("goal_emergency", "Emergency Fund", 50000.0, 35000.0, null, "#10B981"),
                    SavingsGoalEntity("goal_trip", "Weekend Getaway", 15000.0, 6000.0, null, "#0EA5E9"),
                    SavingsGoalEntity("goal_laptop", "New Laptop", 80000.0, 22000.0, null, "#8B5CF6")
                )
            )

            // Seed demo transactions around current date
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            val todayStr = dateFormat.format(cal.time)

            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayStr = dateFormat.format(cal.time)

            cal.add(Calendar.DAY_OF_YEAR, -2)
            val threeDaysAgoStr = dateFormat.format(cal.time)

            cal.add(Calendar.DAY_OF_YEAR, -2)
            val fiveDaysAgoStr = dateFormat.format(cal.time)

            cal.set(Calendar.DAY_OF_MONTH, 1)
            val firstOfMonthStr = dateFormat.format(cal.time)

            val now = System.currentTimeMillis()

            val demoTransactions = listOf(
                TransactionEntity(
                    id = "demo_income",
                    title = "Monthly Salary Deposit",
                    amountINR = 65000.0,
                    type = "income",
                    category = Categories.INCOME_SALARY,
                    paymentMethod = PaymentMethods.BANK_TRANSFER,
                    date = firstOfMonthStr,
                    recurringMonthly = true,
                    notes = "Primary direct corporate credit",
                    createdAt = now - 86400000L * 10
                ),
                TransactionEntity(
                    id = "demo_chai_poha",
                    title = "Morning Masala Chai & Poha",
                    amountINR = 75.0,
                    type = "expense",
                    category = Categories.FOOD_DINING,
                    paymentMethod = PaymentMethods.UPI,
                    date = todayStr,
                    notes = "Breakfast near metro station",
                    createdAt = now - 3600000L * 2
                ),
                TransactionEntity(
                    id = "demo_metro",
                    title = "Metro & Auto Commute",
                    amountINR = 120.0,
                    type = "expense",
                    category = Categories.TRANSPORT,
                    paymentMethod = PaymentMethods.UPI,
                    date = todayStr,
                    reimbursable = true,
                    notes = "Office round trip",
                    createdAt = now - 3600000L * 4
                ),
                TransactionEntity(
                    id = "demo_veggies",
                    title = "Fresh Vegetables & Dairy",
                    amountINR = 640.0,
                    type = "expense",
                    category = Categories.FOOD_DINING,
                    paymentMethod = PaymentMethods.UPI,
                    date = yesterdayStr,
                    notes = "Weekly market restock",
                    createdAt = now - 86400000L
                ),
                TransactionEntity(
                    id = "demo_broadband",
                    title = "Fiber Broadband Plan",
                    amountINR = 999.0,
                    type = "expense",
                    category = Categories.BILLS_UTILITIES,
                    paymentMethod = PaymentMethods.CARD,
                    date = threeDaysAgoStr,
                    recurringMonthly = true,
                    notes = "High-speed home Wi-Fi",
                    createdAt = now - 86400000L * 3
                ),
                TransactionEntity(
                    id = "demo_gym",
                    title = "Gym & Strength Studio",
                    amountINR = 1800.0,
                    type = "expense",
                    category = Categories.HEALTH_FITNESS,
                    paymentMethod = PaymentMethods.CARD,
                    date = fiveDaysAgoStr,
                    recurringMonthly = true,
                    notes = "Monthly membership renewal",
                    createdAt = now - 86400000L * 5
                ),
                TransactionEntity(
                    id = "demo_shoes",
                    title = "Running Shoes & Socks",
                    amountINR = 3490.0,
                    type = "expense",
                    category = Categories.SHOPPING,
                    paymentMethod = PaymentMethods.CARD,
                    date = fiveDaysAgoStr,
                    taxDeductible = false,
                    notes = "Decathlon weekend sports sale",
                    createdAt = now - 86400000L * 5 - 1000L
                ),
                TransactionEntity(
                    id = "demo_dinner",
                    title = "Team Dinner & Drinks",
                    amountINR = 1450.0,
                    type = "expense",
                    category = Categories.FOOD_DINING,
                    paymentMethod = PaymentMethods.CARD,
                    date = threeDaysAgoStr,
                    notes = "Social gathering",
                    createdAt = now - 86400000L * 3 - 5000L
                )
            )

            transactionDao.insertAll(demoTransactions)
        }
    }
}

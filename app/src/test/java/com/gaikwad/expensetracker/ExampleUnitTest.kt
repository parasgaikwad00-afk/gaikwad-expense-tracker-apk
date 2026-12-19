package com.gaikwad.expensetracker

import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.ChartTimeframe
import com.gaikwad.expensetracker.data.model.PaymentMethods
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.model.TransactionFilterState
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations
import com.gaikwad.expensetracker.util.PinSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class ExampleUnitTest {
    @Test
    fun testCurrencyConversion() {
        val inr = 1000.0
        val usd = CurrencyUtils.convertFromINR(inr, "USD")
        assertEquals(12.0, usd, 0.01)

        val backToInr = CurrencyUtils.convertToINR(12.0, "USD")
        assertEquals(1000.0, backToInr, 0.5)

        val jpy = CurrencyUtils.convertFromINR(1000.0, "JPY")
        assertEquals(1800.0, jpy, 0.01)
        assertEquals(1000.0, CurrencyUtils.convertToINR(jpy, "JPY"), 0.5)
    }

    @Test
    fun testCurrencyFormatting() {
        val formattedINR = CurrencyUtils.formatCurrency(5000.0, "INR", isPrivacyMode = false)
        assertTrue(formattedINR.contains("₹") && formattedINR.contains("5,000"))

        val masked = CurrencyUtils.formatCurrency(5000.0, "INR", isPrivacyMode = true)
        assertEquals("₹••••", masked)

        val formattedUSD = CurrencyUtils.formatCurrency(1000.0, "USD", isPrivacyMode = false)
        assertTrue(formattedUSD.contains("$") && formattedUSD.contains("12"))
    }

    @Test
    fun testFinancialHealthRespectsCurrency() {
        val txs = listOf(
            TransactionEntity("1", "Salary", 100000.0, "income", Categories.INCOME_SALARY, PaymentMethods.BANK_TRANSFER, "2026-12-01"),
            TransactionEntity("2", "Rent", 20000.0, "expense", Categories.BILLS_UTILITIES, PaymentMethods.BANK_TRANSFER, "2026-12-02")
        )
        val kpi = ExpenseCalculations.calculateKpiSummary(txs, 50000.0, "2026-12", "2026-12-15")
        val breakdown = ExpenseCalculations.calculateCategoryBreakdown(txs, "2026-12")
        val healthUsd = ExpenseCalculations.calculateFinancialHealth(kpi, breakdown, "USD")

        assertFalse(healthUsd.summary.contains("₹"))
        assertFalse(healthUsd.topRecommendation.contains("₹"))
        assertTrue(healthUsd.summary.contains("$"))
        assertTrue(healthUsd.topRecommendation.contains("$"))
    }

    @Test
    fun testKpiCalculations() {
        val txs = listOf(
            TransactionEntity(
                id = "1",
                title = "Salary",
                amountINR = 50000.0,
                type = "income",
                category = Categories.INCOME_SALARY,
                paymentMethod = PaymentMethods.BANK_TRANSFER,
                date = "2026-12-01"
            ),
            TransactionEntity(
                id = "2",
                title = "Groceries",
                amountINR = 2000.0,
                type = "expense",
                category = Categories.FOOD_DINING,
                paymentMethod = PaymentMethods.UPI,
                date = "2026-12-05"
            ),
            TransactionEntity(
                id = "3",
                title = "Dinner",
                amountINR = 1000.0,
                type = "expense",
                category = Categories.FOOD_DINING,
                paymentMethod = PaymentMethods.CARD,
                date = "2026-12-10"
            )
        )

        val kpi = ExpenseCalculations.calculateKpiSummary(
            transactions = txs,
            monthlyBudgetINR = 20000.0,
            selectedMonthKey = "2026-12",
            referenceISO = "2026-12-10"
        )

        assertEquals(50000.0, kpi.incomeMonthINR, 0.01)
        assertEquals(3000.0, kpi.expensesMonthINR, 0.01)
        assertEquals(47000.0, kpi.netCashflowMonthINR, 0.01)
        assertEquals(17000.0, kpi.remainingBudgetINR, 0.01)
        assertEquals(1000.0, kpi.expensesTodayINR, 0.01)
        assertEquals(1000.0, kpi.expensesWeekINR, 0.01) // Dec 10 2026 is Thursday; Dec 5 is Saturday prior week
    }

    @Test
    fun testIsoDateValidationAndWeekBoundaries() {
        assertTrue(ExpenseCalculations.isValidIsoDate("2026-12-17"))
        assertTrue(ExpenseCalculations.isValidIsoDate("2024-02-29"))
        assertFalse(ExpenseCalculations.isValidIsoDate("2025-02-29"))
        assertFalse(ExpenseCalculations.isValidIsoDate("2026-13-01"))
        assertFalse(ExpenseCalculations.isValidIsoDate("17-12-2026"))
        assertFalse(ExpenseCalculations.isValidIsoDate("not-a-date"))

        // Cross-year week: Mon Dec 29, 2025 through Sun Jan 4, 2026; reference Fri Jan 2, 2026
        assertTrue(ExpenseCalculations.isInCurrentWeek("2025-12-29", "2026-01-02"))
        assertTrue(ExpenseCalculations.isInCurrentWeek("2026-01-04", "2026-01-02"))
        assertFalse(ExpenseCalculations.isInCurrentWeek("2025-12-28", "2026-01-02"))
        assertFalse(ExpenseCalculations.isInCurrentWeek("2026-01-05", "2026-01-02"))
    }

    @Test
    fun testWeeklyAndTimeframeKpiFiltering() {
        // Reference date: 2026-12-17 (Thursday; week is Mon 2026-12-14 .. Sun 2026-12-20)
        val ref = "2026-12-17"
        val txs = listOf(
            TransactionEntity("t1", "Today Coffee", 200.0, "expense", Categories.FOOD_DINING, PaymentMethods.UPI, "2026-12-17"),
            TransactionEntity("t2", "Monday Cab", 400.0, "expense", Categories.TRANSPORT, PaymentMethods.UPI, "2026-12-14"),
            TransactionEntity("t3", "Last Week Shop", 3000.0, "expense", Categories.SHOPPING, PaymentMethods.CARD, "2026-12-10"),
            TransactionEntity("t4", "Last Month Bill", 5000.0, "expense", Categories.BILLS_UTILITIES, PaymentMethods.CARD, "2026-11-15"),
            TransactionEntity("t5", "December Salary", 60000.0, "income", Categories.INCOME_SALARY, PaymentMethods.BANK_TRANSFER, "2026-12-01"),
            TransactionEntity("t6", "Weekly Freelance", 1000.0, "income", Categories.INCOME_SALARY, PaymentMethods.BANK_TRANSFER, "2026-12-15")
        )

        val weekTxs = ExpenseCalculations.filterTransactionsByTimeframe(txs, ChartTimeframe.WEEK, "2026-12", ref)
        assertEquals(setOf("t1", "t2", "t6"), weekTxs.map { it.id }.toSet())

        val weekKpi = ExpenseCalculations.calculateTimeframeKpiSummary(txs, ChartTimeframe.WEEK, 35000.0, "2026-12", ref)
        assertEquals(300.0, weekKpi.averageExpenseINR, 0.01) // (200 + 400) / 2
        assertEquals(40.0, weekKpi.savingsRatePercent, 0.01) // (1000 - 600) / 1000 * 100

        val todayKpi = ExpenseCalculations.calculateTimeframeKpiSummary(txs, ChartTimeframe.TODAY, 35000.0, "2026-12", ref)
        assertEquals(200.0, todayKpi.averageExpenseINR, 0.01)
        assertEquals(0.0, todayKpi.savingsRatePercent, 0.01)

        val allKpi = ExpenseCalculations.calculateTimeframeKpiSummary(txs, ChartTimeframe.ALL, 35000.0, "2026-12", ref)
        assertEquals(2150.0, allKpi.averageExpenseINR, 0.01) // (200+400+3000+5000)/4
    }

    @Test
    fun testDaysRemainingInMonth() {
        assertEquals(15, ExpenseCalculations.getDaysRemainingInMonth("2026-12", "2026-12-17"))
        assertEquals(31, ExpenseCalculations.getDaysRemainingInMonth("2027-01", "2026-12-17"))
        assertEquals(1, ExpenseCalculations.getDaysRemainingInMonth("2026-11", "2026-12-17"))
    }

    @Test
    fun testDateCalculationsThreadSafety() {
        val pool = Executors.newFixedThreadPool(8)
        val tasks = (1..200).map { i ->
            Callable {
                val valid = ExpenseCalculations.isValidIsoDate("2026-12-${"%02d".format((i % 28) + 1)}")
                val label = ExpenseCalculations.formatMonthLabel("2026-12")
                val inWeek = ExpenseCalculations.isInCurrentWeek("2026-12-14", "2026-12-17")
                valid && label.isNotBlank() && inWeek
            }
        }
        val results = pool.invokeAll(tasks).map { it.get() }
        pool.shutdown()
        assertTrue(results.all { it })
    }

    @Test
    fun testPinSecurityHashingAndThrottling() {
        val salt = PinSecurity.generateSalt()
        val hash = PinSecurity.hashPin("4829", salt)
        assertTrue(hash.startsWith("pbkdf2_sha256:120000:") || hash.startsWith("pbkdf2_sha1:120000:"))
        assertNotEquals(hash, PinSecurity.hashPin("4829", PinSecurity.generateSalt()))
        assertTrue(PinSecurity.verifyHash("4829", salt, hash))
        assertFalse(PinSecurity.verifyHash("0000", salt, hash))

        // Legacy SHA-256 verification and rehash check
        val legacyInput = "gaikwad_pin_v1:$salt:1357"
        val legacyHash = MessageDigest.getInstance("SHA-256")
            .digest(legacyInput.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertTrue(PinSecurity.verifyHash("1357", salt, legacyHash))
        assertTrue(PinSecurity.needsRehash(legacyHash))

        // Lockout schedule
        assertEquals(0L, PinSecurity.computeLockoutDurationMillis(4))
        assertEquals(30_000L, PinSecurity.computeLockoutDurationMillis(5))
        assertEquals(60_000L, PinSecurity.computeLockoutDurationMillis(6))
        assertEquals(120_000L, PinSecurity.computeLockoutDurationMillis(7))
        assertEquals(300_000L, PinSecurity.computeLockoutDurationMillis(8))
    }

    @Test
    fun testTransactionFiltering() {
        val txs = listOf(
            TransactionEntity("1", "Chai", 50.0, "expense", Categories.FOOD_DINING, PaymentMethods.UPI, "2026-12-01"),
            TransactionEntity("2", "Metro", 100.0, "expense", Categories.TRANSPORT, PaymentMethods.CASH, "2026-12-02"),
            TransactionEntity("3", "Sneakers", 3000.0, "expense", Categories.SHOPPING, PaymentMethods.CARD, "2026-12-03")
        )

        val filter = TransactionFilterState(
            category = Categories.FOOD_DINING
        )
        val filtered = ExpenseCalculations.filterAndSortTransactions(txs, filter)
        assertEquals(1, filtered.size)
        assertEquals("Chai", filtered[0].title)
    }
}

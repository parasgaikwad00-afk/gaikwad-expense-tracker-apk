package com.gaikwad.expensetracker.util

import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.CategorySpendItem
import com.gaikwad.expensetracker.data.model.ChartTimeframe
import com.gaikwad.expensetracker.data.model.FinancialHealthInsight
import com.gaikwad.expensetracker.data.model.KpiDashboardSummary
import com.gaikwad.expensetracker.data.model.RecurringBillItem
import com.gaikwad.expensetracker.data.model.SortOption
import com.gaikwad.expensetracker.data.model.TagFilter
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.model.TransactionFilterState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ExpenseCalculations {
    private val isoRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")

    private val isoFormatLocal = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
        }
    }

    private val monthFormatLocal = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM", Locale.US).apply {
            isLenient = false
        }
    }

    private val monthYearDisplayLocal = ThreadLocal.withInitial {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    }

    private fun isoFormat(): SimpleDateFormat = isoFormatLocal.get()!!
    private fun monthFormat(): SimpleDateFormat = monthFormatLocal.get()!!
    private fun monthYearDisplay(): SimpleDateFormat = monthYearDisplayLocal.get()!!

    fun getTodayISO(): String = isoFormat().format(Date())

    fun getCurrentMonthKey(): String = monthFormat().format(Date())

    fun isValidIsoDate(dateStr: String): Boolean {
        val trimmed = dateStr.trim()
        if (!isoRegex.matches(trimmed)) return false
        return try {
            isoFormat().parse(trimmed) != null
        } catch (_: Exception) {
            false
        }
    }

    fun formatMonthLabel(monthKey: String): String {
        return try {
            val date = monthFormat().parse(monthKey) ?: return monthKey
            monthYearDisplay().format(date)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        return try {
            val date = monthFormat().parse(monthKey) ?: return monthKey
            val cal = Calendar.getInstance()
            cal.time = date
            cal.add(Calendar.MONTH, deltaMonths)
            monthFormat().format(cal.time)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun getDaysRemainingInMonth(
        selectedMonthKey: String = getCurrentMonthKey(),
        referenceISO: String = getTodayISO()
    ): Int {
        val refMonthKey = referenceISO.take(7)
        val selectedDate = try {
            monthFormat().parse(selectedMonthKey)
        } catch (_: Exception) {
            null
        } ?: return run {
            val cal = Calendar.getInstance()
            val currentDay = cal.get(Calendar.DAY_OF_MONTH)
            val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            maxOf(1, maxDays - currentDay + 1)
        }

        val monthCal = Calendar.getInstance().apply { time = selectedDate }
        val maxDays = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        return when {
            selectedMonthKey == refMonthKey -> {
                val refDate = try {
                    isoFormat().parse(referenceISO)
                } catch (_: Exception) {
                    null
                }
                val currentDay = if (refDate != null) {
                    Calendar.getInstance().apply { time = refDate }.get(Calendar.DAY_OF_MONTH)
                } else {
                    Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
                }
                maxOf(1, maxDays - currentDay + 1)
            }
            selectedMonthKey > refMonthKey -> maxDays
            else -> 1
        }
    }

    fun isInCurrentWeek(
        dateISO: String,
        referenceISO: String = getTodayISO()
    ): Boolean {
        if (!isValidIsoDate(dateISO) || !isValidIsoDate(referenceISO)) return false
        return try {
            val txDate = isoFormat().parse(dateISO) ?: return false
            val refDate = isoFormat().parse(referenceISO) ?: return false

            val weekStart = Calendar.getInstance(Locale.US).apply {
                time = refDate
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                val dayOfWeek = get(Calendar.DAY_OF_WEEK)
                val daysFromMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
                add(Calendar.DAY_OF_YEAR, -daysFromMonday)
            }

            val weekEnd = (weekStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 6)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }

            val txTime = txDate.time
            txTime in weekStart.timeInMillis..weekEnd.timeInMillis
        } catch (_: Exception) {
            false
        }
    }

    fun filterTransactionsByTimeframe(
        transactions: List<TransactionEntity>,
        timeframe: ChartTimeframe,
        selectedMonthKey: String = getCurrentMonthKey(),
        referenceISO: String = getTodayISO()
    ): List<TransactionEntity> {
        return when (timeframe) {
            ChartTimeframe.TODAY -> transactions.filter { it.date == referenceISO }
            ChartTimeframe.WEEK -> transactions.filter { isInCurrentWeek(it.date, referenceISO) }
            ChartTimeframe.MONTH -> transactions.filter { it.date.startsWith(selectedMonthKey) }
            ChartTimeframe.ALL -> transactions
        }
    }

    fun filterAndSortTransactions(
        transactions: List<TransactionEntity>,
        filters: TransactionFilterState
    ): List<TransactionEntity> {
        return transactions.filter { tx ->
            val matchesSearch = if (filters.search.isBlank()) true else {
                tx.title.contains(filters.search, ignoreCase = true) ||
                        (tx.notes?.contains(filters.search, ignoreCase = true) ?: false) ||
                        tx.category.contains(filters.search, ignoreCase = true) ||
                        tx.paymentMethod.contains(filters.search, ignoreCase = true)
            }

            val matchesCategory = if (filters.category == "All") true else tx.category == filters.category
            val matchesPaymentMethod = if (filters.paymentMethod == "All") true else tx.paymentMethod == filters.paymentMethod

            val matchesDateFrom = if (filters.dateFrom.isBlank()) true else tx.date >= filters.dateFrom
            val matchesDateTo = if (filters.dateTo.isBlank()) true else tx.date <= filters.dateTo

            val matchesTag = when (filters.tagFilter) {
                TagFilter.ALL -> true
                TagFilter.TAX_DEDUCTIBLE -> tx.taxDeductible
                TagFilter.REIMBURSABLE -> tx.reimbursable
                TagFilter.HAS_RECEIPT -> !tx.receiptImage.isNullOrBlank()
            }

            matchesSearch && matchesCategory && matchesPaymentMethod && matchesDateFrom && matchesDateTo && matchesTag
        }.sortedWith { a, b ->
            when (filters.sortBy) {
                SortOption.NEWEST -> {
                    val dateCmp = b.date.compareTo(a.date)
                    if (dateCmp != 0) dateCmp else b.createdAt.compareTo(a.createdAt)
                }
                SortOption.OLDEST -> {
                    val dateCmp = a.date.compareTo(b.date)
                    if (dateCmp != 0) dateCmp else a.createdAt.compareTo(b.createdAt)
                }
                SortOption.HIGHEST -> b.amountINR.compareTo(a.amountINR)
                SortOption.LOWEST -> a.amountINR.compareTo(b.amountINR)
            }
        }
    }

    fun calculateKpiSummary(
        transactions: List<TransactionEntity>,
        monthlyBudgetINR: Double,
        selectedMonthKey: String = getCurrentMonthKey(),
        referenceISO: String = getTodayISO()
    ): KpiDashboardSummary {
        var expensesTodayINR = 0.0
        var expensesWeekINR = 0.0
        var expensesMonthINR = 0.0
        var incomeMonthINR = 0.0
        var monthExpenseCount = 0

        transactions.forEach { tx ->
            val isExpense = tx.type.equals("expense", ignoreCase = true)
            val isIncome = tx.type.equals("income", ignoreCase = true)

            if (tx.date.startsWith(selectedMonthKey)) {
                if (isExpense) {
                    expensesMonthINR += tx.amountINR
                    monthExpenseCount++
                } else if (isIncome) {
                    incomeMonthINR += tx.amountINR
                }
            }

            if (tx.date == referenceISO && isExpense) {
                expensesTodayINR += tx.amountINR
            }

            if (isExpense && isInCurrentWeek(tx.date, referenceISO)) {
                expensesWeekINR += tx.amountINR
            }
        }

        val netCashflow = incomeMonthINR - expensesMonthINR
        val savingsRate = if (incomeMonthINR > 0) {
            maxOf(0.0, ((incomeMonthINR - expensesMonthINR) / incomeMonthINR) * 100.0)
        } else 0.0

        val remainingBudget = maxOf(0.0, monthlyBudgetINR - expensesMonthINR)
        val daysRemaining = getDaysRemainingInMonth(selectedMonthKey, referenceISO)
        val dailySafeSpend = if (daysRemaining > 0) remainingBudget / daysRemaining else 0.0
        val budgetUsagePercent = if (monthlyBudgetINR > 0) (expensesMonthINR / monthlyBudgetINR) * 100.0 else 0.0
        val avgExpense = if (monthExpenseCount > 0) expensesMonthINR / monthExpenseCount else 0.0

        return KpiDashboardSummary(
            expensesTodayINR = expensesTodayINR,
            expensesWeekINR = expensesWeekINR,
            expensesMonthINR = expensesMonthINR,
            incomeMonthINR = incomeMonthINR,
            netCashflowMonthINR = netCashflow,
            savingsRatePercent = savingsRate,
            remainingBudgetINR = remainingBudget,
            dailySafeSpendINR = dailySafeSpend,
            budgetUsagePercent = budgetUsagePercent,
            totalTransactionsCount = transactions.size,
            monthTransactionsCount = monthExpenseCount,
            expenseCount = monthExpenseCount,
            averageExpenseINR = avgExpense
        )
    }

    fun calculateTimeframeKpiSummary(
        transactions: List<TransactionEntity>,
        timeframe: ChartTimeframe,
        monthlyBudgetINR: Double,
        selectedMonthKey: String = getCurrentMonthKey(),
        referenceISO: String = getTodayISO()
    ): KpiDashboardSummary {
        val baseMonthKpi = calculateKpiSummary(
            transactions = transactions,
            monthlyBudgetINR = monthlyBudgetINR,
            selectedMonthKey = selectedMonthKey,
            referenceISO = referenceISO
        )

        val scopedTransactions = filterTransactionsByTimeframe(
            transactions = transactions,
            timeframe = timeframe,
            selectedMonthKey = selectedMonthKey,
            referenceISO = referenceISO
        )

        var scopedExpenseINR = 0.0
        var scopedIncomeINR = 0.0
        var scopedExpenseCount = 0

        scopedTransactions.forEach { tx ->
            if (tx.type.equals("expense", ignoreCase = true)) {
                scopedExpenseINR += tx.amountINR
                scopedExpenseCount++
            } else if (tx.type.equals("income", ignoreCase = true)) {
                scopedIncomeINR += tx.amountINR
            }
        }

        val scopedNetCashflow = scopedIncomeINR - scopedExpenseINR
        val scopedSavingsRate = if (scopedIncomeINR > 0) {
            maxOf(0.0, ((scopedIncomeINR - scopedExpenseINR) / scopedIncomeINR) * 100.0)
        } else 0.0
        val scopedAvgExpense = if (scopedExpenseCount > 0) scopedExpenseINR / scopedExpenseCount else 0.0

        return baseMonthKpi.copy(
            expensesMonthINR = if (timeframe == ChartTimeframe.MONTH) baseMonthKpi.expensesMonthINR else scopedExpenseINR,
            incomeMonthINR = if (timeframe == ChartTimeframe.MONTH) baseMonthKpi.incomeMonthINR else scopedIncomeINR,
            netCashflowMonthINR = if (timeframe == ChartTimeframe.MONTH) baseMonthKpi.netCashflowMonthINR else scopedNetCashflow,
            savingsRatePercent = scopedSavingsRate,
            totalTransactionsCount = scopedTransactions.size,
            monthTransactionsCount = scopedExpenseCount,
            expenseCount = scopedExpenseCount,
            averageExpenseINR = scopedAvgExpense
        )
    }

    fun calculateCategoryBreakdown(
        transactions: List<TransactionEntity>,
        monthKey: String? = null
    ): List<CategorySpendItem> {
        val filtered = transactions.filter { tx ->
            tx.type.equals("expense", ignoreCase = true) &&
                    (monthKey == null || tx.date.startsWith(monthKey))
        }

        val totalExpenses = filtered.sumOf { it.amountINR }
        if (totalExpenses == 0.0) return emptyList()

        val grouped = filtered.groupBy { it.category }
        return grouped.map { (cat, txList) ->
            val sum = txList.sumOf { it.amountINR }
            CategorySpendItem(
                category = cat,
                totalINR = sum,
                percentage = (sum / totalExpenses) * 100.0,
                count = txList.size,
                color = Categories.getColor(cat)
            )
        }.sortedByDescending { it.totalINR }
    }

    fun calculateRecurringBills(
        transactions: List<TransactionEntity>,
        currentMonthKey: String = getCurrentMonthKey()
    ): List<RecurringBillItem> {
        val recurringTxs = transactions.filter { it.recurringMonthly && it.type.equals("expense", ignoreCase = true) }
        val distinctTemplates = recurringTxs.distinctBy { it.title.lowercase().trim() }

        return distinctTemplates.map { tx ->
            val dayOfMonth = try {
                val d = isoFormat().parse(tx.date)
                if (d != null) {
                    val c = Calendar.getInstance().apply { time = d }
                    c.get(Calendar.DAY_OF_MONTH)
                } else 1
            } catch (_: Exception) { 1 }

            val isPaidThisMonth = transactions.any {
                it.title.equals(tx.title, ignoreCase = true) &&
                        it.date.startsWith(currentMonthKey) &&
                        it.type.equals("expense", ignoreCase = true)
            }

            RecurringBillItem(
                title = tx.title,
                category = tx.category,
                amountINR = tx.amountINR,
                paymentMethod = tx.paymentMethod,
                dayOfMonth = dayOfMonth,
                isPaidThisMonth = isPaidThisMonth
            )
        }.sortedBy { it.dayOfMonth }
    }

    fun calculateFinancialHealth(
        kpi: KpiDashboardSummary,
        categoryBreakdown: List<CategorySpendItem>,
        currencyCode: String = "INR"
    ): FinancialHealthInsight {
        var score = 75
        val strengths = mutableListOf<String>()
        val riskAreas = mutableListOf<String>()

        if (kpi.savingsRatePercent >= 30.0) {
            score += 15
            strengths.add("Strong savings rate of ${"%.1f".format(kpi.savingsRatePercent)}% this month.")
        } else if (kpi.savingsRatePercent < 10.0 && kpi.incomeMonthINR > 0) {
            score -= 15
            riskAreas.add("Savings rate is low at ${"%.1f".format(kpi.savingsRatePercent)}%. Aim for 20%+.")
        }

        if (kpi.budgetUsagePercent <= 80.0) {
            score += 10
            strengths.add("Spending is safely within the planned monthly budget limit.")
        } else if (kpi.budgetUsagePercent > 100.0) {
            score -= 20
            riskAreas.add("Budget exceeded by ${"%.1f".format(kpi.budgetUsagePercent - 100.0)}%.")
        } else {
            riskAreas.add("Budget utilization is high at ${"%.1f".format(kpi.budgetUsagePercent)}%.")
        }

        val topCategory = categoryBreakdown.firstOrNull()
        if (topCategory != null && topCategory.percentage > 45.0) {
            score -= 8
            riskAreas.add("${topCategory.category} accounts for ${"%.1f".format(topCategory.percentage)}% of total expenses.")
        } else if (topCategory != null) {
            strengths.add("Expenses are balanced across varied spending categories.")
        }

        score = score.coerceIn(15, 98)

        val status = when {
            score >= 80 -> "Excellent"
            score >= 65 -> "Good"
            score >= 45 -> "Fair"
            else -> "Needs Attention"
        }

        val headline = when (status) {
            "Excellent" -> "Superb Financial Momentum"
            "Good" -> "Stable Cashflow & Discipline"
            "Fair" -> "Moderate Spending Pressure"
            else -> "Budget Attention Required"
        }

        val formattedSpent = CurrencyUtils.formatCurrency(kpi.expensesMonthINR, currencyCode)
        val formattedIncome = CurrencyUtils.formatCurrency(kpi.incomeMonthINR, currencyCode)
        val formattedSafeDaily = CurrencyUtils.formatCurrency(kpi.dailySafeSpendINR, currencyCode)

        val summary = "Your net cashflow is ${if (kpi.netCashflowMonthINR >= 0) "positive" else "negative"} with $formattedSpent spent against an income of $formattedIncome."
        val topRecommendation = if (kpi.dailySafeSpendINR > 0) {
            "Maintain a daily limit under $formattedSafeDaily to finish the month comfortably in surplus."
        } else {
            "Pause discretionary shopping and dining out for the remaining days of the month."
        }

        return FinancialHealthInsight(
            score = score,
            status = status,
            headline = headline,
            summary = summary,
            strengths = strengths,
            riskAreas = riskAreas,
            topRecommendation = topRecommendation
        )
    }
}

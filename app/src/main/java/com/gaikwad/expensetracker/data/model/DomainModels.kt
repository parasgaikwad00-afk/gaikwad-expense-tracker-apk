package com.gaikwad.expensetracker.data.model

import androidx.compose.ui.graphics.Color

enum class TransactionType(val value: String) {
    EXPENSE("expense"),
    INCOME("income")
}

object Categories {
    const val FOOD_DINING = "Food & Dining"
    const val TRANSPORT = "Transport"
    const val SHOPPING = "Shopping"
    const val BILLS_UTILITIES = "Bills & Utilities"
    const val HEALTH_FITNESS = "Health & Fitness"
    const val ENTERTAINMENT = "Entertainment"
    const val EDUCATION = "Education"
    const val INCOME_SALARY = "Income / Salary"

    val ALL = listOf(
        FOOD_DINING,
        TRANSPORT,
        SHOPPING,
        BILLS_UTILITIES,
        HEALTH_FITNESS,
        ENTERTAINMENT,
        EDUCATION,
        INCOME_SALARY
    )

    val EXPENSE_ONLY = listOf(
        FOOD_DINING,
        TRANSPORT,
        SHOPPING,
        BILLS_UTILITIES,
        HEALTH_FITNESS,
        ENTERTAINMENT,
        EDUCATION
    )

    fun getColor(category: String): Color {
        return when (category) {
            FOOD_DINING -> Color(0xFFF43F5E)
            TRANSPORT -> Color(0xFF0EA5E9)
            SHOPPING -> Color(0xFF8B5CF6)
            BILLS_UTILITIES -> Color(0xFFF59E0B)
            HEALTH_FITNESS -> Color(0xFF10B981)
            ENTERTAINMENT -> Color(0xFFEC4899)
            EDUCATION -> Color(0xFF6366F1)
            INCOME_SALARY -> Color(0xFF14B8A6)
            else -> Color(0xFF075B46)
        }
    }
}

object PaymentMethods {
    const val UPI = "Digital Wallet / UPI"
    const val CARD = "Card"
    const val CASH = "Cash"
    const val BANK_TRANSFER = "Bank Transfer"

    val ALL = listOf(UPI, CARD, CASH, BANK_TRANSFER)
}

enum class SortOption(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    HIGHEST("Highest Amount"),
    LOWEST("Lowest Amount")
}

enum class TagFilter(val label: String) {
    ALL("All Tags"),
    TAX_DEDUCTIBLE("Tax Deductible"),
    REIMBURSABLE("Reimbursable"),
    HAS_RECEIPT("Has Receipt")
}

enum class ChartTimeframe(val label: String) {
    TODAY("Today"),
    WEEK("This Week"),
    MONTH("This Month"),
    ALL("All Time")
}

data class TransactionFilterState(
    val search: String = "",
    val category: String = "All",
    val paymentMethod: String = "All",
    val dateFrom: String = "",
    val dateTo: String = "",
    val sortBy: SortOption = SortOption.NEWEST,
    val tagFilter: TagFilter = TagFilter.ALL
)

data class KpiDashboardSummary(
    val expensesTodayINR: Double,
    val expensesWeekINR: Double,
    val expensesMonthINR: Double,
    val incomeMonthINR: Double,
    val netCashflowMonthINR: Double,
    val savingsRatePercent: Double,
    val remainingBudgetINR: Double,
    val dailySafeSpendINR: Double,
    val budgetUsagePercent: Double,
    val totalTransactionsCount: Int,
    val monthTransactionsCount: Int,
    val expenseCount: Int,
    val averageExpenseINR: Double
)

data class CategorySpendItem(
    val category: String,
    val totalINR: Double,
    val percentage: Double,
    val count: Int,
    val color: Color
)

data class RecurringBillItem(
    val title: String,
    val category: String,
    val amountINR: Double,
    val paymentMethod: String,
    val dayOfMonth: Int,
    val isPaidThisMonth: Boolean
)

data class FinancialHealthInsight(
    val score: Int, // 1-100
    val status: String, // "Excellent" | "Good" | "Fair" | "Needs Attention"
    val headline: String,
    val summary: String,
    val strengths: List<String>,
    val riskAreas: List<String>,
    val topRecommendation: String
)

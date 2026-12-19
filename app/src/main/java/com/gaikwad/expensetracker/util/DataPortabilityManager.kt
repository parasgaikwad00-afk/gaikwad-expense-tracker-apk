package com.gaikwad.expensetracker.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FinancialBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long,
    val trackerName: String,
    val currency: String,
    val monthlyBudgetINR: Double,
    val privacyMode: Boolean,
    val selectedTheme: String,
    val transactions: List<TransactionEntity>,
    val savingsGoals: List<SavingsGoalEntity>,
    val quickShortcuts: List<QuickShortcutEntity>,
    val categoryBudgets: List<CategoryBudgetEntity>
)

data class PdfGenerationSummary(
    val pageCount: Int,
    val transactionCount: Int
)

interface StatementPdfPage {
    val canvas: Canvas
}

interface StatementPdfAdapter {
    fun startPage(width: Int, height: Int, pageNumber: Int): StatementPdfPage
    fun finishPage(page: StatementPdfPage)
    fun writeTo(outputStream: OutputStream)
    fun close()
}

class AndroidStatementPdfAdapter : StatementPdfAdapter {
    private val document = PdfDocument()

    private class RealPage(val page: PdfDocument.Page) : StatementPdfPage {
        override val canvas: Canvas get() = page.canvas
    }

    override fun startPage(width: Int, height: Int, pageNumber: Int): StatementPdfPage {
        val pageInfo = PdfDocument.PageInfo.Builder(width, height, pageNumber).create()
        return RealPage(document.startPage(pageInfo))
    }

    override fun finishPage(page: StatementPdfPage) {
        document.finishPage((page as RealPage).page)
    }

    override fun writeTo(outputStream: OutputStream) {
        document.writeTo(outputStream)
    }

    override fun close() {
        document.close()
    }
}

object DataPortabilityManager {
    private const val BACKUP_SCHEMA_VERSION = 1
    const val MAX_BACKUP_BYTES = 10 * 1024 * 1024 // 10 MB safety cap
    private const val MAX_BACKUP_TRANSACTIONS = 50_000
    private const val MAX_BACKUP_AUX_ITEMS = 1_000

    fun exportBackupJson(
        settings: AppSettingsEntity,
        transactions: List<TransactionEntity>,
        goals: List<SavingsGoalEntity>,
        shortcuts: List<QuickShortcutEntity>,
        categoryBudgets: List<CategoryBudgetEntity>,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("app", "Gaikwad Expense Tracker")
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("exportedAt", exportedAt)
            put(
                "settings",
                JSONObject().apply {
                    put("trackerName", settings.trackerName)
                    put("currency", settings.currency)
                    put("monthlyBudgetINR", settings.monthlyBudgetINR)
                    put("privacyMode", settings.privacyMode)
                    put("selectedTheme", settings.selectedTheme)
                    // Explicitly exclude pinSalt, pinHash, isLocked, failedPinAttempts, pinLockoutUntilMillis
                }
            )
            put(
                "transactions",
                JSONArray().apply {
                    transactions.forEach { tx ->
                        put(
                            JSONObject().apply {
                                put("id", tx.id)
                                put("title", tx.title)
                                put("amountINR", tx.amountINR)
                                put("type", tx.type)
                                put("category", tx.category)
                                put("paymentMethod", tx.paymentMethod)
                                put("date", tx.date)
                                put("recurringMonthly", tx.recurringMonthly)
                                put("notes", tx.notes ?: JSONObject.NULL)
                                put("taxDeductible", tx.taxDeductible)
                                put("reimbursable", tx.reimbursable)
                                put("createdAt", tx.createdAt)
                                put("updatedAt", tx.updatedAt ?: JSONObject.NULL)
                            }
                        )
                    }
                }
            )
            put(
                "savingsGoals",
                JSONArray().apply {
                    goals.forEach { g ->
                        put(
                            JSONObject().apply {
                                put("id", g.id)
                                put("name", g.name)
                                put("targetINR", g.targetINR)
                                put("savedINR", g.savedINR)
                                put("deadline", g.deadline ?: JSONObject.NULL)
                                put("color", g.color)
                                put("updatedAt", g.updatedAt)
                            }
                        )
                    }
                }
            )
            put(
                "quickShortcuts",
                JSONArray().apply {
                    shortcuts.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("id", s.id)
                                put("label", s.label)
                                put("amountINR", s.amountINR)
                                put("category", s.category)
                                put("paymentMethod", s.paymentMethod)
                                put("updatedAt", s.updatedAt)
                            }
                        )
                    }
                }
            )
            put(
                "categoryBudgets",
                JSONArray().apply {
                    categoryBudgets.forEach { b ->
                        put(
                            JSONObject().apply {
                                put("category", b.category)
                                put("budgetINR", b.budgetINR)
                                put("updatedAt", b.updatedAt)
                            }
                        )
                    }
                }
            )
        }
        return root.toString(2)
    }

    fun parseAndValidateBackupJson(rawJson: String): Result<FinancialBackupPayload> {
        return try {
            if (rawJson.isBlank()) {
                return Result.failure(IllegalArgumentException("Backup file is empty."))
            }
            if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) {
                return Result.failure(IllegalArgumentException("Backup file exceeds the 10 MB safety limit."))
            }
            val root = JSONObject(rawJson)
            val version = root.optInt("schemaVersion", -1)
            if (version != BACKUP_SCHEMA_VERSION) {
                return Result.failure(IllegalArgumentException("Unsupported backup version: $version."))
            }
            val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

            val settingsObj = root.optJSONObject("settings")
                ?: return Result.failure(IllegalArgumentException("Backup is missing settings section."))
            val trackerName = settingsObj.optString("trackerName", "").trim()
                .ifBlank { "Gaikwad Expense Tracker" }.take(100)
            val currency = settingsObj.optString("currency", "INR").trim()
                .takeIf { it in CurrencyUtils.CURRENCIES.keys } ?: "INR"
            val monthlyBudget = settingsObj.optDouble("monthlyBudgetINR", Double.NaN)
            if (!monthlyBudget.isFinite() || monthlyBudget <= 0.0) {
                return Result.failure(IllegalArgumentException("Invalid monthly budget in backup."))
            }
            val privacyMode = settingsObj.optBoolean("privacyMode", false)
            val selectedTheme = settingsObj.optString("selectedTheme", "emerald-finance")
                .ifBlank { "emerald-finance" }

            val txArr = root.optJSONArray("transactions")
                ?: return Result.failure(IllegalArgumentException("Backup is missing transactions array."))
            if (txArr.length() > MAX_BACKUP_TRANSACTIONS) {
                return Result.failure(IllegalArgumentException("Backup contains too many transactions (max $MAX_BACKUP_TRANSACTIONS)."))
            }
            val transactions = mutableListOf<TransactionEntity>()
            for (i in 0 until txArr.length()) {
                val obj = txArr.optJSONObject(i)
                    ?: return Result.failure(IllegalArgumentException("Invalid transaction entry at index $i."))
                val id = obj.optString("id", "").trim()
                val title = obj.optString("title", "").trim()
                val amount = obj.optDouble("amountINR", Double.NaN)
                val type = obj.optString("type", "").trim()
                val category = obj.optString("category", "").trim()
                val paymentMethod = obj.optString("paymentMethod", "").trim()
                val date = obj.optString("date", "").trim()

                if (id.isEmpty() || id.length > 128 || title.isEmpty() || !amount.isFinite() || amount <= 0.0 ||
                    (type != "expense" && type != "income") ||
                    category.isEmpty() || paymentMethod.isEmpty() ||
                    !ExpenseCalculations.isValidIsoDate(date)
                ) {
                    return Result.failure(IllegalArgumentException("Invalid transaction fields at index $i."))
                }

                val notes = if (obj.isNull("notes")) null else obj.optString("notes", "").takeIf { it.isNotEmpty() }?.take(1000)
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(1L)
                val updatedAt = if (obj.isNull("updatedAt")) null else obj.optLong("updatedAt", 0L).takeIf { it > 0L }

                transactions.add(
                    TransactionEntity(
                        id = id,
                        title = title.take(160),
                        amountINR = amount,
                        type = type,
                        category = category.take(80),
                        paymentMethod = paymentMethod.take(80),
                        date = date,
                        recurringMonthly = obj.optBoolean("recurringMonthly", false),
                        notes = notes,
                        receiptImage = null,
                        taxDeductible = obj.optBoolean("taxDeductible", false),
                        reimbursable = obj.optBoolean("reimbursable", false),
                        createdAt = createdAt,
                        updatedAt = updatedAt
                    )
                )
            }

            val goalsArr = root.optJSONArray("savingsGoals") ?: JSONArray()
            if (goalsArr.length() > MAX_BACKUP_AUX_ITEMS) {
                return Result.failure(IllegalArgumentException("Backup contains too many savings goals."))
            }
            val goals = mutableListOf<SavingsGoalEntity>()
            for (i in 0 until goalsArr.length()) {
                val obj = goalsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                val target = obj.optDouble("targetINR", Double.NaN)
                val saved = obj.optDouble("savedINR", 0.0)
                if (id.isEmpty() || id.length > 128 || name.isEmpty() || !target.isFinite() || target <= 0.0 || !saved.isFinite() || saved < 0.0) {
                    return Result.failure(IllegalArgumentException("Invalid savings goal at index $i."))
                }
                val deadline = if (obj.isNull("deadline")) null else obj.optString("deadline", "").takeIf { it.isNotBlank() }?.take(20)
                val color = obj.optString("color", "#10B981").ifBlank { "#10B981" }.take(16)
                val updatedAt = obj.optLong("updatedAt", 0L).coerceAtLeast(0L)
                goals.add(SavingsGoalEntity(id, name.take(120), target, saved, deadline, color, updatedAt))
            }

            val shortcutsArr = root.optJSONArray("quickShortcuts") ?: JSONArray()
            val shortcuts = mutableListOf<QuickShortcutEntity>()
            for (i in 0 until shortcutsArr.length()) {
                val obj = shortcutsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val label = obj.optString("label", "").trim()
                val amount = obj.optDouble("amountINR", Double.NaN)
                val category = obj.optString("category", "").trim()
                val method = obj.optString("paymentMethod", "").trim()
                if (id.isEmpty() || label.isEmpty() || !amount.isFinite() || amount <= 0.0 || category.isEmpty() || method.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Invalid shortcut at index $i."))
                }
                val updatedAt = obj.optLong("updatedAt", 0L).coerceAtLeast(0L)
                shortcuts.add(QuickShortcutEntity(id, label, amount, category, method, updatedAt))
            }

            val budgetsArr = root.optJSONArray("categoryBudgets") ?: JSONArray()
            val budgets = mutableListOf<CategoryBudgetEntity>()
            for (i in 0 until budgetsArr.length()) {
                val obj = budgetsArr.optJSONObject(i) ?: continue
                val category = obj.optString("category", "").trim()
                val budgetINR = obj.optDouble("budgetINR", Double.NaN)
                if (category.isEmpty() || !budgetINR.isFinite() || budgetINR <= 0.0) {
                    return Result.failure(IllegalArgumentException("Invalid category budget at index $i."))
                }
                val updatedAt = obj.optLong("updatedAt", 0L).coerceAtLeast(0L)
                budgets.add(CategoryBudgetEntity(category, budgetINR, updatedAt))
            }

            Result.success(
                FinancialBackupPayload(
                    schemaVersion = version,
                    exportedAt = exportedAt,
                    trackerName = trackerName,
                    currency = currency,
                    monthlyBudgetINR = monthlyBudget,
                    privacyMode = privacyMode,
                    selectedTheme = selectedTheme,
                    transactions = transactions,
                    savingsGoals = goals,
                    quickShortcuts = shortcuts,
                    categoryBudgets = budgets
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.localizedMessage ?: "Malformed JSON backup"))
        }
    }

    fun exportTransactionsCsv(
        transactions: List<TransactionEntity>,
        displayCurrency: String
    ): String {
        val sorted = transactions.sortedWith(
            compareByDescending<TransactionEntity> { it.date }.thenByDescending { it.createdAt }
        )
        val sb = StringBuilder()
        sb.append("ID,Date,Title,Type,Category,PaymentMethod,AmountINR,DisplayCurrency,DisplayAmount,RecurringMonthly,TaxDeductible,Reimbursable,Notes\n")
        for (tx in sorted) {
            val converted = CurrencyUtils.convertFromINR(tx.amountINR, displayCurrency)
            val cols = listOf(
                escapeCsvCell(tx.id, sanitizeFormula = true),
                escapeCsvCell(tx.date, sanitizeFormula = true),
                escapeCsvCell(tx.title, sanitizeFormula = true),
                escapeCsvCell(tx.type, sanitizeFormula = true),
                escapeCsvCell(tx.category, sanitizeFormula = true),
                escapeCsvCell(tx.paymentMethod, sanitizeFormula = true),
                String.format(Locale.US, "%.2f", tx.amountINR),
                escapeCsvCell(displayCurrency, sanitizeFormula = true),
                String.format(Locale.US, "%.2f", converted),
                tx.recurringMonthly.toString(),
                tx.taxDeductible.toString(),
                tx.reimbursable.toString(),
                escapeCsvCell(tx.notes ?: "", sanitizeFormula = true)
            )
            sb.append(cols.joinToString(",")).append('\n')
        }
        return sb.toString()
    }

    private fun escapeCsvCell(raw: String, sanitizeFormula: Boolean): String {
        val safe = if (sanitizeFormula && raw.isNotEmpty() && raw.first() in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val escaped = safe.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun generateMonthlyPdfStatement(
        outputStream: OutputStream,
        monthKey: String,
        transactions: List<TransactionEntity>,
        categoryBudgets: List<CategoryBudgetEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        settings: AppSettingsEntity,
        pdfAdapterFactory: () -> StatementPdfAdapter = { AndroidStatementPdfAdapter() }
    ): Result<PdfGenerationSummary> {
        val document = pdfAdapterFactory()
        return try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f
            val contentWidth = pageWidth - margin * 2f

            val currency = settings.currency
            val monthTxs = transactions
                .filter { it.date.startsWith(monthKey) }
                .sortedWith(compareByDescending<TransactionEntity> { it.date }.thenByDescending { it.createdAt })
            val kpi = ExpenseCalculations.calculateKpiSummary(
                transactions = transactions,
                monthlyBudgetINR = settings.monthlyBudgetINR,
                selectedMonthKey = monthKey,
                referenceISO = "$monthKey-28"
            )
            val categoryBreakdown = ExpenseCalculations.calculateCategoryBreakdown(transactions, monthKey)
            val budgetMap = categoryBudgets.associateBy { it.category }

            val headerBgPaint = Paint().apply { color = Color.rgb(7, 91, 70) }
            val accentPaint = Paint().apply { color = Color.rgb(200, 245, 90) }
            val boxBgPaint = Paint().apply { color = Color.rgb(241, 248, 244) }
            val rowAltPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
            val borderPaint = Paint().apply {
                color = Color.rgb(210, 232, 217)
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(220, 245, 232)
                textSize = 10f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(7, 91, 70)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 9.5f
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 9f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8.5f
            }

            var pageNumber = 1
            var currentPage = document.startPage(pageWidth, pageHeight, pageNumber)
            var canvas: Canvas = currentPage.canvas
            var y = margin

            fun drawPageFooter() {
                canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, borderPaint)
                canvas.drawText(
                    "${settings.trackerName} • Statement $monthKey • Page $pageNumber",
                    margin,
                    pageHeight - 20f,
                    footerPaint
                )
            }

            fun startNewPage() {
                drawPageFooter()
                document.finishPage(currentPage)
                pageNumber++
                currentPage = document.startPage(pageWidth, pageHeight, pageNumber)
                canvas = currentPage.canvas
                y = margin
            }

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > pageHeight - 54f) {
                    startNewPage()
                }
            }

            // Banner Header
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + 72f, 12f, 12f, headerBgPaint)
            canvas.drawRect(margin, y + 66f, pageWidth - margin, y + 72f, accentPaint)
            canvas.drawText(settings.trackerName.take(48), margin + 16f, y + 28f, titlePaint)
            val generatedStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            canvas.drawText(
                "Monthly Financial Statement — ${ExpenseCalculations.formatMonthLabel(monthKey)}  •  Currency: $currency  •  Generated: $generatedStr",
                margin + 16f,
                y + 50f,
                subtitlePaint
            )
            y += 88f

            // Executive KPI Summary
            canvas.drawText("Executive Summary", margin, y, sectionPaint)
            y += 8f
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + 78f, 8f, 8f, boxBgPaint)
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + 78f, 8f, 8f, borderPaint)

            val col1 = margin + 14f
            val col2 = margin + contentWidth / 3f + 8f
            val col3 = margin + (contentWidth * 2f / 3f) + 4f

            canvas.drawText("Total Income", col1, y + 20f, labelPaint)
            canvas.drawText(CurrencyUtils.formatCurrency(kpi.incomeMonthINR, currency), col1, y + 34f, valuePaint)

            canvas.drawText("Total Expenses", col2, y + 20f, labelPaint)
            canvas.drawText(CurrencyUtils.formatCurrency(kpi.expensesMonthINR, currency), col2, y + 34f, valuePaint)

            canvas.drawText("Net Cashflow", col3, y + 20f, labelPaint)
            canvas.drawText(CurrencyUtils.formatCurrency(kpi.netCashflowMonthINR, currency), col3, y + 34f, valuePaint)

            canvas.drawText("Monthly Budget", col1, y + 54f, labelPaint)
            canvas.drawText(CurrencyUtils.formatCurrency(settings.monthlyBudgetINR, currency), col1, y + 68f, valuePaint)

            canvas.drawText("Budget Usage", col2, y + 54f, labelPaint)
            canvas.drawText(String.format(Locale.US, "%.1f%%", kpi.budgetUsagePercent), col2, y + 68f, valuePaint)

            canvas.drawText("Savings Rate", col3, y + 54f, labelPaint)
            canvas.drawText(String.format(Locale.US, "%.1f%%", kpi.savingsRatePercent), col3, y + 68f, valuePaint)
            y += 96f

            // Category Breakdown
            if (categoryBreakdown.isNotEmpty()) {
                ensureSpace(44f)
                canvas.drawText("Category Spending Breakdown", margin, y, sectionPaint)
                y += 14f
                canvas.drawText("Category", margin + 4f, y, labelPaint)
                canvas.drawText("Spent", margin + 210f, y, labelPaint)
                canvas.drawText("Share", margin + 320f, y, labelPaint)
                canvas.drawText("Budget Limit", margin + 390f, y, labelPaint)
                canvas.drawText("Count", margin + 485f, y, labelPaint)
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
                y += 12f

                categoryBreakdown.forEachIndexed { idx, item ->
                    ensureSpace(18f)
                    if (idx % 2 == 1) {
                        canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 5f, rowAltPaint)
                    }
                    val limitText = budgetMap[item.category]?.let {
                        CurrencyUtils.formatCurrency(it.budgetINR, currency)
                    } ?: "-"
                    canvas.drawText(item.category.take(28), margin + 4f, y, bodyPaint)
                    canvas.drawText(CurrencyUtils.formatCurrency(item.totalINR, currency), margin + 210f, y, bodyPaint)
                    canvas.drawText(String.format(Locale.US, "%.1f%%", item.percentage), margin + 320f, y, bodyPaint)
                    canvas.drawText(limitText, margin + 390f, y, bodyPaint)
                    canvas.drawText("${item.count}", margin + 485f, y, bodyPaint)
                    y += 16f
                }
                y += 10f
            }

            // Savings Goals Summary
            if (savingsGoals.isNotEmpty()) {
                ensureSpace(42f)
                canvas.drawText("Savings Goals Snapshot", margin, y, sectionPaint)
                y += 14f
                savingsGoals.forEach { goal ->
                    ensureSpace(18f)
                    val pct = if (goal.targetINR > 0) (goal.savedINR / goal.targetINR * 100.0).coerceIn(0.0, 100.0) else 0.0
                    val line = "${goal.name.take(30)} — ${CurrencyUtils.formatCurrency(goal.savedINR, currency)} / ${CurrencyUtils.formatCurrency(goal.targetINR, currency)} (${String.format(Locale.US, "%.0f%%", pct)})"
                    canvas.drawText(line, margin + 4f, y, bodyPaint)
                    y += 15f
                }
                y += 10f
            }

            // Transactions Ledger
            ensureSpace(42f)
            canvas.drawText("Transactions (${monthTxs.size})", margin, y, sectionPaint)
            y += 14f
            canvas.drawText("Date", margin + 4f, y, labelPaint)
            canvas.drawText("Title", margin + 74f, y, labelPaint)
            canvas.drawText("Category", margin + 245f, y, labelPaint)
            canvas.drawText("Type", margin + 370f, y, labelPaint)
            canvas.drawText("Amount", margin + 430f, y, labelPaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
            y += 12f

            if (monthTxs.isEmpty()) {
                canvas.drawText("No transactions recorded for $monthKey.", margin + 4f, y, bodyPaint)
            } else {
                monthTxs.forEachIndexed { idx, tx ->
                    ensureSpace(18f)
                    if (idx % 2 == 1) {
                        canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 5f, rowAltPaint)
                    }
                    val sign = if (tx.type == "income") "+" else "-"
                    val amtText = "$sign${CurrencyUtils.formatCurrency(tx.amountINR, currency)}"
                    canvas.drawText(tx.date, margin + 4f, y, bodyPaint)
                    canvas.drawText(tx.title.take(26), margin + 74f, y, bodyPaint)
                    canvas.drawText(tx.category.take(18), margin + 245f, y, bodyPaint)
                    canvas.drawText(tx.type.replaceFirstChar { it.uppercase() }, margin + 370f, y, bodyPaint)
                    canvas.drawText(amtText, margin + 430f, y, bodyPaint)
                    y += 16f
                }
            }

            drawPageFooter()
            document.finishPage(currentPage)
            document.writeTo(outputStream)
            outputStream.flush()
            Result.success(
                PdfGenerationSummary(
                    pageCount = pageNumber,
                    transactionCount = monthTxs.size
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            document.close()
        }
    }
}

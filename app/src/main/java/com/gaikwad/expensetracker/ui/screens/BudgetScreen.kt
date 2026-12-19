package com.gaikwad.expensetracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.ui.components.CategoryBadge
import com.gaikwad.expensetracker.ui.components.DepositGoalDialog
import com.gaikwad.expensetracker.ui.components.FintechCard
import com.gaikwad.expensetracker.ui.components.ThemedPrimaryButton
import com.gaikwad.expensetracker.ui.components.ThemedProgressBar
import com.gaikwad.expensetracker.ui.components.themedOutlinedTextFieldColors
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations
import java.util.Locale

@Composable
fun BudgetScreen(
    categoryBudgets: List<CategoryBudgetEntity>,
    savingsGoals: List<SavingsGoalEntity>,
    transactions: List<TransactionEntity>,
    settings: AppSettingsEntity,
    selectedMonthKey: String,
    onSetMonthlyBudget: (Double) -> Unit,
    onSetCategoryBudget: (String, Double) -> Unit,
    onDeleteCategoryBudget: (String) -> Unit,
    onOpenAddGoal: () -> Unit,
    onEditGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddDepositToGoal: (String, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = AppTheme.tokens
    val currencyCode = settings.currency
    val currencySymbol = CurrencyUtils.CURRENCIES[currencyCode]?.symbol ?: "₹"
    val isPrivacy = settings.privacyMode

    fun formatEditableFromINR(amountINR: Double): String {
        val converted = CurrencyUtils.convertFromINR(amountINR, currencyCode)
        val decimals = CurrencyUtils.CURRENCIES[currencyCode]?.decimals ?: 0
        return if (decimals == 0 || converted % 1.0 == 0.0) {
            Math.round(converted).toString()
        } else {
            String.format(Locale.US, "%.2f", converted)
        }
    }

    var isEditOverallBudgetOpen by remember { mutableStateOf(false) }
    var editBudgetValueText by remember { mutableStateOf(formatEditableFromINR(settings.monthlyBudgetINR)) }
    var monthlyBudgetError by remember { mutableStateOf<String?>(null) }

    var editingCategoryBudget by remember { mutableStateOf<String?>(null) }
    var editCatBudgetText by remember { mutableStateOf("") }
    var catBudgetError by remember { mutableStateOf<String?>(null) }

    var depositingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }

    val kpi = remember(transactions, settings.monthlyBudgetINR, selectedMonthKey) {
        ExpenseCalculations.calculateKpiSummary(
            transactions = transactions,
            monthlyBudgetINR = settings.monthlyBudgetINR,
            selectedMonthKey = selectedMonthKey
        )
    }

    val recurringBills = remember(transactions, selectedMonthKey) {
        ExpenseCalculations.calculateRecurringBills(transactions, selectedMonthKey)
    }

    val spentByCategory = remember(transactions, selectedMonthKey) {
        val map = mutableMapOf<String, Double>()
        for (tx in transactions) {
            if (tx.date.startsWith(selectedMonthKey) && tx.type.equals("expense", ignoreCase = true)) {
                map[tx.category] = (map[tx.category] ?: 0.0) + tx.amountINR
            }
        }
        map
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        item {
            Text(
                text = "Budgets & Goals",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        item {
            FintechCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Monthly Spending Limit",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Total budget across all categories",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }

                    IconButton(
                        onClick = {
                            editBudgetValueText = formatEditableFromINR(settings.monthlyBudgetINR)
                            monthlyBudgetError = null
                            isEditOverallBudgetOpen = true
                        },
                        modifier = Modifier.testTag("edit_monthly_budget_btn")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit budget", tint = tokens.primary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = CurrencyUtils.formatCurrency(settings.monthlyBudgetINR, currencyCode, isPrivacy),
                        style = MaterialTheme.typography.displayMedium.copy(
                            color = tokens.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Text(
                        text = "Spent: ${CurrencyUtils.formatCurrency(kpi.expensesMonthINR, currencyCode, isPrivacy)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (kpi.budgetUsagePercent > 100) tokens.expense else tokens.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                ThemedProgressBar(
                    progress = (kpi.budgetUsagePercent / 100.0).toFloat(),
                    color = if (kpi.budgetUsagePercent > 100) tokens.expense else tokens.primary
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Quick Presets:",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15000.0, 25000.0, 35000.0, 50000.0).forEach { preset ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(tokens.chipShape)
                                .clickable { onSetMonthlyBudget(preset) }
                                .testTag("budget_preset_${preset.toInt()}"),
                            shape = tokens.chipShape,
                            color = if (settings.monthlyBudgetINR == preset) tokens.primary else tokens.surfaceVariant
                        ) {
                            val presetLabel = if (currencyCode == "INR") {
                                "₹${(preset / 1000).toInt()}k"
                            } else {
                                CurrencyUtils.formatCurrency(preset, currencyCode, isPrivacyMode = false)
                            }
                            Text(
                                text = presetLabel,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (settings.monthlyBudgetINR == preset) tokens.onPrimary else tokens.textSecondary,
                                    fontWeight = FontWeight.Bold
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Category Budgets",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        items(Categories.EXPENSE_ONLY, key = { it }) { cat ->
            val budgetObj = categoryBudgets.find { it.category == cat }
            val budgetAmount = budgetObj?.budgetINR ?: 0.0

            val spentInCat = spentByCategory[cat] ?: 0.0

            val usagePercent = if (budgetAmount > 0) (spentInCat / budgetAmount) * 100.0 else 0.0

            FintechCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryBadge(category = cat)
                        if (budgetAmount > 0 && usagePercent >= 100.0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = tokens.expense.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "Exceeded",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.expense, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (budgetAmount > 0) {
                                "${CurrencyUtils.formatCurrency(spentInCat, currencyCode, isPrivacy)} / ${CurrencyUtils.formatCurrency(budgetAmount, currencyCode, isPrivacy)}"
                            } else {
                                "Spent: ${CurrencyUtils.formatCurrency(spentInCat, currencyCode, isPrivacy)}"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        IconButton(
                            onClick = {
                                editingCategoryBudget = cat
                                editCatBudgetText = formatEditableFromINR(if (budgetAmount > 0) budgetAmount else 3000.0)
                                catBudgetError = null
                            },
                            modifier = Modifier.testTag("edit_cat_budget_$cat")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit $cat budget", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (budgetAmount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ThemedProgressBar(
                        progress = (usagePercent / 100.0).toFloat(),
                        color = if (usagePercent > 100) tokens.expense else if (usagePercent > 80) tokens.warning else Categories.getColor(cat),
                        height = 6.dp
                    )
                }
            }
        }

        item {
            Text(
                text = "Recurring Monthly Bills",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (recurringBills.isEmpty()) {
            item {
                FintechCard {
                    Text(
                        text = "No recurring bills set. Turn on 'Recurring Monthly' when adding rent, Wi-Fi, or subscriptions.",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                }
            }
        } else {
            items(recurringBills, key = { "${it.title}_${it.dayOfMonth}_${it.category}" }) { bill ->
                FintechCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (bill.isPaidThisMonth) tokens.income.copy(alpha = 0.2f)
                                        else tokens.warning.copy(alpha = 0.2f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (bill.isPaidThisMonth) Icons.Default.Check else Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = if (bill.isPaidThisMonth) tokens.income else tokens.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = bill.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Due around day ${bill.dayOfMonth} • ${bill.category}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = CurrencyUtils.formatCurrency(bill.amountINR, currencyCode, isPrivacy),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (bill.isPaidThisMonth) "Paid this month" else "Upcoming due",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (bill.isPaidThisMonth) tokens.income else tokens.warning,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Savings Goals",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                ThemedPrimaryButton(
                    onClick = onOpenAddGoal,
                    modifier = Modifier.testTag("add_savings_goal_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Goal", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (savingsGoals.isEmpty()) {
            item {
                FintechCard {
                    Text(
                        text = "No savings goals created yet. Set a target for an emergency fund, travel, or big purchase!",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
        } else {
            items(savingsGoals, key = { it.id }) { goal ->
                val progress = if (goal.targetINR > 0) (goal.savedINR / goal.targetINR).toFloat().coerceIn(0f, 1f) else 0f
                val goalColor = try { Color(android.graphics.Color.parseColor(goal.color)) } catch (_: Exception) { tokens.primary }

                FintechCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(goalColor.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Savings, contentDescription = null, tint = goalColor, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = goal.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${CurrencyUtils.formatCurrency(goal.savedINR, currencyCode, isPrivacy)} of ${CurrencyUtils.formatCurrency(goal.targetINR, currencyCode, isPrivacy)}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { depositingGoal = goal },
                                shape = tokens.buttonShape,
                                modifier = Modifier.testTag("deposit_goal_${goal.id}")
                            ) {
                                Text("+ Deposit", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            }
                            IconButton(onClick = { onEditGoal(goal) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit goal", modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete goal", tint = tokens.error, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ThemedProgressBar(progress = progress, color = goalColor)

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${"%.0f".format(progress * 100)}% achieved",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = goalColor)
                        )
                        val remaining = maxOf(0.0, goal.targetINR - goal.savedINR)
                        Text(
                            text = "Remaining: ${CurrencyUtils.formatCurrency(remaining, currencyCode, isPrivacy)}",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    if (isEditOverallBudgetOpen) {
        AlertDialog(
            onDismissRequest = { isEditOverallBudgetOpen = false },
            containerColor = tokens.dialogBackground,
            shape = tokens.dialogShape,
            title = { Text("Set Monthly Budget Limit", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Enter your planned monthly spending limit across all categories:")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editBudgetValueText,
                        onValueChange = {
                            editBudgetValueText = it
                            monthlyBudgetError = null
                        },
                        label = { Text("Budget ($currencyCode)") },
                        prefix = { Text("$currencySymbol ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = themedOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("monthly_budget_input"),
                        shape = tokens.textFieldShape,
                        singleLine = true
                    )
                    if (monthlyBudgetError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = monthlyBudgetError ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = tokens.error,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.testTag("monthly_budget_error")
                        )
                    }
                }
            },
            confirmButton = {
                ThemedPrimaryButton(
                    onClick = {
                        val displayAmount = editBudgetValueText.trim().toDoubleOrNull()
                        if (displayAmount == null || displayAmount <= 0.0) {
                            monthlyBudgetError = "Please enter a budget greater than 0."
                        } else {
                            val amountINR = CurrencyUtils.convertToINR(displayAmount, currencyCode)
                            onSetMonthlyBudget(amountINR)
                            isEditOverallBudgetOpen = false
                        }
                    },
                    modifier = Modifier.testTag("save_monthly_budget_btn")
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { isEditOverallBudgetOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (editingCategoryBudget != null) {
        val cat = editingCategoryBudget!!
        val existingBudget = categoryBudgets.find { it.category == cat }?.budgetINR ?: 0.0
        AlertDialog(
            onDismissRequest = { editingCategoryBudget = null },
            containerColor = tokens.dialogBackground,
            shape = tokens.dialogShape,
            title = { Text("Budget for $cat", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Set monthly spending limit for $cat:")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editCatBudgetText,
                        onValueChange = {
                            editCatBudgetText = it
                            catBudgetError = null
                        },
                        label = { Text("Limit ($currencyCode)") },
                        prefix = { Text("$currencySymbol ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = themedOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("cat_budget_input"),
                        shape = tokens.textFieldShape,
                        singleLine = true
                    )
                    if (catBudgetError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = catBudgetError ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = tokens.error,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.testTag("cat_budget_error")
                        )
                    }
                    if (existingBudget > 0.0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                onDeleteCategoryBudget(cat)
                                editingCategoryBudget = null
                            },
                            shape = tokens.buttonShape,
                            modifier = Modifier.fillMaxWidth().testTag("remove_cat_budget_btn")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = tokens.error, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove Limit", color = tokens.error, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                ThemedPrimaryButton(
                    onClick = {
                        val amtDisplay = editCatBudgetText.trim().toDoubleOrNull()
                        if (amtDisplay == null || amtDisplay <= 0.0) {
                            catBudgetError = "Please enter a valid limit greater than 0, or tap Remove Limit."
                        } else {
                            val amtINR = CurrencyUtils.convertToINR(amtDisplay, currencyCode)
                            onSetCategoryBudget(cat, amtINR)
                            editingCategoryBudget = null
                        }
                    },
                    modifier = Modifier.testTag("save_cat_budget_btn")
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCategoryBudget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val activeDepositGoal = depositingGoal
    if (activeDepositGoal != null) {
        DepositGoalDialog(
            goal = activeDepositGoal,
            currencyCode = currencyCode,
            onDismiss = { depositingGoal = null },
            onDeposit = { amt ->
                onAddDepositToGoal(activeDepositGoal.id, amt)
                depositingGoal = null
            }
        )
    }
}

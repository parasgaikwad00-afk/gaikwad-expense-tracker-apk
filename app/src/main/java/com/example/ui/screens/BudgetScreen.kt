package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.example.data.model.AppSettingsEntity
import com.example.data.model.Categories
import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TransactionEntity
import com.example.ui.components.CategoryBadge
import com.example.ui.components.DepositGoalDialog
import com.example.ui.components.FintechCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.WarningAmber
import com.example.util.CurrencyUtils
import com.example.util.ExpenseCalculations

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

    val kpi = ExpenseCalculations.calculateKpiSummary(
        transactions = transactions,
        monthlyBudgetINR = settings.monthlyBudgetINR,
        selectedMonthKey = selectedMonthKey
    )

    val recurringBills = ExpenseCalculations.calculateRecurringBills(transactions, selectedMonthKey)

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

        // Overall Monthly Budget Card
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
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Icon(Icons.Default.Edit, contentDescription = "Edit budget", tint = EmeraldPrimary)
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
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Text(
                        text = "Spent: ${CurrencyUtils.formatCurrency(kpi.expensesMonthINR, currencyCode, isPrivacy)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (kpi.budgetUsagePercent > 100) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { (kpi.budgetUsagePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (kpi.budgetUsagePercent > 100) ErrorRed else EmeraldPrimary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Quick presets
                Text(
                    text = "Quick Presets:",
                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSetMonthlyBudget(preset) }
                                .testTag("budget_preset_${preset.toInt()}"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (settings.monthlyBudgetINR == preset) EmeraldPrimary else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            val presetLabel = if (currencyCode == "INR") {
                                "₹${(preset / 1000).toInt()}k"
                            } else {
                                CurrencyUtils.formatCurrency(preset, currencyCode, isPrivacyMode = false)
                            }
                            Text(
                                text = presetLabel,
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (settings.monthlyBudgetINR == preset) LimeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                ),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Category Budgets Header
        item {
            Text(
                text = "Category Budgets",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        // Category Budgets list
        items(Categories.EXPENSE_ONLY) { cat ->
            val budgetObj = categoryBudgets.find { it.category == cat }
            val budgetAmount = budgetObj?.budgetINR ?: 0.0

            val spentInCat = transactions
                .filter { it.category == cat && it.date.startsWith(selectedMonthKey) && it.type.equals("expense", ignoreCase = true) }
                .sumOf { it.amountINR }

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
                                color = ErrorRed.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "Exceeded",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(color = ErrorRed, fontWeight = FontWeight.Bold)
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
                            modifier = Modifier.size(32.dp).testTag("edit_cat_budget_$cat")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit $cat budget", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (budgetAmount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (usagePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (usagePercent > 100) ErrorRed else if (usagePercent > 80) WarningAmber else Categories.getColor(cat),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        // Recurring Bills Section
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
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }
        } else {
            items(recurringBills) { bill ->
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
                                    .background(if (bill.isPaidThisMonth) MintSecondary.copy(alpha = 0.2f) else WarningAmber.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (bill.isPaidThisMonth) Icons.Default.Check else Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = if (bill.isPaidThisMonth) EmeraldPrimary else WarningAmber,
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
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    color = if (bill.isPaidThisMonth) EmeraldPrimary else WarningAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        // Savings Goals Section Header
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
                Button(
                    onClick = onOpenAddGoal,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_savings_goal_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Goal")
                }
            }
        }

        // Savings Goals list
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
                val goalColor = try { Color(android.graphics.Color.parseColor(goal.color)) } catch (_: Exception) { EmeraldPrimary }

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
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { depositingGoal = goal },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("deposit_goal_${goal.id}")
                            ) {
                                Text("+ Deposit", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            }
                            IconButton(onClick = { onEditGoal(goal) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = goalColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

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
                            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    // Edit Overall Budget Dialog
    if (isEditOverallBudgetOpen) {
        AlertDialog(
            onDismissRequest = { isEditOverallBudgetOpen = false },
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
                        modifier = Modifier.fillMaxWidth().testTag("monthly_budget_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    if (monthlyBudgetError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = monthlyBudgetError ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = ErrorRed,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.testTag("monthly_budget_error")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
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
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                    shape = RoundedCornerShape(12.dp),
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

    // Edit Category Budget Dialog
    if (editingCategoryBudget != null) {
        val cat = editingCategoryBudget!!
        val existingBudget = categoryBudgets.find { it.category == cat }?.budgetINR ?: 0.0
        AlertDialog(
            onDismissRequest = { editingCategoryBudget = null },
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
                        modifier = Modifier.fillMaxWidth().testTag("cat_budget_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    if (catBudgetError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = catBudgetError ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = ErrorRed,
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
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("remove_cat_budget_btn")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove Limit", color = ErrorRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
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
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                    shape = RoundedCornerShape(12.dp),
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

    // Deposit Goal Dialog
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

package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.data.model.Categories
import com.example.data.model.PaymentMethods
import com.example.data.model.TransactionEntity
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LimeAccent
import com.example.util.CurrencyUtils
import com.example.util.ExpenseCalculations
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AddEditTransactionDialog(
    transaction: TransactionEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        title: String,
        amountINR: Double,
        type: String,
        category: String,
        paymentMethod: String,
        date: String,
        recurringMonthly: Boolean,
        notes: String?,
        taxDeductible: Boolean,
        reimbursable: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf(transaction?.title ?: "") }
    var amountText by remember {
        mutableStateOf(
            if (transaction != null) {
                val converted = CurrencyUtils.convertFromINR(transaction.amountINR, currencyCode)
                if (converted % 1.0 == 0.0) converted.toInt().toString() else String.format(Locale.US, "%.2f", converted)
            } else ""
        )
    }
    var type by remember { mutableStateOf(transaction?.type ?: "expense") }
    var category by remember { mutableStateOf(transaction?.category ?: Categories.FOOD_DINING) }
    var paymentMethod by remember { mutableStateOf(transaction?.paymentMethod ?: PaymentMethods.UPI) }
    var date by remember { mutableStateOf(transaction?.date ?: ExpenseCalculations.getTodayISO()) }
    var recurringMonthly by remember { mutableStateOf(transaction?.recurringMonthly ?: false) }
    var taxDeductible by remember { mutableStateOf(transaction?.taxDeductible ?: false) }
    var reimbursable by remember { mutableStateOf(transaction?.reimbursable ?: false) }
    var notes by remember { mutableStateOf(transaction?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val currencySymbol = CurrencyUtils.CURRENCIES[currencyCode]?.symbol ?: "₹"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (transaction == null) "Add Transaction" else "Edit Transaction",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Type Switcher: Expense / Income
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            type = "expense"
                            if (category == Categories.INCOME_SALARY) category = Categories.FOOD_DINING
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "expense") ErrorRed else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "expense") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("type_expense_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Expense", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            type = "income"
                            category = Categories.INCOME_SALARY
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "income") EmeraldPrimary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "income") LimeAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("type_income_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Income", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Title
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = { Text("Title / Description") },
                    placeholder = { Text("e.g. Grocery restock, Dinner, Salary") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_title_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Amount
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        validationError = null
                    },
                    label = { Text("Amount ($currencySymbol)") },
                    placeholder = { Text("0.00") },
                    prefix = { Text("$currencySymbol ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_amount_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Category Selector
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                val availableCategories = if (type == "income") listOf(Categories.INCOME_SALARY) else Categories.EXPENSE_ONLY
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (cat in availableCategories) {
                        val isSelected = category == cat
                        val catColor = Categories.getColor(cat)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { category = cat }
                                .testTag("cat_chip_$cat"),
                            color = if (isSelected) catColor else catColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = cat,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) Color.White else catColor,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Payment Method Selector
                Text(
                    text = "Payment Method",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (pm in PaymentMethods.ALL) {
                        val isSelected = paymentMethod == pm
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { paymentMethod = pm }
                                .testTag("pm_chip_$pm"),
                            color = if (isSelected) EmeraldPrimary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = pm,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) LimeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Date
                OutlinedTextField(
                    value = date,
                    onValueChange = {
                        date = it
                        validationError = null
                    },
                    label = { Text("Date (YYYY-MM-DD)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_date_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Recurring Monthly Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Recurring Monthly", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text("Bill or subscription due every month", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                    }
                    Switch(
                        checked = recurringMonthly,
                        onCheckedChange = { recurringMonthly = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = LimeAccent, checkedTrackColor = EmeraldPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Tax Deductible Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tax Deductible", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Switch(
                        checked = taxDeductible,
                        onCheckedChange = { taxDeductible = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = LimeAccent, checkedTrackColor = EmeraldPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Reimbursable Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Reimbursable (Office / Client)", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Switch(
                        checked = reimbursable,
                        onCheckedChange = { reimbursable = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = LimeAccent, checkedTrackColor = EmeraldPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    placeholder = { Text("Add location, bill split info, etc.") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_notes_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = ErrorRed,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("tx_validation_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    val rawDisplayAmount = amountText.trim().toDoubleOrNull()
                    val trimmedDate = date.trim()
                    when {
                        trimmedTitle.isBlank() -> {
                            validationError = "Please enter a transaction title."
                        }
                        rawDisplayAmount == null || rawDisplayAmount <= 0.0 -> {
                            validationError = "Please enter a valid amount greater than 0."
                        }
                        !ExpenseCalculations.isValidIsoDate(trimmedDate) -> {
                            validationError = "Please enter a valid date in YYYY-MM-DD format."
                        }
                        else -> {
                            val inrAmount = CurrencyUtils.convertToINR(rawDisplayAmount, currencyCode)
                            if (inrAmount <= 0.0) {
                                validationError = "Amount is too small after conversion."
                            } else {
                                onSave(
                                    transaction?.id,
                                    trimmedTitle,
                                    inrAmount,
                                    type,
                                    category,
                                    paymentMethod,
                                    trimmedDate,
                                    recurringMonthly,
                                    notes.trim().ifBlank { null },
                                    taxDeductible,
                                    reimbursable
                                )
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("save_transaction_btn")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_transaction_btn")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SmartEntryDialog(
    onDismiss: () -> Unit,
    onParseAndAdd: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FlashOn, contentDescription = null, tint = LimeAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Smart Quick Entry", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column {
                Text(
                    text = "Type an expense or income in natural language:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Examples:\n• Dinner with team 1450 card\n• Chai and samosa 60 upi\n• Metro commute 40\n• Gym membership 1800",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        validationError = null
                    },
                    placeholder = { Text("e.g. Groceries 650 upi") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_entry_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                if (validationError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = ErrorRed,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("smart_entry_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = input.trim()
                    val numMatch = Regex("""\b\d+(?:\.\d+)?\b""").find(trimmed)
                    val amount = numMatch?.value?.toDoubleOrNull()
                    if (trimmed.isBlank() || amount == null || amount <= 0.0) {
                        validationError = "Please include a description and a valid amount greater than 0."
                    } else {
                        onParseAndAdd(trimmed)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("smart_entry_submit_btn")
            ) {
                Text("Add Entry", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun TransactionDetailDialog(
    transaction: TransactionEntity,
    currencyCode: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = transaction.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                val formattedAmount = CurrencyUtils.formatCurrency(transaction.amountINR, currencyCode)
                val isExpense = transaction.type.equals("expense", ignoreCase = true)

                Text(
                    text = "${if (isExpense) "-" else "+"}$formattedAmount",
                    style = MaterialTheme.typography.displayMedium.copy(
                        color = if (isExpense) ErrorRed else EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryBadge(category = transaction.category)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = transaction.paymentMethod,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text("Date: ${transaction.date}", style = MaterialTheme.typography.bodyMedium)

                val updatedAt = transaction.updatedAt
                if (updatedAt != null) {
                    val formattedUpdated = remember(updatedAt) {
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(updatedAt))
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Last edited: $formattedUpdated",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }

                if (transaction.recurringMonthly) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• Recurring Monthly Expense", style = MaterialTheme.typography.bodySmall.copy(color = LimeAccent))
                }
                if (transaction.taxDeductible) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• Tax Deductible Record", style = MaterialTheme.typography.bodySmall.copy(color = EmeraldPrimary))
                }
                if (transaction.reimbursable) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• Reimbursable Office Expense", style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF0EA5E9)))
                }

                if (!transaction.notes.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Notes:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = transaction.notes,
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("detail_edit_btn")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                Button(
                    onClick = onDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("detail_delete_btn")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete")
                }
            }
        }
    )
}

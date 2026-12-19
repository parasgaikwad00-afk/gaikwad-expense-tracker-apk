package com.gaikwad.expensetracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations
import java.util.Locale

@Composable
fun UpiConfirmationDialog(
    detection: UpiDetectionEntity,
    currencyCode: String,
    onDismissDialog: () -> Unit,
    onDismissDetection: (String) -> Unit,
    onConfirm: (
        detectionId: String,
        title: String,
        amountINR: Double,
        type: String,
        category: String,
        date: String,
        notes: String?
    ) -> Unit
) {
    val tokens = AppTheme.tokens
    var title by remember(detection.id) { mutableStateOf(detection.suggestedTitle) }
    var amountText by remember(detection.id, currencyCode) {
        val converted = CurrencyUtils.convertFromINR(detection.amountINR, currencyCode)
        mutableStateOf(
            if (converted % 1.0 == 0.0) {
                converted.toInt().toString()
            } else {
                String.format(Locale.US, "%.2f", converted)
            }
        )
    }
    var type by remember(detection.id) { mutableStateOf(detection.type) }
    var category by remember(detection.id) { mutableStateOf(detection.suggestedCategory) }
    var date by remember(detection.id) { mutableStateOf(detection.transactionDate) }
    var notes by remember(detection.id) { mutableStateOf("") }
    var validationError by remember(detection.id) { mutableStateOf<String?>(null) }

    val currencySymbol = CurrencyUtils.CURRENCIES[currencyCode]?.symbol ?: "₹"

    AlertDialog(
        onDismissRequest = onDismissDialog,
        containerColor = tokens.dialogBackground,
        shape = tokens.dialogShape,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = "Review Detected UPI Transaction",
                    tint = tokens.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Confirm UPI Transaction",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${detection.appName} • ${detection.transactionDate} ${detection.transactionTime}",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = tokens.chipShape,
                    color = tokens.primary.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (type == "income") "Sender: ${detection.counterparty}" else "Paid to: ${detection.counterparty}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = tokens.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            if (!detection.upiRefId.isNullOrBlank()) {
                                Text(
                                    text = "UPI Ref: ${detection.upiRefId}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                                    modifier = Modifier.testTag("upi_confirm_ref_badge")
                                )
                            } else {
                                Text(
                                    text = "Payment Method: UPI • Awaiting your confirmation",
                                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = tokens.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            type = "expense"
                            if (category == Categories.INCOME_SALARY) {
                                category = Categories.SHOPPING
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "expense") tokens.expense else tokens.surfaceVariant,
                            contentColor = if (type == "expense") tokens.onExpense else tokens.textSecondary
                        ),
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upi_confirm_type_expense_btn")
                    ) {
                        Text("Expense", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            type = "income"
                            category = Categories.INCOME_SALARY
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "income") tokens.income else tokens.surfaceVariant,
                            contentColor = if (type == "income") tokens.onIncome else tokens.textSecondary
                        ),
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upi_confirm_type_income_btn")
                    ) {
                        Text("Income", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = { Text("Transaction Title") },
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upi_confirm_title_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        validationError = null
                    },
                    label = { Text("Amount ($currencySymbol)") },
                    prefix = { Text("$currencySymbol ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upi_confirm_amount_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                val availableCategories = if (type == "income") {
                    listOf(Categories.INCOME_SALARY)
                } else {
                    Categories.EXPENSE_ONLY
                }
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
                                .minimumInteractiveComponentSize()
                                .clip(tokens.chipShape)
                                .clickable { category = cat }
                                .testTag("upi_confirm_cat_$cat"),
                            color = if (isSelected) catColor else catColor.copy(alpha = 0.14f),
                            shape = tokens.chipShape
                        ) {
                            Text(
                                text = cat,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) Color.White else catColor,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = date,
                    onValueChange = {
                        date = it
                        validationError = null
                    },
                    label = { Text("Date (YYYY-MM-DD)") },
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upi_confirm_date_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    placeholder = { Text("UPI Ref & app source saved automatically") },
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upi_confirm_notes_input"),
                    shape = tokens.textFieldShape
                )

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = tokens.error,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("upi_confirm_validation_error")
                    )
                }
            }
        },
        confirmButton = {
            ThemedPrimaryButton(
                onClick = {
                    val trimmedTitle = title.trim()
                    val displayAmount = amountText.trim().toDoubleOrNull()
                    val trimmedDate = date.trim()
                    when {
                        trimmedTitle.isBlank() -> {
                            validationError = "Please enter a transaction title."
                        }
                        displayAmount == null || displayAmount <= 0.0 -> {
                            validationError = "Please enter a valid amount greater than 0."
                        }
                        !ExpenseCalculations.isValidIsoDate(trimmedDate) -> {
                            validationError = "Please enter a valid date in YYYY-MM-DD format."
                        }
                        else -> {
                            val inrAmount = CurrencyUtils.convertToINR(displayAmount, currencyCode)
                            if (inrAmount <= 0.0) {
                                validationError = "Amount is too small after currency conversion."
                            } else {
                                onConfirm(
                                    detection.id,
                                    trimmedTitle,
                                    inrAmount,
                                    type,
                                    category,
                                    trimmedDate,
                                    notes.trim().ifBlank { null }
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("upi_confirm_save_btn")
            ) {
                Text("Confirm & Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onDismissDetection(detection.id) },
                    shape = tokens.buttonShape,
                    modifier = Modifier.testTag("upi_confirm_dismiss_detection_btn")
                ) {
                    Text("Dismiss", color = tokens.error)
                }
                TextButton(
                    onClick = onDismissDialog,
                    modifier = Modifier.testTag("upi_confirm_cancel_btn")
                ) {
                    Text("Cancel")
                }
            }
        }
    )
}

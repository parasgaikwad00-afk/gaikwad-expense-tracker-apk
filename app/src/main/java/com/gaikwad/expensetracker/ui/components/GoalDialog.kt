package com.gaikwad.expensetracker.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import com.gaikwad.expensetracker.data.model.SavingsGoalEntity
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.CurrencyUtils
import java.util.Locale

private fun formatEditableAmount(amountINR: Double, currencyCode: String): String {
    val converted = CurrencyUtils.convertFromINR(amountINR, currencyCode)
    val decimals = CurrencyUtils.CURRENCIES[currencyCode]?.decimals ?: 0
    return if (decimals == 0 || converted % 1.0 == 0.0) {
        Math.round(converted).toString()
    } else {
        String.format(Locale.US, "%.2f", converted)
    }
}

@Composable
fun AddEditGoalDialog(
    goal: SavingsGoalEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (id: String?, name: String, target: Double, saved: Double, color: String) -> Unit
) {
    val tokens = AppTheme.tokens
    var name by remember { mutableStateOf(goal?.name ?: "") }
    var targetText by remember {
        mutableStateOf(if (goal != null) formatEditableAmount(goal.targetINR, currencyCode) else "")
    }
    var savedText by remember {
        mutableStateOf(if (goal != null) formatEditableAmount(goal.savedINR, currencyCode) else "0")
    }
    var selectedColor by remember { mutableStateOf(goal?.color ?: "#10B981") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val colors = listOf("#10B981", "#0EA5E9", "#8B5CF6", "#F59E0B", "#F43F5E", "#EC4899", "#14B8A6")
    val symbol = CurrencyUtils.CURRENCIES[currencyCode]?.symbol ?: "₹"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.dialogBackground,
        shape = tokens.dialogShape,
        title = {
            Text(
                text = if (goal == null) "Create Savings Goal" else "Edit Savings Goal",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        validationError = null
                    },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g. Vacation, Emergency Fund, Car") },
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("goal_name_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = targetText,
                    onValueChange = {
                        targetText = it
                        validationError = null
                    },
                    label = { Text("Target Amount ($symbol)") },
                    placeholder = { Text(formatEditableAmount(50000.0, currencyCode)) },
                    prefix = { Text("$symbol ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("goal_target_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = savedText,
                    onValueChange = {
                        savedText = it
                        validationError = null
                    },
                    label = { Text("Already Saved ($symbol)") },
                    placeholder = { Text("0") },
                    prefix = { Text("$symbol ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("goal_saved_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text("Accent Swatch", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (c in colors) {
                        val colorParsed = try { Color(android.graphics.Color.parseColor(c)) } catch (_: Exception) { tokens.primary }
                        val isSelected = selectedColor == c
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colorParsed)
                                .clickable { selectedColor = c }
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = tokens.error,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("goal_validation_error")
                    )
                }
            }
        },
        confirmButton = {
            ThemedPrimaryButton(
                onClick = {
                    val trimmedName = name.trim()
                    val targetDisplay = targetText.trim().toDoubleOrNull()
                    val savedDisplay = if (savedText.isBlank()) 0.0 else savedText.trim().toDoubleOrNull()
                    when {
                        trimmedName.isBlank() -> {
                            validationError = "Please enter a goal name."
                        }
                        targetDisplay == null || targetDisplay <= 0.0 -> {
                            validationError = "Please enter a target amount greater than 0."
                        }
                        savedDisplay == null || savedDisplay < 0.0 -> {
                            validationError = "Already saved amount must be 0 or greater."
                        }
                        else -> {
                            val targetINR = CurrencyUtils.convertToINR(targetDisplay, currencyCode)
                            val savedINR = CurrencyUtils.convertToINR(savedDisplay, currencyCode)
                            onSave(goal?.id, trimmedName, targetINR, savedINR, selectedColor)
                        }
                    }
                },
                modifier = Modifier.testTag("save_goal_btn")
            ) {
                Text("Save Goal", fontWeight = FontWeight.Bold)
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
fun DepositGoalDialog(
    goal: SavingsGoalEntity,
    currencyCode: String,
    onDismiss: () -> Unit,
    onDeposit: (Double) -> Unit
) {
    val tokens = AppTheme.tokens
    var depositAmountText by remember(currencyCode) {
        mutableStateOf(formatEditableAmount(1000.0, currencyCode))
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    val symbol = CurrencyUtils.CURRENCIES[currencyCode]?.symbol ?: "₹"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.dialogBackground,
        shape = tokens.dialogShape,
        title = {
            Text("Add Money to ${goal.name}", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Current progress: ${CurrencyUtils.formatCurrency(goal.savedINR, currencyCode)} / ${CurrencyUtils.formatCurrency(goal.targetINR, currencyCode)}")
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(500.0, 1000.0, 2500.0, 5000.0).forEach { presetINR ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(tokens.chipShape)
                                .clickable {
                                    depositAmountText = formatEditableAmount(presetINR, currencyCode)
                                    validationError = null
                                },
                            shape = tokens.chipShape,
                            color = tokens.surfaceVariant
                        ) {
                            Text(
                                text = "+${CurrencyUtils.formatCurrency(presetINR, currencyCode)}",
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = depositAmountText,
                    onValueChange = {
                        depositAmountText = it
                        validationError = null
                    },
                    label = { Text("Deposit Amount ($symbol)") },
                    prefix = { Text("$symbol ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("deposit_amount_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = tokens.error,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("deposit_validation_error")
                    )
                }
            }
        },
        confirmButton = {
            ThemedPrimaryButton(
                onClick = {
                    val displayAmount = depositAmountText.trim().toDoubleOrNull()
                    if (displayAmount == null || displayAmount <= 0.0) {
                        validationError = "Please enter a deposit amount greater than 0."
                    } else {
                        val amountINR = CurrencyUtils.convertToINR(displayAmount, currencyCode)
                        if (amountINR <= 0.0) {
                            validationError = "Deposit amount is too small."
                        } else {
                            onDeposit(amountINR)
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_deposit_btn")
            ) {
                Text("Deposit", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

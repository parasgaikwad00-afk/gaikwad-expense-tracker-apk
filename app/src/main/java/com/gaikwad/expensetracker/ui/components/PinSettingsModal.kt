package com.gaikwad.expensetracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.PinVerifyResult
import kotlinx.coroutines.delay

@Composable
fun PinSettingsModal(
    hasPin: Boolean,
    onDismiss: () -> Unit,
    onSetPin: (String) -> Unit,
    onRemovePin: () -> Unit
) {
    val tokens = AppTheme.tokens
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val transformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.dialogBackground,
        shape = tokens.dialogShape,
        title = {
            Text(
                text = if (hasPin) "Change or Remove PIN" else "Set 4-Digit Security PIN",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "A 4-digit PIN locks your expense records and protects sensitive balance figures from casual view.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                            pin = it
                            errorMessage = null
                        }
                    },
                    label = { Text("4-Digit PIN") },
                    placeholder = { Text("••••") },
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { showPin = !showPin }) {
                            Icon(
                                imageVector = if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPin) "Hide PIN" else "Show PIN"
                            )
                        }
                    },
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("pin_setup_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                            confirmPin = it
                            errorMessage = null
                        }
                    },
                    label = { Text("Confirm PIN") },
                    placeholder = { Text("••••") },
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("pin_confirm_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.error, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.testTag("pin_setup_error_text")
                    )
                }

                if (hasPin) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onRemovePin,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.error.copy(alpha = 0.15f),
                            contentColor = tokens.error
                        ),
                        shape = tokens.buttonShape,
                        modifier = Modifier.fillMaxWidth().testTag("remove_pin_btn")
                    ) {
                        Text("Remove PIN Protection", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            ThemedPrimaryButton(
                onClick = {
                    if (pin.length != 4) {
                        errorMessage = "PIN must be exactly 4 digits."
                    } else if (pin != confirmPin) {
                        errorMessage = "PINs do not match."
                    } else {
                        onSetPin(pin)
                    }
                },
                modifier = Modifier.testTag("save_pin_btn")
            ) {
                Text("Save PIN", fontWeight = FontWeight.Bold)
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
fun VerifyPinForBiometricDialog(
    lockoutUntilMillis: Long,
    onDismiss: () -> Unit,
    onVerifyPin: (String, (PinVerifyResult) -> Unit) -> Unit
) {
    val tokens = AppTheme.tokens
    var pin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    var remainingLockoutMillis by remember(lockoutUntilMillis) {
        mutableLongStateOf((lockoutUntilMillis - System.currentTimeMillis()).coerceAtLeast(0L))
    }

    LaunchedEffect(lockoutUntilMillis) {
        while (true) {
            val remaining = (lockoutUntilMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            remainingLockoutMillis = remaining
            if (remaining <= 0L) break
            delay(1000L)
        }
    }

    val isLockedOut = remainingLockoutMillis > 0L
    val lockoutSeconds = ((remainingLockoutMillis + 999L) / 1000L).coerceAtLeast(0L)
    val displayError = when {
        isLockedOut -> "Too many incorrect attempts. Try again in ${lockoutSeconds}s."
        errorMessage != null -> errorMessage
        else -> null
    }

    val transformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.dialogBackground,
        shape = tokens.dialogShape,
        title = {
            Text(
                text = "Verify 4-Digit PIN",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Enter your current 4-digit PIN before enabling biometric unlock.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (!isLockedOut && it.length <= 4 && it.all { c -> c.isDigit() }) {
                            pin = it
                            errorMessage = null
                        }
                    },
                    enabled = !isLockedOut && !isVerifying,
                    label = { Text("Current 4-Digit PIN") },
                    placeholder = { Text("••••") },
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { showPin = !showPin }) {
                            Icon(
                                imageVector = if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPin) "Hide PIN" else "Show PIN"
                            )
                        }
                    },
                    colors = themedOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_pin_biometric_input"),
                    shape = tokens.textFieldShape,
                    singleLine = true
                )

                if (displayError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = tokens.error,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("verify_pin_biometric_error")
                    )
                }
            }
        },
        confirmButton = {
            ThemedPrimaryButton(
                onClick = {
                    if (isLockedOut || isVerifying) return@ThemedPrimaryButton
                    if (pin.length != 4) {
                        errorMessage = "Enter your 4-digit PIN."
                        return@ThemedPrimaryButton
                    }
                    isVerifying = true
                    onVerifyPin(pin) { result ->
                        isVerifying = false
                        when (result) {
                            is PinVerifyResult.Success -> {
                                errorMessage = null
                            }
                            is PinVerifyResult.InvalidPin -> {
                                errorMessage = "Incorrect PIN. ${result.attemptsRemainingBeforeLockout} attempts remaining before temporary lock."
                                pin = ""
                            }
                            is PinVerifyResult.LockedOut -> {
                                remainingLockoutMillis = result.remainingMillis
                                pin = ""
                            }
                            is PinVerifyResult.NoPinConfigured -> {
                                errorMessage = "Set a 4-digit PIN first."
                            }
                        }
                    }
                },
                enabled = !isLockedOut && !isVerifying,
                modifier = Modifier.testTag("confirm_verify_pin_biometric_btn")
            ) {
                Text("Continue", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

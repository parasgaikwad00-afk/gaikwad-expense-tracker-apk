package com.gaikwad.expensetracker.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.PinVerifyResult
import kotlinx.coroutines.delay

@Composable
fun PinLockScreen(
    onVerifyPin: (String, (PinVerifyResult) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    lockoutUntilMillis: Long = 0L,
    failedAttempts: Int = 0,
    onForgotPinReset: () -> Unit = {},
    biometricEnabled: Boolean = false,
    biometricNotice: String? = null,
    onUnlockWithBiometric: (() -> Unit)? = null
) {
    val tokens = AppTheme.tokens
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isConfirmResetOpen by remember { mutableStateOf(false) }
    var hasAutoPromptedBiometric by remember { mutableStateOf(false) }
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
        failedAttempts > 0 -> "Failed attempts: $failedAttempts"
        else -> null
    }

    LaunchedEffect(biometricEnabled, isLockedOut, onUnlockWithBiometric) {
        if (biometricEnabled && !isLockedOut && !hasAutoPromptedBiometric && onUnlockWithBiometric != null) {
            hasAutoPromptedBiometric = true
            onUnlockWithBiometric()
        }
    }

    fun onKeyPress(digit: String) {
        if (isLockedOut) return
        if (enteredPin.length < 4) {
            val newPin = enteredPin + digit
            enteredPin = newPin
            errorMessage = null

            if (newPin.length == 4) {
                onVerifyPin(newPin) { result ->
                    when (result) {
                        is PinVerifyResult.Success,
                        is PinVerifyResult.NoPinConfigured -> {
                            errorMessage = null
                        }
                        is PinVerifyResult.InvalidPin -> {
                            errorMessage = "Incorrect PIN. ${result.attemptsRemainingBeforeLockout} attempts remaining before temporary lock."
                            enteredPin = ""
                        }
                        is PinVerifyResult.LockedOut -> {
                            remainingLockoutMillis = result.remainingMillis
                            errorMessage = "Too many incorrect attempts. Try again in ${((result.remainingMillis + 999L) / 1000L)}s."
                            enteredPin = ""
                        }
                    }
                }
            }
        }
    }

    fun onBackspace() {
        if (isLockedOut) return
        if (enteredPin.isNotEmpty()) {
            enteredPin = enteredPin.dropLast(1)
            errorMessage = null
        }
    }

    val bgBrush = Brush.verticalGradient(tokens.canvasGradientColors)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(tokens.primary)
                    .border(1.5.dp, tokens.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "App Locked",
                    tint = tokens.onPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Gaikwad Expense Tracker",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isLockedOut) "PIN entry temporarily locked" else "Enter your 4-digit PIN to unlock",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = tokens.textSecondary
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            // PIN Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 4) {
                    val isFilled = i < enteredPin.length
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (isFilled) tokens.primary else tokens.surfaceVariant)
                            .border(
                                width = 1.5.dp,
                                color = if (isFilled) tokens.primary else tokens.border,
                                shape = CircleShape
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Error / Biometric Notice display
            AnimatedVisibility(
                visible = displayError != null || !biometricNotice.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val msg = displayError ?: biometricNotice.orEmpty()
                val msgColor = if (displayError != null) tokens.error else tokens.warning
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = msgColor,
                        fontWeight = FontWeight.SemiBold
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .testTag(if (displayError != null) "pin_lock_error_text" else "pin_lock_biometric_notice")
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Numeric Keypad
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "DEL")
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(if (isLockedOut) 0.45f else 1f)
            ) {
                for (row in keys) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (key in row) {
                            if (key.isEmpty()) {
                                Spacer(modifier = Modifier.size(64.dp))
                            } else if (key == "DEL") {
                                Surface(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isLockedOut) { onBackspace() }
                                        .testTag("pin_keypad_delete"),
                                    shape = CircleShape,
                                    color = tokens.cardBackground,
                                    border = BorderStroke(1.dp, tokens.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "Backspace",
                                            tint = tokens.textPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isLockedOut) { onKeyPress(key) }
                                        .testTag("pin_keypad_$key"),
                                    shape = CircleShape,
                                    color = tokens.cardBackground,
                                    border = BorderStroke(1.dp, tokens.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                color = tokens.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 22.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (biometricEnabled && onUnlockWithBiometric != null && !isLockedOut) {
                ThemedPrimaryButton(
                    onClick = onUnlockWithBiometric,
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .testTag("biometric_unlock_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unlock with Biometrics", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            TextButton(
                onClick = { isConfirmResetOpen = true },
                modifier = Modifier.testTag("forgot_pin_btn")
            ) {
                Text(
                    text = "Forgot PIN? Reset App",
                    color = tokens.textSecondary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }

    if (isConfirmResetOpen) {
        AlertDialog(
            onDismissRequest = { isConfirmResetOpen = false },
            containerColor = tokens.dialogBackground,
            shape = tokens.dialogShape,
            title = { Text("Reset App & Remove PIN?", fontWeight = FontWeight.Bold) },
            text = {
                Text("To protect your privacy, resetting a forgotten PIN permanently deletes all local transactions, budgets, and savings goals.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        isConfirmResetOpen = false
                        onForgotPinReset()
                    },
                    colors = themedDangerButtonColors(),
                    shape = tokens.buttonShape,
                    modifier = Modifier.testTag("confirm_forgot_pin_reset_btn")
                ) {
                    Text("Reset & Wipe Data", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { isConfirmResetOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

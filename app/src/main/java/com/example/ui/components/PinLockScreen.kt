package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LimeAccent
import com.example.util.PinVerifyResult
import kotlinx.coroutines.delay

@Composable
fun PinLockScreen(
    onVerifyPin: (String, (PinVerifyResult) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    lockoutUntilMillis: Long = 0L,
    failedAttempts: Int = 0,
    onForgotPinReset: () -> Unit = {}
) {
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isConfirmResetOpen by remember { mutableStateOf(false) }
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EmeraldDark)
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
                    .background(EmeraldPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "App Locked",
                    tint = LimeAccent,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Gaikwad Expense Tracker",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isLockedOut) "PIN entry temporarily locked" else "Enter your 4-digit PIN to unlock",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White.copy(alpha = 0.7f)
                )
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
                            .background(if (isFilled) LimeAccent else Color.White.copy(alpha = 0.2f))
                            .border(
                                width = 1.5.dp,
                                color = if (isFilled) LimeAccent else Color.White.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Error display
            AnimatedVisibility(
                visible = displayError != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = displayError ?: "",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = ErrorRed,
                        fontWeight = FontWeight.SemiBold
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .testTag("pin_lock_error_text")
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
                                    color = Color.White.copy(alpha = 0.12f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "Backspace",
                                            tint = Color.White,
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
                                    color = Color.White.copy(alpha = 0.12f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                color = Color.White,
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

            Spacer(modifier = Modifier.height(24.dp))

            TextButton(
                onClick = { isConfirmResetOpen = true },
                modifier = Modifier.testTag("forgot_pin_btn")
            ) {
                Text(
                    text = "Forgot PIN? Reset App",
                    color = Color.White.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }

    if (isConfirmResetOpen) {
        AlertDialog(
            onDismissRequest = { isConfirmResetOpen = false },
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
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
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

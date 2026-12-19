package com.gaikwad.expensetracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.sync.SyncPhase
import com.gaikwad.expensetracker.data.sync.SyncUiState
import com.gaikwad.expensetracker.ui.components.FintechCard
import com.gaikwad.expensetracker.ui.components.ThemedPrimaryButton
import com.gaikwad.expensetracker.ui.components.themedDangerButtonColors
import com.gaikwad.expensetracker.ui.components.themedSwitchColors
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.ui.theme.AppearanceMode
import com.gaikwad.expensetracker.util.BiometricCapability
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations
import com.gaikwad.expensetracker.util.FinancialBackupPayload
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AppSettingsEntity,
    syncState: SyncUiState,
    selectedMonthKey: String,
    pendingBackupPreview: FinancialBackupPayload?,
    isPortabilityBusy: Boolean,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onDismissSyncError: () -> Unit,
    onExportBackupJson: () -> Unit,
    onPickBackupJson: () -> Unit,
    onConfirmRestoreBackup: (Boolean) -> Unit,
    onCancelRestoreBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onExportMonthlyPdf: () -> Unit,
    onSetCurrency: (String) -> Unit,
    onTogglePrivacy: () -> Unit,
    onOpenPinSetup: () -> Unit,
    onLockApp: () -> Unit,
    onResetDemoData: () -> Unit,
    onClearAllData: () -> Unit,
    hasNotificationAccess: Boolean = false,
    pendingUpiCount: Int = 0,
    onToggleUpiDetection: (Boolean) -> Unit = {},
    onOpenUpiCenter: () -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit = {},
    onToggleBiometric: (Boolean) -> Unit = {},
    biometricCapability: BiometricCapability = BiometricCapability(),
    biometricNotice: String? = null,
    onOpenBiometricEnrollmentSettings: () -> Unit = {},
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    onOpenThemeStudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = AppTheme.tokens
    var currencyDropdownExpanded by remember { mutableStateOf(false) }
    var confirmResetOpen by remember { mutableStateOf(false) }
    var confirmClearOpen by remember { mutableStateOf(false) }
    var confirmSignOutOpen by remember { mutableStateOf(false) }

    val hasPin = !settings.pinHash.isNullOrBlank()
    val isSignedIn = !syncState.userUid.isNullOrBlank()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("settings_list"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        item {
            Text(
                text = "Settings & Personalization",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        // Theme Studio Entry Card
        item {
            FintechCard(
                modifier = Modifier.testTag("settings_theme_studio_card"),
                borderColor = tokens.primary.copy(alpha = 0.55f)
            ) {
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
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(tokens.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = tokens.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Theme Studio",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Active: ${tokens.themeName} (${appearanceMode.label})",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary),
                                modifier = Modifier.testTag("settings_active_theme_label")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(tokens.primary, tokens.secondary, tokens.income, tokens.expense).forEach { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Transform every screen with 10 complete visual design systems, live previews, typography pairings, and custom HEX themes.",
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                )

                Spacer(modifier = Modifier.height(12.dp))

                ThemedPrimaryButton(
                    onClick = onOpenThemeStudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_theme_studio_btn")
                ) {
                    Icon(Icons.Default.ColorLens, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Theme Studio", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Cloud Sync & Account Card
        item {
            FintechCard {
                val (badgeColor, badgeIcon, badgeLabel) = when (syncState.phase) {
                    SyncPhase.SIGNED_OUT -> Triple(tokens.textSecondary, Icons.Default.CloudOff, "Local Only")
                    SyncPhase.OFFLINE -> Triple(tokens.warning, Icons.Default.CloudOff, "Offline")
                    SyncPhase.SYNCING -> Triple(tokens.primary, Icons.Default.CloudSync, "Syncing...")
                    SyncPhase.SYNCED -> Triple(tokens.success, Icons.Default.CloudDone, "Synced")
                    SyncPhase.ERROR -> Triple(tokens.error, Icons.Default.ErrorOutline, "Sync Error")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(badgeIcon, contentDescription = null, tint = badgeColor)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Cloud Sync & Google Account",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (isSignedIn) {
                                    syncState.userEmail ?: syncState.userDisplayName ?: "Signed in with Google"
                                } else {
                                    "Offline-first Room database active"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                    }

                    Surface(
                        shape = tokens.chipShape,
                        color = badgeColor.copy(alpha = 0.14f),
                        modifier = Modifier.testTag("sync_status_badge")
                    ) {
                        Text(
                            text = badgeLabel,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = badgeColor,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val lastSyncStr = remember(syncState.lastSyncedAt) {
                    syncState.lastSyncedAt?.let { ts ->
                        val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                        "Last synced: ${fmt.format(Date(ts))}"
                    } ?: "Not synced yet"
                }

                Text(
                    text = buildString {
                        append(lastSyncStr)
                        if (syncState.pendingCount > 0) {
                            append(" • ${syncState.pendingCount} queued change(s)")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary),
                    modifier = Modifier.testTag("sync_queue_summary")
                )

                if (syncState.skippedCorruptCloudCount > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ignored ${syncState.skippedCorruptCloudCount} incomplete cloud record(s) to protect local data.",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.warning)
                    )
                }

                if (!syncState.lastError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = tokens.chipShape,
                        color = tokens.error.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, tokens.error.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_error_banner")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = syncState.lastError,
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.error)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = onSyncNow) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = onDismissSyncError) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (!isSignedIn) {
                    ThemedPrimaryButton(
                        onClick = onSignInWithGoogle,
                        enabled = !syncState.isAuthInProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_btn")
                    ) {
                        if (syncState.isAuthInProgress) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = tokens.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Signing in...")
                        } else {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign in with Google to Sync", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemedPrimaryButton(
                            onClick = onSyncNow,
                            enabled = syncState.phase != SyncPhase.SYNCING,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sync_now_btn")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (syncState.phase == SyncPhase.SYNCING) "Syncing" else "Sync Now")
                        }

                        OutlinedButton(
                            onClick = { confirmSignOutOpen = true },
                            shape = tokens.buttonShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("google_sign_out_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        // Smart UPI Auto-Detection Card
        item {
            FintechCard {
                val (upiTint, upiIcon, upiBadgeText) = when {
                    !hasNotificationAccess -> Triple(tokens.warning, Icons.Default.NotificationsOff, "Access Needed")
                    settings.upiDetectionEnabled -> Triple(tokens.success, Icons.Default.NotificationsActive, "Active")
                    else -> Triple(tokens.textSecondary, Icons.Default.NotificationsOff, "Paused")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(upiIcon, contentDescription = null, tint = tokens.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Smart UPI Auto-Detection",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (hasNotificationAccess) {
                                    "Notification access granted"
                                } else {
                                    "Notification access required"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (hasNotificationAccess) tokens.success else tokens.warning,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }

                    Switch(
                        checked = settings.upiDetectionEnabled,
                        onCheckedChange = onToggleUpiDetection,
                        colors = themedSwitchColors(),
                        modifier = Modifier.testTag("upi_settings_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = tokens.chipShape,
                        color = upiTint.copy(alpha = 0.14f),
                        modifier = Modifier.testTag("upi_settings_status_badge")
                    ) {
                        Text(
                            text = upiBadgeText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = upiTint,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    if (pendingUpiCount > 0) {
                        Text(
                            text = "$pendingUpiCount pending confirmation",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = tokens.primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemedPrimaryButton(
                        onClick = onOpenUpiCenter,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_upi_center_btn")
                    ) {
                        Text("Setup & History", fontWeight = FontWeight.Bold)
                    }

                    if (!hasNotificationAccess) {
                        OutlinedButton(
                            onClick = onOpenNotificationAccessSettings,
                            shape = tokens.buttonShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_grant_upi_access_btn")
                        ) {
                            Text("Grant Access")
                        }
                    }
                }
            }
        }

        // Biometric Authentication Card
        item {
            FintechCard {
                val (bioBadgeColor, bioBadgeLabel) = when {
                    settings.biometricEnabled && biometricCapability.isAvailable -> tokens.success to "Enabled"
                    !hasPin -> tokens.warning to "PIN Required"
                    biometricCapability.isAvailable -> tokens.primary to "Ready"
                    biometricCapability.canEnroll -> tokens.warning to "Not Enrolled"
                    else -> tokens.textSecondary to "Unavailable"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = tokens.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Biometric Authentication",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Enable biometric unlock",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                    }

                    Switch(
                        checked = settings.biometricEnabled,
                        onCheckedChange = onToggleBiometric,
                        colors = themedSwitchColors(),
                        modifier = Modifier.testTag("biometric_settings_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = tokens.chipShape,
                        color = bioBadgeColor.copy(alpha = 0.14f),
                        modifier = Modifier.testTag("biometric_status_badge")
                    ) {
                        Text(
                            text = bioBadgeLabel,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = bioBadgeColor,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Text(
                        text = if (biometricCapability.isAvailable) "Device ready" else "Setup needed",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tokens.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = biometricCapability.statusDescription,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (biometricCapability.isAvailable) tokens.success else tokens.warning,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.testTag("biometric_availability_text")
                )

                Spacer(modifier = Modifier.height(6.dp))

                val fingerprintLabel = when {
                    biometricCapability.hasFingerprint && biometricCapability.isAvailable -> "Enrolled / Ready"
                    biometricCapability.hasFingerprint && biometricCapability.canEnroll -> "Supported (Not enrolled)"
                    biometricCapability.hasFingerprint -> "Hardware present"
                    else -> "Not available"
                }
                val faceLabel = when {
                    biometricCapability.hasFace && biometricCapability.isAvailable -> "Enrolled / Ready"
                    biometricCapability.hasFace && biometricCapability.canEnroll -> "Supported (Not enrolled)"
                    biometricCapability.hasFace -> "Hardware present"
                    else -> "Not available"
                }

                Text(
                    text = "Fingerprint: $fingerprintLabel  •  Face: $faceLabel",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                    modifier = Modifier.testTag("biometric_methods_availability")
                )

                if (!biometricNotice.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = tokens.chipShape,
                        color = tokens.warning.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, tokens.warning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = biometricNotice,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.warning)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (!hasPin) {
                        "Set a 4-digit PIN first before enabling biometric unlock. Your 4-digit PIN remains required as fallback."
                    } else {
                        "Requires 4-digit PIN verification to enable. Uses Android BiometricPrompt for quick unlock (does not encrypt the database)."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                )

                if (!hasPin) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenPinSetup,
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("biometric_set_pin_first_btn")
                    ) {
                        Text("Set 4-Digit PIN First")
                    }
                } else if (biometricCapability.canEnroll) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenBiometricEnrollmentSettings,
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("biometric_enroll_settings_btn")
                    ) {
                        Text("Enroll Fingerprint / Face in Device Settings")
                    }
                }
            }
        }

        // Data Portability & Financial Statements Card
        item {
            FintechCard {
                Text(
                    text = "Data Portability & Statements",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Export full JSON backups (PIN excluded), CSV transaction spreadsheets, or formatted monthly PDF statements.",
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportBackupJson,
                        enabled = !isPortabilityBusy,
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_json_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("JSON Backup")
                    }

                    OutlinedButton(
                        onClick = onPickBackupJson,
                        enabled = !isPortabilityBusy,
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("restore_json_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore JSON")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportCsv,
                        enabled = !isPortabilityBusy,
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_csv_btn")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export CSV")
                    }

                    ThemedPrimaryButton(
                        onClick = onExportMonthlyPdf,
                        enabled = !isPortabilityBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_pdf_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF (${ExpenseCalculations.formatMonthLabel(selectedMonthKey)})", maxLines = 1)
                    }
                }
            }
        }

        // App Info Card
        item {
            FintechCard {
                Text(
                    text = settings.trackerName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = tokens.primary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Personal multi-currency cashflow tracker with offline-first storage, cloud sync, budget pacing, and privacy controls.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textSecondary)
                )
            }
        }

        // Currency Setting Card
        item {
            FintechCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CurrencyExchange, contentDescription = null, tint = tokens.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Display Currency",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Current: ${settings.currency} (${CurrencyUtils.CURRENCIES[settings.currency]?.symbol ?: ""})",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                    }

                    Box {
                        OutlinedButton(
                            onClick = { currencyDropdownExpanded = true },
                            shape = tokens.buttonShape,
                            modifier = Modifier.testTag("currency_picker_btn")
                        ) {
                            Text(
                                text = "${settings.currency} ▼",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        DropdownMenu(
                            expanded = currencyDropdownExpanded,
                            onDismissRequest = { currencyDropdownExpanded = false },
                            containerColor = tokens.dialogBackground
                        ) {
                            for (c in CurrencyUtils.ALL_CURRENCIES) {
                                DropdownMenuItem(
                                    text = { Text("${c.code} - ${c.name} (${c.symbol})") },
                                    onClick = {
                                        onSetCurrency(c.code)
                                        currencyDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Privacy Mode Card
        item {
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
                        Icon(
                            imageVector = if (settings.privacyMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = tokens.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Privacy Mode (Mask Balances)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Hide exact figures with '••••' on screens to prevent shoulder surfing",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                    }

                    Switch(
                        checked = settings.privacyMode,
                        onCheckedChange = { onTogglePrivacy() },
                        colors = themedSwitchColors(),
                        modifier = Modifier.testTag("privacy_mode_switch")
                    )
                }
            }
        }

        // Security PIN Card
        item {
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
                        Icon(Icons.Default.Security, contentDescription = null, tint = tokens.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "4-Digit PIN Security",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (hasPin) "PIN is active and protecting your app" else "No PIN set. Tap to secure app",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                    }

                    ThemedPrimaryButton(
                        onClick = onOpenPinSetup,
                        modifier = Modifier.testTag("open_pin_setup_btn")
                    ) {
                        Text(if (hasPin) "Manage" else "Set PIN", fontWeight = FontWeight.Bold)
                    }
                }

                if (hasPin) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onLockApp,
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_app_now_btn")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lock App Now")
                    }
                }
            }
        }

        // Data Management Card
        item {
            FintechCard {
                Text(
                    text = "Data Management",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Reset local tables back to default demo records, or wipe clean for a fresh start.",
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { confirmResetOpen = true },
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reset_demo_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset Demo")
                    }

                    Button(
                        onClick = { confirmClearOpen = true },
                        colors = themedDangerButtonColors(),
                        shape = tokens.buttonShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clear_all_btn")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Wipe All")
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    if (confirmSignOutOpen) {
        AlertDialog(
            onDismissRequest = { confirmSignOutOpen = false },
            containerColor = tokens.dialogBackground,
            shape = tokens.dialogShape,
            title = { Text("Sign Out of Google Sync?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    buildString {
                        append("Signing out disconnects cloud sync from this device. ")
                        append("All your local transactions, goals, budgets, and PIN lock remain safely intact.")
                        if (syncState.pendingCount > 0) {
                            append(" (${syncState.pendingCount} pending change(s) will remain queued until you sign back in.)")
                        }
                    }
                )
            },
            confirmButton = {
                ThemedPrimaryButton(
                    onClick = {
                        confirmSignOutOpen = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_btn")
                ) {
                    Text("Sign Out Safely", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOutOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (pendingBackupPreview != null) {
        AlertDialog(
            onDismissRequest = onCancelRestoreBackup,
            containerColor = tokens.dialogBackground,
            shape = tokens.dialogShape,
            title = { Text("Restore Financial Backup", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Found ${pendingBackupPreview.transactions.size} transactions, " +
                        "${pendingBackupPreview.savingsGoals.size} savings goals, " +
                        "${pendingBackupPreview.quickShortcuts.size} shortcuts, and " +
                        "${pendingBackupPreview.categoryBudgets.size} category budgets.\n\n" +
                        "Your existing device PIN security will be preserved. Choose how to apply this backup:"
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onConfirmRestoreBackup(false) },
                        shape = tokens.buttonShape,
                        modifier = Modifier.testTag("restore_merge_btn")
                    ) {
                        Text("Merge")
                    }
                    ThemedPrimaryButton(
                        onClick = { onConfirmRestoreBackup(true) },
                        modifier = Modifier.testTag("restore_replace_btn")
                    ) {
                        Text("Replace", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestoreBackup) {
                    Text("Cancel")
                }
            }
        )
    }

    if (confirmResetOpen) {
        AlertDialog(
            onDismissRequest = { confirmResetOpen = false },
            containerColor = tokens.dialogBackground,
            shape = tokens.dialogShape,
            title = { Text("Reset to Demo Data?", fontWeight = FontWeight.Bold) },
            text = { Text("This will restore the sample transactions, categories, budgets, and savings goals while keeping your PIN.") },
            confirmButton = {
                ThemedPrimaryButton(
                    onClick = {
                        onResetDemoData()
                        confirmResetOpen = false
                    }
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (confirmClearOpen) {
        AlertDialog(
            onDismissRequest = { confirmClearOpen = false },
            containerColor = tokens.dialogBackground,
            shape = tokens.dialogShape,
            title = { Text("Wipe All Data?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure? This will delete all transactions, goals, shortcuts, and category budgets.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        confirmClearOpen = false
                    },
                    colors = themedDangerButtonColors(),
                    shape = tokens.buttonShape
                ) {
                    Text("Wipe Clean", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

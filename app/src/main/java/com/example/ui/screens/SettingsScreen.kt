package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettingsEntity
import com.example.data.sync.SyncPhase
import com.example.data.sync.SyncUiState
import com.example.ui.components.FintechCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.CurrencyUtils
import com.example.util.ExpenseCalculations
import com.example.util.FinancialBackupPayload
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
    modifier: Modifier = Modifier
) {
    var currencyDropdownExpanded by remember { mutableStateOf(false) }
    var confirmResetOpen by remember { mutableStateOf(false) }
    var confirmClearOpen by remember { mutableStateOf(false) }
    var confirmSignOutOpen by remember { mutableStateOf(false) }

    val hasPin = !settings.pinHash.isNullOrBlank()
    val isSignedIn = !syncState.userUid.isNullOrBlank()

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
                text = "Settings & Cloud Sync",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        // Cloud Sync & Account Card
        item {
            FintechCard {
                val (badgeColor, badgeIcon, badgeLabel) = when (syncState.phase) {
                    SyncPhase.SIGNED_OUT -> Triple(MaterialTheme.colorScheme.onSurfaceVariant, Icons.Default.CloudOff, "Local Only")
                    SyncPhase.OFFLINE -> Triple(WarningAmber, Icons.Default.CloudOff, "Offline")
                    SyncPhase.SYNCING -> Triple(EmeraldPrimary, Icons.Default.CloudSync, "Syncing...")
                    SyncPhase.SYNCED -> Triple(SuccessGreen, Icons.Default.CloudDone, "Synced")
                    SyncPhase.ERROR -> Triple(ErrorRed, Icons.Default.ErrorOutline, "Sync Error")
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
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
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

                val lastSyncStr = syncState.lastSyncedAt?.let { ts ->
                    val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                    "Last synced: ${fmt.format(Date(ts))}"
                } ?: "Not synced yet"

                Text(
                    text = buildString {
                        append(lastSyncStr)
                        if (syncState.pendingCount > 0) {
                            append(" • ${syncState.pendingCount} queued change(s)")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.testTag("sync_queue_summary")
                )

                if (syncState.skippedCorruptCloudCount > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ignored ${syncState.skippedCorruptCloudCount} incomplete cloud record(s) to protect local data.",
                        style = MaterialTheme.typography.labelSmall.copy(color = WarningAmber)
                    )
                }

                if (!syncState.lastError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ErrorRed.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_error_banner")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = syncState.lastError,
                                style = MaterialTheme.typography.bodySmall.copy(color = ErrorRed)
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
                    Button(
                        onClick = onSignInWithGoogle,
                        enabled = !syncState.isAuthInProgress,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = LimeAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_btn")
                    ) {
                        if (syncState.isAuthInProgress) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = LimeAccent,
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
                        Button(
                            onClick = onSyncNow,
                            enabled = syncState.phase != SyncPhase.SYNCING,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = LimeAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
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
                            shape = RoundedCornerShape(12.dp),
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
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportBackupJson,
                        enabled = !isPortabilityBusy,
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_csv_btn")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export CSV")
                    }

                    Button(
                        onClick = onExportMonthlyPdf,
                        enabled = !isPortabilityBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = LimeAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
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
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Personal multi-currency cashflow tracker with offline-first storage, cloud sync, budget pacing, and privacy controls.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Icon(Icons.Default.CurrencyExchange, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Display Currency",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Current: ${settings.currency} (${CurrencyUtils.CURRENCIES[settings.currency]?.symbol ?: ""})",
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }

                    Box {
                        OutlinedButton(
                            onClick = { currencyDropdownExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("currency_picker_btn")
                        ) {
                            Text(
                                text = "${settings.currency} ▼",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        DropdownMenu(
                            expanded = currencyDropdownExpanded,
                            onDismissRequest = { currencyDropdownExpanded = false }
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
                            tint = EmeraldPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Privacy Mode (Mask Balances)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Hide exact figures with '••••' on screens to prevent shoulder surfing",
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }

                    Switch(
                        checked = settings.privacyMode,
                        onCheckedChange = { onTogglePrivacy() },
                        colors = SwitchDefaults.colors(checkedThumbColor = LimeAccent, checkedTrackColor = EmeraldPrimary),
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
                        Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "4-Digit PIN Security",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (hasPin) "PIN is active and protecting your app" else "No PIN set. Tap to secure app",
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }

                    Button(
                        onClick = onOpenPinSetup,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("open_pin_setup_btn")
                    ) {
                        Text(if (hasPin) "Manage" else "Set PIN")
                    }
                }

                if (hasPin) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onLockApp,
                        shape = RoundedCornerShape(12.dp),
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
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { confirmResetOpen = true },
                        shape = RoundedCornerShape(12.dp),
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
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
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

    // Confirm Sign Out Dialog
    if (confirmSignOutOpen) {
        AlertDialog(
            onDismissRequest = { confirmSignOutOpen = false },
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
                Button(
                    onClick = {
                        confirmSignOutOpen = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_sign_out_btn")
                ) {
                    Text("Sign Out Safely")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOutOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Restore Backup Preview Dialog
    if (pendingBackupPreview != null) {
        AlertDialog(
            onDismissRequest = onCancelRestoreBackup,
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
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("restore_merge_btn")
                    ) {
                        Text("Merge")
                    }
                    Button(
                        onClick = { onConfirmRestoreBackup(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("restore_replace_btn")
                    ) {
                        Text("Replace")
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

    // Confirm Reset Dialog
    if (confirmResetOpen) {
        AlertDialog(
            onDismissRequest = { confirmResetOpen = false },
            title = { Text("Reset to Demo Data?", fontWeight = FontWeight.Bold) },
            text = { Text("This will restore the sample transactions, categories, budgets, and savings goals while keeping your PIN.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetDemoData()
                        confirmResetOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Confirm Clear Dialog
    if (confirmClearOpen) {
        AlertDialog(
            onDismissRequest = { confirmClearOpen = false },
            title = { Text("Wipe All Data?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure? This will delete all transactions, goals, shortcuts, and category budgets.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        confirmClearOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Wipe Clean")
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

package com.gaikwad.expensetracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionStatus
import com.gaikwad.expensetracker.ui.components.CategoryBadge
import com.gaikwad.expensetracker.ui.components.EmeraldHeroCard
import com.gaikwad.expensetracker.ui.components.FintechCard
import com.gaikwad.expensetracker.ui.components.ThemedPrimaryButton
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.upi.UpiNotificationParser
import com.gaikwad.expensetracker.util.CurrencyUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpiDetectionScreen(
    settings: AppSettingsEntity,
    hasNotificationAccess: Boolean,
    pendingDetections: List<UpiDetectionEntity>,
    historyDetections: List<UpiDetectionEntity>,
    onBack: () -> Unit,
    onToggleUpiDetection: (Boolean) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onQuickConfirmDetection: (UpiDetectionEntity) -> Unit,
    onEditDetection: (UpiDetectionEntity) -> Unit,
    onDismissDetection: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = AppTheme.tokens
    val resolvedHistory = remember(historyDetections) {
        historyDetections.filter { it.status != UpiDetectionStatus.PENDING }
    }
    val (statusLabel, statusTint) = when {
        !hasNotificationAccess -> "Access Required" to tokens.warning
        settings.upiDetectionEnabled -> "Active" to tokens.heroAccent
        else -> "Paused" to tokens.heroTextSecondary
    }

    val supportedAppBadges = remember {
        UpiNotificationParser.SUPPORTED_APPS
            .map { it.shortBadge }
            .distinct()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("upi_screen_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = tokens.primary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Smart UPI Auto-Detection",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Review detected UPI payments before saving",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                }
            }
        }

        item {
            EmeraldHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(tokens.heroTileBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasNotificationAccess && settings.upiDetectionEnabled) {
                                    Icons.Default.NotificationsActive
                                } else {
                                    Icons.Default.NotificationsOff
                                },
                                contentDescription = null,
                                tint = tokens.heroAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "UPI Detection Status",
                                style = MaterialTheme.typography.labelMedium.copy(color = tokens.heroTextSecondary)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = statusTint,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                modifier = Modifier.testTag("upi_detection_status_badge")
                            )
                        }
                    }

                    Switch(
                        checked = settings.upiDetectionEnabled,
                        onCheckedChange = onToggleUpiDetection,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = tokens.primaryContainer,
                            checkedTrackColor = tokens.heroAccent,
                            uncheckedThumbColor = tokens.heroTextPrimary,
                            uncheckedTrackColor = tokens.heroTileBackground
                        ),
                        modifier = Modifier.testTag("upi_master_toggle_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = tokens.chipShape,
                        color = if (hasNotificationAccess) {
                            tokens.success.copy(alpha = 0.24f)
                        } else {
                            tokens.warning.copy(alpha = 0.26f)
                        },
                        modifier = Modifier.testTag("upi_permission_status_badge")
                    ) {
                        Text(
                            text = if (hasNotificationAccess) {
                                "Notification Access: Granted"
                            } else {
                                "Notification Access: Not Granted"
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = tokens.heroTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Surface(
                        shape = tokens.chipShape,
                        color = tokens.heroTileBackground
                    ) {
                        Text(
                            text = "${pendingDetections.size} pending review",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = tokens.heroAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onOpenNotificationAccessSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.heroAccent,
                        contentColor = com.gaikwad.expensetracker.ui.theme.ThemeContrastUtils.bestOnColor(tokens.heroAccent)
                    ),
                    shape = tokens.buttonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upi_grant_access_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SettingsApplications,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasNotificationAccess) {
                            "Manage Notification Access"
                        } else {
                            "Grant Notification Access"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            FintechCard(
                modifier = Modifier.testTag("upi_setup_guide_card"),
                backgroundColor = if (!hasNotificationAccess) {
                    tokens.warning.copy(alpha = 0.08f)
                } else {
                    tokens.cardBackground
                },
                borderColor = if (!hasNotificationAccess) {
                    tokens.warning.copy(alpha = 0.45f)
                } else {
                    tokens.border
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = if (!hasNotificationAccess) tokens.warning else tokens.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasNotificationAccess) {
                            "Privacy & Setup Overview"
                        } else {
                            "How to Enable Notification Access"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "1. Tap Grant Notification Access above to open Android's system settings.\n" +
                        "2. Select Smart UPI Payment Detector (Gaikwad Expense Tracker) and allow access.\n" +
                        "3. Toggle detection ON. Confirmed entries save offline-first and sync to Firebase.",
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textPrimary)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = tokens.chipShape,
                    color = tokens.primary.copy(alpha = 0.09f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Privacy Shield: OTPs, PINs, passwords, declined alerts, and personal messages are automatically ignored and never stored. Unconfirmed detections are never auto-saved.",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tokens.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        item {
            FintechCard(modifier = Modifier.testTag("upi_supported_apps_card")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = tokens.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Supported Payment Applications",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (badge in supportedAppBadges) {
                        Surface(
                            shape = tokens.chipShape,
                            color = tokens.primary.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = badge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = tokens.primary,
                                    fontWeight = FontWeight.SemiBold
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
                    text = "Detected Transactions (${pendingDetections.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (pendingDetections.isNotEmpty()) {
                    Text(
                        text = "Confirmation required",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tokens.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        if (pendingDetections.isEmpty()) {
            item {
                FintechCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = tokens.primary.copy(alpha = 0.55f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No pending UPI transactions",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "New payment notifications from Google Pay, PhonePe, Paytm, and other UPI apps will appear here for review.",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                }
            }
        } else {
            items(pendingDetections, key = { it.id }) { detection ->
                PendingUpiDetectionCard(
                    detection = detection,
                    currencyCode = settings.currency,
                    isPrivacyMode = settings.privacyMode,
                    onConfirm = { onQuickConfirmDetection(detection) },
                    onEdit = { onEditDetection(detection) },
                    onDismiss = { onDismissDetection(detection.id) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detection History (${resolvedHistory.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (resolvedHistory.isNotEmpty()) {
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("upi_clear_history_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear resolved UPI history",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear History")
                    }
                }
            }
        }

        if (resolvedHistory.isEmpty()) {
            item {
                FintechCard {
                    Text(
                        text = "Confirmed and dismissed UPI detections will be logged here for auditability.",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                }
            }
        } else {
            items(resolvedHistory, key = { "hist_${it.id}" }) { item ->
                UpiHistoryCard(
                    detection = item,
                    currencyCode = settings.currency,
                    isPrivacyMode = settings.privacyMode
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

@Composable
private fun PendingUpiDetectionCard(
    detection: UpiDetectionEntity,
    currencyCode: String,
    isPrivacyMode: Boolean,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = AppTheme.tokens
    val isExpense = detection.type.equals("expense", ignoreCase = true)
    val amountStr = CurrencyUtils.formatCurrency(detection.amountINR, currencyCode, isPrivacyMode)

    FintechCard(
        modifier = Modifier.testTag("upi_pending_card_${detection.id}"),
        borderColor = tokens.primary.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = tokens.chipShape,
                color = tokens.primary.copy(alpha = 0.12f)
            ) {
                Text(
                    text = "${detection.appName} • ${if (isExpense) "Debit" else "Credit"}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = tokens.primary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Text(
                text = "${detection.transactionDate} • ${detection.transactionTime}",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detection.suggestedTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(category = detection.suggestedCategory)
                    if (!detection.upiRefId.isNullOrBlank()) {
                        Text(
                            text = "Ref: ${detection.upiRefId}",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "${if (isExpense) "-" else "+"}$amountStr",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = if (isExpense) tokens.expense else tokens.income,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemedPrimaryButton(
                onClick = onConfirm,
                modifier = Modifier
                    .weight(1f)
                    .testTag("upi_pending_confirm_${detection.id}")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Confirm", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onEdit,
                shape = tokens.buttonShape,
                modifier = Modifier
                    .weight(1f)
                    .testTag("upi_pending_edit_${detection.id}")
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Edit")
            }

            OutlinedButton(
                onClick = onDismiss,
                shape = tokens.buttonShape,
                modifier = Modifier.testTag("upi_pending_dismiss_${detection.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss detected transaction",
                    tint = tokens.expense,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun UpiHistoryCard(
    detection: UpiDetectionEntity,
    currencyCode: String,
    isPrivacyMode: Boolean
) {
    val tokens = AppTheme.tokens
    val isConfirmed = detection.status == UpiDetectionStatus.CONFIRMED
    val isExpense = detection.type.equals("expense", ignoreCase = true)
    val badgeColor = if (isConfirmed) tokens.success else tokens.error
    val statusText = if (isConfirmed) "Confirmed" else "Dismissed"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upi_history_item_${detection.id}"),
        shape = tokens.cardShape,
        color = tokens.cardBackground,
        border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detection.suggestedTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("${detection.appName} • ${detection.transactionDate} ${detection.transactionTime}")
                        if (!detection.upiRefId.isNullOrBlank()) {
                            append(" • Ref ${detection.upiRefId}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary),
                    maxLines = 2
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isExpense) "-" else "+"}${CurrencyUtils.formatCurrency(detection.amountINR, currencyCode, isPrivacyMode)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (isExpense) tokens.expense else tokens.income
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = tokens.chipShape,
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = badgeColor,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

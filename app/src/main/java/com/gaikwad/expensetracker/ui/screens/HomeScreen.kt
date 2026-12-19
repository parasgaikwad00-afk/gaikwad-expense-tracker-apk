package com.gaikwad.expensetracker.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity
import com.gaikwad.expensetracker.ui.ScreenTab
import com.gaikwad.expensetracker.ui.components.CategoryBadge
import com.gaikwad.expensetracker.ui.components.EmeraldHeroCard
import com.gaikwad.expensetracker.ui.components.FintechCard
import com.gaikwad.expensetracker.ui.components.ThemedPrimaryButton
import com.gaikwad.expensetracker.ui.components.ThemedProgressBar
import com.gaikwad.expensetracker.ui.components.ThemedRowSurface
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations

@Composable
fun HomeScreen(
    transactions: List<TransactionEntity>,
    shortcuts: List<QuickShortcutEntity>,
    settings: AppSettingsEntity,
    selectedMonthKey: String,
    onShiftMonth: (Int) -> Unit,
    onNavigateTab: (ScreenTab) -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    onQuickAddShortcut: (QuickShortcutEntity) -> Unit,
    onOpenSmartAdd: () -> Unit,
    onOpenAddTransaction: () -> Unit,
    pendingUpiDetections: List<UpiDetectionEntity> = emptyList(),
    hasNotificationAccess: Boolean = false,
    onOpenUpiCenter: () -> Unit = {},
    onQuickConfirmUpi: (UpiDetectionEntity) -> Unit = {},
    onEditUpi: (UpiDetectionEntity) -> Unit = {},
    onDismissUpi: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = AppTheme.tokens
    val kpi = remember(transactions, settings.monthlyBudgetINR, selectedMonthKey) {
        ExpenseCalculations.calculateKpiSummary(
            transactions = transactions,
            monthlyBudgetINR = settings.monthlyBudgetINR,
            selectedMonthKey = selectedMonthKey
        )
    }
    val breakdown = remember(transactions, selectedMonthKey) {
        ExpenseCalculations.calculateCategoryBreakdown(transactions, selectedMonthKey)
    }
    val healthInsight = remember(kpi, breakdown, settings.currency) {
        ExpenseCalculations.calculateFinancialHealth(kpi, breakdown, settings.currency)
    }

    val monthLabel = remember(selectedMonthKey) {
        ExpenseCalculations.formatMonthLabel(selectedMonthKey)
    }
    val currencyCode = settings.currency
    val isPrivacy = settings.privacyMode

    val recentTransactions = remember(transactions) { transactions.take(6) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Urgent Pending UPI Confirmation Card at top of Home when detections await review
        val latestPending = pendingUpiDetections.firstOrNull()
        if (latestPending != null) {
            item(key = "home_upi_pending_banner") {
                val isExpense = latestPending.type.equals("expense", ignoreCase = true)
                FintechCard(
                    modifier = Modifier.testTag("home_upi_pending_card"),
                    borderColor = tokens.primary.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = tokens.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${pendingUpiDetections.size} UPI Payment(s) Detected",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.primary
                                )
                            )
                        }
                        TextButton(
                            onClick = onOpenUpiCenter,
                            modifier = Modifier.testTag("home_open_upi_hub_btn")
                        ) {
                            Text("Review All", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = latestPending.suggestedTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${latestPending.appName} • ${latestPending.transactionDate} ${latestPending.transactionTime}",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                        Text(
                            text = "${if (isExpense) "-" else "+"}${CurrencyUtils.formatCurrency(latestPending.amountINR, currencyCode, isPrivacy)}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = if (isExpense) tokens.expense else tokens.income,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemedPrimaryButton(
                            onClick = { onQuickConfirmUpi(latestPending) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_upi_confirm_btn")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Confirm", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onEditUpi(latestPending) },
                            shape = tokens.buttonShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_upi_edit_btn")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit")
                        }

                        OutlinedButton(
                            onClick = { onDismissUpi(latestPending.id) },
                            shape = tokens.buttonShape,
                            modifier = Modifier.testTag("home_upi_dismiss_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss detected UPI transaction",
                                tint = tokens.expense,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Themed Hero Balance Card
        item {
            EmeraldHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onShiftMonth(-1) },
                        modifier = Modifier.testTag("prev_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Month",
                            tint = tokens.heroAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = tokens.heroTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )

                    IconButton(
                        onClick = { onShiftMonth(1) },
                        modifier = Modifier.testTag("next_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Month",
                            tint = tokens.heroAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Net Cashflow",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = tokens.heroTextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                )

                Text(
                    text = CurrencyUtils.formatCurrency(kpi.netCashflowMonthINR, currencyCode, isPrivacy),
                    style = MaterialTheme.typography.displayLarge.copy(
                        color = tokens.heroAccent,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    ),
                    modifier = Modifier.testTag("net_balance_text")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Income tile
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = tokens.cardShape,
                        color = tokens.heroTileBackground
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(tokens.success.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = tokens.heroAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Income",
                                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.heroTextSecondary)
                                )
                                Text(
                                    text = CurrencyUtils.formatCurrency(kpi.incomeMonthINR, currencyCode, isPrivacy),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = tokens.heroTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    // Expense tile
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = tokens.cardShape,
                        color = tokens.heroTileBackground
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(tokens.expense.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = tokens.expense,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Spent",
                                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.heroTextSecondary)
                                )
                                Text(
                                    text = CurrencyUtils.formatCurrency(kpi.expensesMonthINR, currencyCode, isPrivacy),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = tokens.heroTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = tokens.chipShape,
                    color = tokens.heroTileBackground
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = tokens.heroAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Health Score: ${healthInsight.score}/100 • ${healthInsight.status}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = tokens.heroTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }

        // Smart UPI Auto-Detection Status Card
        if (pendingUpiDetections.isEmpty()) {
            item(key = "home_upi_status_banner") {
                FintechCard(modifier = Modifier.testTag("home_upi_status_card")) {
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
                                imageVector = if (hasNotificationAccess && settings.upiDetectionEnabled) {
                                    Icons.Default.NotificationsActive
                                } else {
                                    Icons.Default.NotificationsOff
                                },
                                contentDescription = null,
                                tint = if (hasNotificationAccess && settings.upiDetectionEnabled) tokens.primary else tokens.warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Smart UPI Auto-Detection",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = when {
                                        !hasNotificationAccess -> "Tap Setup to grant notification access"
                                        settings.upiDetectionEnabled -> "Listening for GPay, PhonePe, Paytm & UPI alerts"
                                        else -> "Paused • Enable anytime in UPI Hub"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = onOpenUpiCenter,
                            shape = tokens.buttonShape,
                            modifier = Modifier.testTag("home_open_upi_hub_btn")
                        ) {
                            Text(
                                text = if (hasNotificationAccess) "UPI Hub" else "Setup UPI",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Quick Shortcuts & Smart Entry
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick 1-Tap Add",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    TextButton(
                        onClick = onOpenSmartAdd,
                        modifier = Modifier.testTag("smart_entry_banner_btn")
                    ) {
                        Icon(Icons.Default.FlashOn, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Smart Entry", color = tokens.primary, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (sc in shortcuts) {
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(tokens.chipShape)
                                .clickable { onQuickAddShortcut(sc) }
                                .testTag("quick_shortcut_${sc.id}"),
                            color = tokens.cardBackground,
                            shape = tokens.chipShape,
                            border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sc.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = tokens.chipShape,
                                    color = tokens.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = CurrencyUtils.formatCurrency(sc.amountINR, currencyCode, isPrivacy),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = tokens.primary,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Monthly Budget Progress Card
        item {
            FintechCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Monthly Budget Limit",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${"%.0f".format(kpi.budgetUsagePercent)}% utilized of ${CurrencyUtils.formatCurrency(settings.monthlyBudgetINR, currencyCode, isPrivacy)}",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                    Text(
                        text = CurrencyUtils.formatCurrency(kpi.remainingBudgetINR, currencyCode, isPrivacy),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (kpi.remainingBudgetINR > 0) tokens.primary else tokens.expense
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                ThemedProgressBar(
                    progress = (kpi.budgetUsagePercent / 100.0).toFloat(),
                    color = if (kpi.budgetUsagePercent > 100) tokens.expense else tokens.primary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Safe daily spend: ${CurrencyUtils.formatCurrency(kpi.dailySafeSpendINR, currencyCode, isPrivacy)}/day",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = tokens.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "${ExpenseCalculations.getDaysRemainingInMonth(selectedMonthKey)} days left",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                    )
                }
            }
        }

        // Financial Insights Report Card
        item {
            FintechCard(
                backgroundColor = tokens.primaryContainer.copy(alpha = if (tokens.isDark) 0.45f else 0.55f),
                borderColor = tokens.primary.copy(alpha = 0.4f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(tokens.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = tokens.onPrimary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = healthInsight.headline,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = tokens.onPrimaryContainer
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = healthInsight.summary,
                    style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = tokens.chipShape,
                    color = tokens.cardBackground.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = "Tip: ${healthInsight.topRecommendation}",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = tokens.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        // Recent Transactions Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Transactions",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                TextButton(
                    onClick = { onNavigateTab(ScreenTab.TRANSACTIONS) },
                    modifier = Modifier.testTag("view_all_transactions_btn")
                ) {
                    Text("View All", color = tokens.primary, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (recentTransactions.isEmpty()) {
            item {
                FintechCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = tokens.textSecondary.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No transactions logged yet",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        ThemedPrimaryButton(onClick = onOpenAddTransaction) {
                            Text("Add First Transaction", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(recentTransactions, key = { it.id }) { tx ->
                val isExpense = tx.type.equals("expense", ignoreCase = true)
                ThemedRowSurface(
                    onClick = { onSelectTransaction(tx) },
                    modifier = Modifier.testTag("tx_item_${tx.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val catColor = Categories.getColor(tx.category)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(catColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(catColor)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = tx.date,
                                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                )
                                Text(
                                    text = " • ${tx.paymentMethod}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${if (isExpense) "-" else "+"}${CurrencyUtils.formatCurrency(tx.amountINR, currencyCode, isPrivacy)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = if (isExpense) tokens.expense else tokens.income,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            CategoryBadge(category = tx.category)
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

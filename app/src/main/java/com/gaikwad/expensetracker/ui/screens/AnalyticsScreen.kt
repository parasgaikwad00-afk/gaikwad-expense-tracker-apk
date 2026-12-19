package com.gaikwad.expensetracker.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import com.gaikwad.expensetracker.data.model.ChartTimeframe
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.ui.components.FintechCard
import com.gaikwad.expensetracker.ui.components.ThemedProgressBar
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations

@Composable
fun AnalyticsScreen(
    transactions: List<TransactionEntity>,
    categoryBudgets: List<CategoryBudgetEntity>,
    settings: AppSettingsEntity,
    selectedTimeframe: ChartTimeframe,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    modifier: Modifier = Modifier,
    selectedMonthKey: String = ExpenseCalculations.getCurrentMonthKey()
) {
    val tokens = AppTheme.tokens
    val currencyCode = settings.currency
    val isPrivacy = settings.privacyMode

    val filteredTransactions = remember(transactions, selectedTimeframe, selectedMonthKey) {
        ExpenseCalculations.filterTransactionsByTimeframe(
            transactions = transactions,
            timeframe = selectedTimeframe,
            selectedMonthKey = selectedMonthKey
        )
    }

    val breakdown = remember(filteredTransactions) {
        ExpenseCalculations.calculateCategoryBreakdown(
            transactions = filteredTransactions,
            monthKey = null
        )
    }

    val kpi = remember(transactions, selectedTimeframe, settings.monthlyBudgetINR, selectedMonthKey) {
        ExpenseCalculations.calculateTimeframeKpiSummary(
            transactions = transactions,
            timeframe = selectedTimeframe,
            monthlyBudgetINR = settings.monthlyBudgetINR,
            selectedMonthKey = selectedMonthKey
        )
    }

    val highestExpense = remember(filteredTransactions) {
        filteredTransactions
            .filter { it.type.equals("expense", ignoreCase = true) }
            .maxByOrNull { it.amountINR }
    }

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
                text = "Financial Analytics",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (tf in ChartTimeframe.entries) {
                    val isSelected = selectedTimeframe == tf
                    Button(
                        onClick = { onSelectTimeframe(tf) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("timeframe_${tf.name}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) tokens.primary else tokens.surfaceVariant,
                            contentColor = if (isSelected) tokens.onPrimary else tokens.textSecondary
                        ),
                        shape = tokens.buttonShape
                    ) {
                        Text(
                            text = tf.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FintechCard(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(tokens.secondary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Avg Expense",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = CurrencyUtils.formatCurrency(kpi.averageExpenseINR, currencyCode, isPrivacy),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                FintechCard(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(tokens.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Savings, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Savings Rate",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${"%.1f".format(kpi.savingsRatePercent)}%",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = tokens.income
                        )
                    )
                }
            }
        }

        if (highestExpense != null) {
            item {
                FintechCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Highest Single Expense",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = highestExpense.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${highestExpense.category} • ${highestExpense.date}",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                        Text(
                            text = "-${CurrencyUtils.formatCurrency(highestExpense.amountINR, currencyCode, isPrivacy)}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = tokens.expense
                            )
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Spending by Category",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (breakdown.isEmpty()) {
            item {
                FintechCard {
                    Text(
                        text = "No expenses recorded for this timeframe.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
        } else {
            items(breakdown, key = { it.category }) { item ->
                val catBudget = if (selectedTimeframe == ChartTimeframe.MONTH) {
                    categoryBudgets.find { it.category == item.category }?.budgetINR
                } else null

                FintechCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(item.color)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "(${item.count})",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (catBudget != null && catBudget > 0) {
                                    "${CurrencyUtils.formatCurrency(item.totalINR, currencyCode, isPrivacy)} / ${CurrencyUtils.formatCurrency(catBudget, currencyCode, isPrivacy)}"
                                } else {
                                    CurrencyUtils.formatCurrency(item.totalINR, currencyCode, isPrivacy)
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (catBudget != null && catBudget > 0 && item.totalINR > catBudget) tokens.expense else tokens.textPrimary
                                )
                            )
                            Text(
                                text = "${"%.1f".format(item.percentage)}% of spend",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ThemedProgressBar(
                        progress = (item.percentage / 100.0).toFloat(),
                        color = item.color
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

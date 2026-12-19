package com.gaikwad.expensetracker.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.ui.components.CategoryBadge
import com.gaikwad.expensetracker.ui.components.FintechCard
import com.gaikwad.expensetracker.ui.components.ThemedRowSurface
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun CalendarScreen(
    transactions: List<TransactionEntity>,
    settings: AppSettingsEntity,
    selectedMonthKey: String,
    onShiftMonth: (Int) -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = AppTheme.tokens
    var selectedDateISO by remember { mutableStateOf(ExpenseCalculations.getTodayISO()) }

    val currencyCode = settings.currency
    val isPrivacy = settings.privacyMode
    val monthLabel = remember(selectedMonthKey) { ExpenseCalculations.formatMonthLabel(selectedMonthKey) }
    val todayISO = remember { ExpenseCalculations.getTodayISO() }

    val (offset, maxDays) = remember(selectedMonthKey) {
        val cal = Calendar.getInstance()
        try {
            val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = sdf.parse(selectedMonthKey)
            if (date != null) cal.time = date
        } catch (_: Exception) {}
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val dayOffset = if (firstDayOfWeek == Calendar.SUNDAY) 6 else firstDayOfWeek - 2
        dayOffset to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    val expenseDatesInMonth = remember(transactions, selectedMonthKey) {
        val set = HashSet<String>()
        for (tx in transactions) {
            if (tx.date.startsWith(selectedMonthKey) && tx.type.equals("expense", ignoreCase = true)) {
                set.add(tx.date)
            }
        }
        set
    }

    val dayTransactions = remember(transactions, selectedDateISO) {
        transactions.filter { it.date == selectedDateISO }
    }
    val dayTotalExpense = remember(dayTransactions) {
        dayTransactions
            .filter { it.type.equals("expense", ignoreCase = true) }
            .sumOf { it.amountINR }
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
                text = "Spending Calendar",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        item {
            FintechCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onShiftMonth(-1) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous month", tint = tokens.primary)
                    }

                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    IconButton(onClick = { onShiftMonth(1) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next month", tint = tokens.primary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val weekDays = listOf("M", "T", "W", "T", "F", "S", "S")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (d in weekDays) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = d,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textSecondary
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val totalCells = ((offset + maxDays + 6) / 7) * 7
                val weeksCount = totalCells / 7

                for (w in 0 until weeksCount) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = w * 7 + col
                            val dayNum = cellIndex - offset + 1

                            if (dayNum in 1..maxDays) {
                                val dayPadded = String.format(Locale.getDefault(), "%02d", dayNum)
                                val thisCellISO = "$selectedMonthKey-$dayPadded"
                                val isSelected = selectedDateISO == thisCellISO
                                val isToday = thisCellISO == todayISO
                                val hasExpense = thisCellISO in expenseDatesInMonth

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> tokens.primary
                                                isToday -> tokens.primary.copy(alpha = 0.16f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(
                                            width = if (isToday && !isSelected) 1.5.dp else 0.dp,
                                            color = tokens.primary,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedDateISO = thisCellISO }
                                        .testTag("cal_day_$dayNum"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = when {
                                                    isSelected -> tokens.onPrimary
                                                    isToday -> tokens.primary
                                                    else -> tokens.textPrimary
                                                },
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 13.sp
                                            )
                                        )
                                        if (hasExpense) {
                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) tokens.onPrimary else tokens.expense)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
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
                Column {
                    Text(
                        text = "Transactions on $selectedDateISO",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${dayTransactions.size} records",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                }

                if (dayTotalExpense > 0) {
                    Text(
                        text = "-${CurrencyUtils.formatCurrency(dayTotalExpense, currencyCode, isPrivacy)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = tokens.expense
                        )
                    )
                }
            }
        }

        if (dayTransactions.isEmpty()) {
            item {
                FintechCard {
                    Text(
                        text = "No transactions logged on this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 14.dp)
                    )
                }
            }
        } else {
            items(dayTransactions, key = { it.id }) { tx ->
                val isExpense = tx.type.equals("expense", ignoreCase = true)
                ThemedRowSurface(onClick = { onSelectTransaction(tx) }) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(category = tx.category)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tx.paymentMethod,
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                        Text(
                            text = "${if (isExpense) "-" else "+"}${CurrencyUtils.formatCurrency(tx.amountINR, currencyCode, isPrivacy)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (isExpense) tokens.expense else tokens.income
                            )
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

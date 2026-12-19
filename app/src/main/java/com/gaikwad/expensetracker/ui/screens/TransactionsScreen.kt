package com.gaikwad.expensetracker.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.PaymentMethods
import com.gaikwad.expensetracker.data.model.SortOption
import com.gaikwad.expensetracker.data.model.TagFilter
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.model.TransactionFilterState
import com.gaikwad.expensetracker.ui.components.CategoryBadge
import com.gaikwad.expensetracker.ui.components.FintechCard
import com.gaikwad.expensetracker.ui.components.TagChip
import com.gaikwad.expensetracker.ui.components.ThemedPrimaryButton
import com.gaikwad.expensetracker.ui.components.ThemedRowSurface
import com.gaikwad.expensetracker.ui.components.themedOutlinedTextFieldColors
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.util.CurrencyUtils
import com.gaikwad.expensetracker.util.ExpenseCalculations

@Composable
fun TransactionsScreen(
    transactions: List<TransactionEntity>,
    filters: TransactionFilterState,
    currencyCode: String,
    isPrivacyMode: Boolean,
    onUpdateFilters: (TransactionFilterState) -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    onOpenAddTransaction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = AppTheme.tokens
    val filteredList = remember(transactions, filters) {
        ExpenseCalculations.filterAndSortTransactions(transactions, filters)
    }

    val (totalExpense, totalIncome) = remember(filteredList) {
        var exp = 0.0
        var inc = 0.0
        for (tx in filteredList) {
            if (tx.type.equals("expense", ignoreCase = true)) {
                exp += tx.amountINR
            } else {
                inc += tx.amountINR
            }
        }
        exp to inc
    }
    val allCategories = remember { listOf("All") + Categories.ALL }
    val allMethods = remember { listOf("All") + PaymentMethods.ALL }

    var sortDropdownExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transaction History",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )

                Box {
                    OutlinedButton(
                        onClick = { sortDropdownExpanded = true },
                        shape = tokens.buttonShape,
                        modifier = Modifier.testTag("sort_dropdown_btn")
                    ) {
                        Text(
                            text = filters.sortBy.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    DropdownMenu(
                        expanded = sortDropdownExpanded,
                        onDismissRequest = { sortDropdownExpanded = false },
                        containerColor = tokens.dialogBackground
                    ) {
                        for (opt in SortOption.entries) {
                            DropdownMenuItem(
                                text = { Text(opt.label) },
                                onClick = {
                                    onUpdateFilters(filters.copy(sortBy = opt))
                                    sortDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = filters.search,
                onValueChange = { onUpdateFilters(filters.copy(search = it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_transactions_input"),
                placeholder = { Text("Search by title, notes, or method...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = tokens.primary)
                },
                trailingIcon = {
                    if (filters.search.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFilters(filters.copy(search = "")) }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                colors = themedOutlinedTextFieldColors(),
                shape = tokens.textFieldShape,
                singleLine = true
            )
        }

        item {
            Column {
                Text(
                    text = "Category Filter",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = tokens.textSecondary)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (cat in allCategories) {
                        val isSelected = filters.category == cat
                        TagChip(
                            label = cat,
                            isSelected = isSelected,
                            onClick = { onUpdateFilters(filters.copy(category = cat)) },
                            testTag = "filter_category_$cat"
                        )
                    }
                }
            }
        }

        item {
            Column {
                Text(
                    text = "Payment Method",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = tokens.textSecondary)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (pm in allMethods) {
                        val isSelected = filters.paymentMethod == pm
                        TagChip(
                            label = pm,
                            isSelected = isSelected,
                            onClick = { onUpdateFilters(filters.copy(paymentMethod = pm)) },
                            testTag = "filter_pm_$pm"
                        )
                    }
                }
            }
        }

        item {
            Column {
                Text(
                    text = "Tag Filters",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = tokens.textSecondary)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (tagOpt in TagFilter.entries) {
                        val isSelected = filters.tagFilter == tagOpt
                        TagChip(
                            label = tagOpt.label,
                            isSelected = isSelected,
                            onClick = { onUpdateFilters(filters.copy(tagFilter = tagOpt)) },
                            testTag = "filter_tag_${tagOpt.name}"
                        )
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = tokens.chipShape,
                color = tokens.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredList.size} records found",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Exp: -${CurrencyUtils.formatCurrency(totalExpense, currencyCode, isPrivacyMode)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = tokens.expense,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        if (totalIncome > 0) {
                            Text(
                                text = "Inc: +${CurrencyUtils.formatCurrency(totalIncome, currencyCode, isPrivacyMode)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = tokens.income,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        if (filteredList.isEmpty()) {
            item {
                FintechCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = tokens.textSecondary.copy(alpha = 0.55f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No matching transactions",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Try adjusting your search or filters",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        ThemedPrimaryButton(onClick = onOpenAddTransaction) {
                            Text("Add New Record", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(filteredList, key = { it.id }) { tx ->
                val isExpense = tx.type.equals("expense", ignoreCase = true)
                ThemedRowSurface(
                    onClick = { onSelectTransaction(tx) },
                    modifier = Modifier.testTag("tx_row_${tx.id}")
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
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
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
                            if (tx.taxDeductible || tx.reimbursable || tx.recurringMonthly) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (tx.taxDeductible) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = tokens.primary.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "Tax Deductible",
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = tokens.primary,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                    if (tx.reimbursable) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = tokens.tertiary.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "Reimbursable",
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = tokens.tertiary,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${if (isExpense) "-" else "+"}${CurrencyUtils.formatCurrency(tx.amountINR, currencyCode, isPrivacyMode)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = if (isExpense) tokens.expense else tokens.income,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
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

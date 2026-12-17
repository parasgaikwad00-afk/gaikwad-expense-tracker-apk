package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Categories
import com.example.data.model.PaymentMethods
import com.example.data.model.SortOption
import com.example.data.model.TagFilter
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionFilterState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.FintechCard
import com.example.ui.components.TagChip
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LimeAccent
import com.example.util.CurrencyUtils
import com.example.util.ExpenseCalculations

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
    val filteredList = ExpenseCalculations.filterAndSortTransactions(transactions, filters)

    val totalExpense = filteredList
        .filter { it.type.equals("expense", ignoreCase = true) }
        .sumOf { it.amountINR }
    val totalIncome = filteredList
        .filter { it.type.equals("income", ignoreCase = true) }
        .sumOf { it.amountINR }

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

        // Header Title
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

                // Sort Button
                Box {
                    OutlinedButton(
                        onClick = { sortDropdownExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("sort_dropdown_btn")
                    ) {
                        Text(
                            text = filters.sortBy.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    DropdownMenu(
                        expanded = sortDropdownExpanded,
                        onDismissRequest = { sortDropdownExpanded = false }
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

        // Search Input
        item {
            OutlinedTextField(
                value = filters.search,
                onValueChange = { onUpdateFilters(filters.copy(search = it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_transactions_input"),
                placeholder = { Text("Search by title, notes, or method...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = EmeraldPrimary)
                },
                trailingIcon = {
                    if (filters.search.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFilters(filters.copy(search = "")) }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )
        }

        // Filter: Categories Row
        item {
            Column {
                Text(
                    text = "Category Filter",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allCategories = listOf("All") + Categories.ALL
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

        // Filter: Payment Methods Row
        item {
            Column {
                Text(
                    text = "Payment Method",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allMethods = listOf("All") + PaymentMethods.ALL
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

        // Filter: Special Tags Row
        item {
            Column {
                Text(
                    text = "Tag Filters",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        // Filtered Results Summary Bar
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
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
                                color = ErrorRed,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        if (totalIncome > 0) {
                            Text(
                                text = "Inc: +${CurrencyUtils.formatCurrency(totalIncome, currencyCode, isPrivacyMode)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        // Transactions List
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
                            Icons.Default.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No matching transactions",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Try adjusting your search or filters",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onOpenAddTransaction,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = LimeAccent),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Add New Record")
                        }
                    }
                }
            }
        } else {
            items(filteredList, key = { it.id }) { tx ->
                val isExpense = tx.type.equals("expense", ignoreCase = true)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectTransaction(tx) }
                        .testTag("tx_row_${tx.id}"),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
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
                                .background(catColor.copy(alpha = 0.15f)),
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
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = tx.date,
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                                Text(
                                    text = " • ${tx.paymentMethod}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                            if (tx.taxDeductible || tx.reimbursable || tx.recurringMonthly) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (tx.taxDeductible) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = EmeraldPrimary.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = "Tax Deductible",
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = EmeraldPrimary,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                    if (tx.reimbursable) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color(0xFF0EA5E9).copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = "Reimbursable",
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = Color(0xFF0EA5E9),
                                                    fontSize = 9.sp,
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
                                    color = if (isExpense) ErrorRed else EmeraldPrimary,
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

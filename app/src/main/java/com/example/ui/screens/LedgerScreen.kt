package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import com.example.data.model.FinancialTransaction
import com.example.data.model.TxSortOrder
import com.example.data.model.TxType
import com.example.domain.FinancialEngine
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SurfaceCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.FinanceDataBundle
import com.example.ui.viewmodel.LedgerFilterState
import com.example.ui.viewmodel.LedgerScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(
    bundle: FinanceDataBundle,
    filters: LedgerFilterState,
    onSearchChange: (String) -> Unit,
    onTypeFilterChange: (TxType?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onScopeChange: (LedgerScope) -> Unit,
    onDateRangeChange: (String, String) -> Unit,
    onSortChange: (TxSortOrder) -> Unit,
    onResetFilters: () -> Unit,
    onAddNew: () -> Unit,
    onEditTransaction: (FinancialTransaction) -> Unit,
    onDuplicateTransaction: (FinancialTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    val currency = bundle.profile.currency
    val accountNameMap = bundle.accounts.associate { it.id to it.name }

    var showSortMenu by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<FinancialTransaction?>(null) }
    var startInput by remember(filters.startDate) { mutableStateOf(filters.startDate) }
    var endInput by remember(filters.endDate) { mutableStateOf(filters.endDate) }

    val txs = bundle.filteredTransactions
    val hasActiveFilters = filters.query.isNotBlank() ||
        filters.typeFilter != null ||
        !filters.categoryFilter.isNullOrBlank() ||
        filters.scope != LedgerScope.SELECTED_MONTH

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search + Sort row
        item(key = "search_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = filters.query,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search title, category, notes...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    },
                    trailingIcon = {
                        if (filters.query.isNotBlank()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ledger_search_input")
                )

                Box {
                    OutlinedButton(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("ledger_sort_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(filters.sortOrder.label, style = MaterialTheme.typography.labelMedium)
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        TxSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.label) },
                                onClick = {
                                    onSortChange(order)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Scope & Type Chips
        item(key = "filter_chips") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LedgerScope.entries) { scope ->
                        FilterChip(
                            selected = filters.scope == scope,
                            onClick = { onScopeChange(scope) },
                            label = { Text(scope.label) }
                        )
                    }
                    if (!filters.categoryFilter.isNullOrBlank()) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { onCategoryFilterChange(null) },
                                label = { Text("Category: ${filters.categoryFilter}") },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove category filter", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filters.typeFilter == null,
                            onClick = { onTypeFilterChange(null) },
                            label = { Text("All Types") }
                        )
                    }
                    items(TxType.entries) { type ->
                        FilterChip(
                            selected = filters.typeFilter == type,
                            onClick = { onTypeFilterChange(if (filters.typeFilter == type) null else type) },
                            label = { Text(type.label) }
                        )
                    }
                }

                if (filters.scope == LedgerScope.CUSTOM_RANGE) {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = startInput,
                                onValueChange = {
                                    startInput = it
                                    if (FinancialEngine.isValidIsoDate(it) && FinancialEngine.isValidIsoDate(endInput)) {
                                        onDateRangeChange(it, endInput)
                                    }
                                },
                                label = { Text("From (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endInput,
                                onValueChange = {
                                    endInput = it
                                    if (FinancialEngine.isValidIsoDate(startInput) && FinancialEngine.isValidIsoDate(it)) {
                                        onDateRangeChange(startInput, it)
                                    }
                                },
                                label = { Text("To (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Result summary header
        item(key = "results_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${txs.size} transaction${if (txs.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = ext.textMuted
                    )
                    if (txs.isNotEmpty()) {
                        Text(
                            text = "Swipe right to edit · swipe left to delete",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted
                        )
                    }
                }
                if (hasActiveFilters) {
                    TextButton(onClick = onResetFilters) {
                        Text("Reset Filters")
                    }
                }
            }
        }

        if (txs.isEmpty()) {
            item(key = "empty_ledger") {
                EmptyStatePanel(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = if (hasActiveFilters) "No matching entries" else "No transactions yet",
                    description = if (hasActiveFilters) {
                        "Try broadening your search, date range, or category filter."
                    } else {
                        "Tap the + button to record expenses, income, refunds, or transfers."
                    },
                    primaryLabel = if (hasActiveFilters) "Reset Filters" else "Add Transaction",
                    onPrimaryClick = if (hasActiveFilters) onResetFilters else onAddNew
                )
            }
        } else {
            item(key = "ledger_card") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        txs.forEachIndexed { idx, tx ->
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    when (value) {
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            onEditTransaction(tx)
                                            false
                                        }
                                        SwipeToDismissBoxValue.EndToStart -> {
                                            pendingDelete = tx
                                            false
                                        }
                                        SwipeToDismissBoxValue.Settled -> false
                                    }
                                }
                            )
                            SwipeToDismissBox(
                                state = dismissState,
                                backgroundContent = {
                                    val dir = dismissState.dismissDirection
                                    val bgColor = when (dir) {
                                        SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                        SwipeToDismissBoxValue.EndToStart -> ext.expenseSoft
                                        else -> Color.Transparent
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(bgColor)
                                            .padding(horizontal = 20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = if (dir == SwipeToDismissBoxValue.EndToStart) {
                                            Arrangement.End
                                        } else {
                                            Arrangement.Start
                                        }
                                    ) {
                                        if (dir == SwipeToDismissBoxValue.StartToEnd) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit transaction",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Edit",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                                            Text(
                                                text = "Delete",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = ext.expense
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete transaction",
                                                tint = ext.expense,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface)
                                ) {
                                    TransactionRowItem(
                                        tx = tx,
                                        currency = currency,
                                        accountName = accountNameMap[tx.accountId] ?: "Account",
                                        toAccountName = accountNameMap[tx.toAccountId],
                                        onEdit = { onEditTransaction(tx) },
                                        onDuplicate = { onDuplicateTransaction(tx) },
                                        onDelete = { pendingDelete = tx },
                                        modifier = Modifier.testTag("tx_row_${tx.id}")
                                    )
                                }
                            }
                            if (idx < txs.lastIndex) {
                                HorizontalDivider(
                                    color = ext.border,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Transaction?") },
            text = {
                Text("Remove \"${tx.title}\" (${FinancialEngine.formatMinor(tx.amountMinor, currency)}) from your ledger? Balances and budgets will recalculate immediately.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        pendingDelete = null
                    }
                ) {
                    Text("Delete", color = ext.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

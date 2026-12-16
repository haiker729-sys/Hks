package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.constants.DefaultCategories
import com.example.core.l10n.AppStrings
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.IstDateUtils
import com.example.data.model.FinanceTransaction
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PaisaCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPaisaColors
import com.example.ui.theme.PaisaColors
import java.util.Date

private enum class TransactionSort {
    DATE_DESC,
    DATE_ASC,
    AMOUNT_DESC,
    AMOUNT_ASC
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryScreen(
    transactionsState: UiState<List<FinanceTransaction>>,
    currencyCode: String,
    strings: AppStrings,
    onAddClick: () -> Unit,
    onEditClick: (FinanceTransaction) -> Unit,
    onDeleteClick: (String) -> Unit
) {
    val extended = LocalPaisaColors.current
    val allTransactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var dateRange by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var sortOrder by remember { mutableStateOf(TransactionSort.DATE_DESC) }

    var showSortMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(typeFilter) {
        when (typeFilter) {
            TransactionType.INCOME -> DefaultCategories.incomeCategories
            TransactionType.EXPENSE -> DefaultCategories.expenseCategories
            null -> DefaultCategories.incomeCategories + DefaultCategories.expenseCategories
        }
    }

    val filtered = remember(allTransactions, searchQuery, typeFilter, selectedCategory, dateRange, sortOrder) {
        val q = searchQuery.trim().lowercase()
        allTransactions.filter { tx ->
            val matchesQuery = q.isEmpty() ||
                tx.category.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                (tx.paymentMethod?.lowercase()?.contains(q) == true)
            val matchesType = typeFilter == null || tx.transactionType == typeFilter
            val matchesCat = selectedCategory == null || tx.category == selectedCategory
            val matchesRange = dateRange == null || run {
                val ms = tx.displayDate.time
                ms in dateRange!!.first..(dateRange!!.second + 86_399_999L)
            }
            matchesQuery && matchesType && matchesCat && matchesRange
        }.let { list ->
            when (sortOrder) {
                TransactionSort.DATE_DESC -> list.sortedByDescending { it.displayDate.time }
                TransactionSort.DATE_ASC -> list.sortedBy { it.displayDate.time }
                TransactionSort.AMOUNT_DESC -> list.sortedByDescending { it.amount }
                TransactionSort.AMOUNT_ASC -> list.sortedBy { it.amount }
            }
        }
    }

    if (showDateRangePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = dateRange?.first,
            initialSelectedEndDateMillis = dateRange?.second
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = rangeState.selectedStartDateMillis
                        val e = rangeState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            dateRange = s to e
                        }
                        showDateRangePicker = false
                    }
                ) {
                    Text(strings.t("save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text(strings.t("cancel"))
                }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(440.dp))
        }
    }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete Transaction?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pendingDeleteId!!
                        pendingDeleteId = null
                        onDeleteClick(id)
                    }
                ) {
                    Text(strings.t("delete"), color = extended.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(strings.t("cancel"))
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = PaisaColors.PrimaryPurple,
                contentColor = Color.White,
                modifier = Modifier.testTag("history_add_fab")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = strings.t("quick_add_expense")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.t("nav_history"),
                    style = MaterialTheme.typography.headlineMedium
                )
                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier.testTag("history_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Sort transactions"
                        )
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.t("sort_date_desc")) },
                            onClick = {
                                sortOrder = TransactionSort.DATE_DESC
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.t("sort_date_asc")) },
                            onClick = {
                                sortOrder = TransactionSort.DATE_ASC
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.t("sort_amount_desc")) },
                            onClick = {
                                sortOrder = TransactionSort.AMOUNT_DESC
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.t("sort_amount_asc")) },
                            onClick = {
                                sortOrder = TransactionSort.AMOUNT_ASC
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.t("search_transactions")) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("history_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = typeFilter == null,
                    onClick = {
                        typeFilter = null
                        selectedCategory = null
                    },
                    label = { Text(strings.t("all")) }
                )
                FilterChip(
                    selected = typeFilter == TransactionType.INCOME,
                    onClick = {
                        typeFilter = TransactionType.INCOME
                        selectedCategory = null
                    },
                    label = { Text(strings.t("income")) }
                )
                FilterChip(
                    selected = typeFilter == TransactionType.EXPENSE,
                    onClick = {
                        typeFilter = TransactionType.EXPENSE
                        selectedCategory = null
                    },
                    label = { Text(strings.t("expense")) }
                )

                Box {
                    FilterChip(
                        selected = selectedCategory != null,
                        onClick = { showCategoryMenu = true },
                        label = {
                            Text(
                                selectedCategory?.let { strings.categoryLabel(it) }
                                    ?: strings.t("category")
                            )
                        }
                    )
                    DropdownMenu(
                        expanded = showCategoryMenu,
                        onDismissRequest = { showCategoryMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.t("all")) },
                            onClick = {
                                selectedCategory = null
                                showCategoryMenu = false
                            }
                        )
                        availableCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(strings.categoryLabel(cat)) },
                                onClick = {
                                    selectedCategory = cat
                                    showCategoryMenu = false
                                }
                            )
                        }
                    }
                }

                FilterChip(
                    selected = dateRange != null,
                    onClick = {
                        if (dateRange != null) {
                            dateRange = null
                        } else {
                            showDateRangePicker = true
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            if (dateRange != null) {
                                "${IstDateUtils.formatDate(Date(dateRange!!.first))} - ${IstDateUtils.formatDate(Date(dateRange!!.second))}"
                            } else {
                                strings.t("date")
                            }
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    title = strings.t("no_transactions"),
                    subtitle = strings.t("add_first_tx")
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { tx ->
                        TransactionItemCard(
                            tx = tx,
                            currencyCode = currencyCode,
                            strings = strings,
                            onClick = { onEditClick(tx) },
                            onDeleteClick = { pendingDeleteId = tx.id }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionItemCard(
    tx: FinanceTransaction,
    currencyCode: String,
    strings: AppStrings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteClick: (() -> Unit)? = null
) {
    val extended = LocalPaisaColors.current
    val accent = if (tx.isIncome) extended.income else extended.expense
    val accentSoft = if (tx.isIncome) extended.incomeSoft else extended.expenseSoft
    val sign = if (tx.isIncome) "+" else "-"

    PaisaCard(
        onClick = onClick,
        padding = 14.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentSoft,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = DefaultCategories.iconForCategory(tx.category),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.categoryLabel(tx.category),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(IstDateUtils.formatDate(tx.displayDate))
                    if (!tx.paymentMethod.isNullOrBlank()) {
                        append(" • ${tx.paymentMethod}")
                    }
                    if (tx.notes.isNotBlank()) {
                        append(" • ${tx.notes}")
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$sign${CurrencyFormatter.format(tx.amount, currencyCode)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
            }

            if (onDeleteClick != null) {
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = strings.t("delete"),
                        tint = extended.textSecondary
                    )
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ExpenseCategory
import com.example.model.PaymentMethod
import com.example.model.TransactionRecord
import com.example.model.TransactionSource
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.formatInr
import com.example.model.formatShortDate
import com.example.model.monthStartMillis
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyWalletState
import com.example.ui.components.GlassCard
import com.example.ui.components.TrackStackTopBar
import com.example.ui.theme.LocalTrackStackColors
import com.example.viewmodel.DashboardSummary
import java.util.Calendar

private enum class DateRangeFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    WEEK("7 Days"),
    MONTH("This Month"),
}

@Composable
fun ExpensesScreen(
    state: UiState<DashboardSummary>,
    openAddImmediately: Boolean = false,
    initialEditorType: TransactionType = TransactionType.EXPENSE,
    onConsumeQuickAdd: () -> Unit = {},
    onSaveTransaction: (
        existingId: String?,
        type: TransactionType,
        amount: Double,
        category: String,
        paymentMethod: String,
        description: String,
        merchant: String,
        dateMillis: Long,
        essential: Boolean,
        source: TransactionSource,
    ) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedDateRange by remember { mutableStateOf(DateRangeFilter.MONTH) }
    var selectedTypeFilter by remember { mutableStateOf<TransactionType?>(null) }

    var showEditor by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionRecord?>(null) }
    var newTxType by remember { mutableStateOf(initialEditorType) }

    LaunchedEffect(openAddImmediately, initialEditorType) {
        if (openAddImmediately) {
            editingTx = null
            newTxType = initialEditorType
            showEditor = true
            onConsumeQuickAdd()
        }
    }

    Scaffold(
        topBar = {
            TrackStackTopBar(
                title = "Expenses & History",
                onBack = onBackHome,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTx = null
                    newTxType = TransactionType.EXPENSE
                    showEditor = true
                },
                modifier = Modifier.testTag("fab_add_expense"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        when (state) {
            is UiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            is UiState.Error -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) { Text(state.message, color = MaterialTheme.colorScheme.error) }

            is UiState.Success -> {
                val allTx = state.data.transactions
                val filtered = remember(allTx, searchQuery, selectedCategory, selectedDateRange, selectedTypeFilter) {
                    val now = System.currentTimeMillis()
                    val todayStart = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    val weekStart = now - 7L * 24L * 3600L * 1000L
                    val monthStart = monthStartMillis(now)

                    allTx.filter { tx ->
                        val matchesQuery = searchQuery.isBlank() ||
                            tx.description.contains(searchQuery, ignoreCase = true) ||
                            tx.merchant.contains(searchQuery, ignoreCase = true) ||
                            tx.category.contains(searchQuery, ignoreCase = true)
                        val matchesCat = selectedCategory == null || tx.category.equals(selectedCategory, ignoreCase = true)
                        val matchesType = selectedTypeFilter == null || tx.type == selectedTypeFilter!!.name
                        val matchesDate = when (selectedDateRange) {
                            DateRangeFilter.ALL -> true
                            DateRangeFilter.TODAY -> tx.dateMillis >= todayStart
                            DateRangeFilter.WEEK -> tx.dateMillis >= weekStart
                            DateRangeFilter.MONTH -> tx.dateMillis >= monthStart
                        }
                        matchesQuery && matchesCat && matchesType && matchesDate
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("expense_search_input"),
                                placeholder = { Text("Search food, merchant, notes...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                            )
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(DateRangeFilter.entries) { range ->
                                    FilterChip(
                                        selected = selectedDateRange == range,
                                        onClick = { selectedDateRange = range },
                                        label = { Text(range.label) },
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = selectedTypeFilter == TransactionType.EXPENSE,
                                        onClick = {
                                            selectedTypeFilter =
                                                if (selectedTypeFilter == TransactionType.EXPENSE) null else TransactionType.EXPENSE
                                        },
                                        label = { Text("Expenses Only") },
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = selectedTypeFilter == TransactionType.INCOME,
                                        onClick = {
                                            selectedTypeFilter =
                                                if (selectedTypeFilter == TransactionType.INCOME) null else TransactionType.INCOME
                                        },
                                        label = { Text("Pocket Money") },
                                    )
                                }
                            }
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { selectedCategory = null },
                                        label = { Text("All Categories") },
                                    )
                                }
                                items(ExpenseCategory.entries) { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat.label,
                                        onClick = {
                                            selectedCategory = if (selectedCategory == cat.label) null else cat.label
                                        },
                                        label = { Text(cat.label) },
                                    )
                                }
                            }
                        }

                        item {
                            val totalFilteredExpense = filtered.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${filtered.size} transactions",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Total Spent: ${formatInr(totalFilteredExpense)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = extra.accentCyan,
                                )
                            }
                        }

                        if (filtered.isEmpty()) {
                            item {
                                EmptyWalletState(
                                    title = "No matching transactions",
                                    subtitle = "Try clearing your filters or tap + to add a new expense or pocket money entry.",
                                    actionLabel = "Add Expense",
                                    onAction = {
                                        editingTx = null
                                        showEditor = true
                                    },
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { tx ->
                                val isIncome = tx.type == TransactionType.INCOME.name
                                GlassCard(
                                    contentPadding = 12.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CategoryIconBadge(tx.category)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tx.description.ifBlank { tx.merchant.ifBlank { tx.category } },
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${tx.category} • ${tx.paymentMethod} • ${tx.source}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = formatShortDate(tx.dateMillis) + if (tx.essential) " • Essential" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = (if (isIncome) "+" else "-") + formatInr(tx.amount),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isIncome) extra.positive else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Row {
                                                IconButton(
                                                    onClick = {
                                                        editingTx = tx
                                                        showEditor = true
                                                    },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Default.Edit,
                                                        contentDescription = "Edit transaction",
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { onDeleteTransaction(tx.id) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Delete transaction",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                }
            }
        }
    }

    if (showEditor) {
        TransactionEditorDialog(
            initial = editingTx,
            defaultType = newTxType,
            onDismiss = { showEditor = false },
            onConfirm = { type, amount, category, paymentMethod, description, merchant, essential ->
                onSaveTransaction(
                    editingTx?.id,
                    type,
                    amount,
                    category,
                    paymentMethod,
                    description,
                    merchant,
                    editingTx?.dateMillis ?: System.currentTimeMillis(),
                    essential,
                    editingTx?.let { TransactionSource.safeValueOf(it.source) } ?: TransactionSource.MANUAL,
                )
                showEditor = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionEditorDialog(
    initial: TransactionRecord?,
    defaultType: TransactionType = TransactionType.EXPENSE,
    onDismiss: () -> Unit,
    onConfirm: (
        type: TransactionType,
        amount: Double,
        category: String,
        paymentMethod: String,
        description: String,
        merchant: String,
        essential: Boolean,
    ) -> Unit,
) {
    var txType by remember {
        mutableStateOf(
            initial?.let { TransactionType.safeValueOf(it.type) } ?: defaultType
        )
    }
    var amountText by remember { mutableStateOf(initial?.amount?.toInt()?.toString().orEmpty()) }
    var category by remember {
        mutableStateOf(
            initial?.category ?: if (txType == TransactionType.INCOME) "Pocket Money" else ExpenseCategory.FOOD.label
        )
    }
    var paymentMethod by remember { mutableStateOf(initial?.paymentMethod ?: PaymentMethod.UPI.label) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var merchant by remember { mutableStateOf(initial?.merchant.orEmpty()) }
    var essential by remember { mutableStateOf(initial?.essential ?: false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Add Transaction" else "Edit Transaction")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = txType == TransactionType.EXPENSE,
                        onClick = {
                            txType = TransactionType.EXPENSE
                            if (category == "Pocket Money") category = ExpenseCategory.FOOD.label
                        },
                        label = { Text("Expense") },
                    )
                    FilterChip(
                        selected = txType == TransactionType.INCOME,
                        onClick = {
                            txType = TransactionType.INCOME
                            category = "Pocket Money"
                            essential = false
                        },
                        label = { Text("Pocket Money") },
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input"),
                )

                if (txType == TransactionType.EXPENSE) {
                    Text("Category", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExpenseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat.label,
                                onClick = {
                                    category = cat.label
                                    essential = cat.essentialDefault
                                },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                }

                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method.label,
                            onClick = { paymentMethod = method.label },
                            label = { Text(method.label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_description_input"),
                )

                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text("Merchant (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (txType == TransactionType.EXPENSE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Essential Expense", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Education, medical, or hostel bills",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = essential, onCheckedChange = { essential = it })
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        errorMsg = "Please enter a valid amount greater than ₹0"
                        return@Button
                    }
                    onConfirm(txType, amt, category, paymentMethod, description, merchant, essential)
                },
                modifier = Modifier.testTag("tx_save_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

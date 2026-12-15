package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ExpenseCategory
import com.example.model.UiState
import com.example.model.currentMonthKey
import com.example.model.formatInr
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyWalletState
import com.example.ui.components.GlassCard
import com.example.ui.components.TrackStackTopBar
import com.example.ui.theme.LocalTrackStackColors
import com.example.viewmodel.DashboardSummary

@Composable
fun MonthlyBudgetScreen(
    state: UiState<DashboardSummary>,
    onSaveMonthlyBudget: (pocketMoney: Double, totalLimit: Double) -> Unit,
    onSaveCategoryBudget: (category: String, limitAmount: Double) -> Unit,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = { TrackStackTopBar(title = "Monthly Budget", onBack = onBackHome) },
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
                val summary = state.data
                val limit = summary.monthlyBudgetLimit
                val spent = summary.totalMonthExpenses
                val remaining = (limit - spent).coerceAtLeast(0.0)
                val exceeded = limit > 0 && spent > limit

                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = "Budget for ${currentMonthKey()}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = if (limit > 0) formatInr(limit) else "Not Set",
                                            style = MaterialTheme.typography.displayMedium,
                                        )
                                    }
                                    Button(
                                        onClick = { showBudgetDialog = true },
                                        modifier = Modifier.testTag("edit_monthly_budget_button"),
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Edit Budget")
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Pocket Money: ${formatInr(summary.totalPocketMoney)}", style = MaterialTheme.typography.bodyMedium)
                                    Text("Spent: ${formatInr(spent)}", style = MaterialTheme.typography.bodyMedium)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                val ratio = if (limit > 0) (spent / limit).toFloat().coerceIn(0f, 1f) else 0f
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    color = if (exceeded) extra.danger else extra.accentCyan,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                if (exceeded) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = extra.danger, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Budget exceeded by ${formatInr(spent - limit)}!",
                                            color = extra.danger,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                } else if (limit > 0) {
                                    Text(
                                        text = "Remaining: ${formatInr(remaining)} (${((1f - ratio) * 100).toInt()}% left)",
                                        color = extra.positive,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }

                        item {
                            Text("Category Budgets", style = MaterialTheme.typography.titleLarge)
                        }

                        items(ExpenseCategory.entries, key = { it.label }) { cat ->
                            val catLimit = summary.categoryBudgets.firstOrNull { it.category == cat.label }?.limitAmount ?: 0.0
                            val catSpent = summary.categorySpendMap[cat.label] ?: 0.0
                            val catExceeded = catLimit > 0 && catSpent > catLimit
                            val catRatio = if (catLimit > 0) (catSpent / catLimit).toFloat().coerceIn(0f, 1f) else 0f

                            GlassCard(
                                contentPadding = 14.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CategoryIconBadge(cat.label)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(cat.label, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = if (catLimit > 0) "${formatInr(catSpent)} / ${formatInr(catLimit)}" else "Spent ${formatInr(catSpent)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (catExceeded) extra.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (catLimit > 0) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            LinearProgressIndicator(
                                                progress = { catRatio },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(6.dp)),
                                                color = if (catExceeded) extra.danger else MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    OutlinedButton(onClick = { editingCategory = cat.label }) {
                                        Text(if (catLimit > 0) "Edit" else "Set")
                                    }
                                }
                            }
                        }
                    }
                }

                if (showBudgetDialog) {
                    var pocketText by remember {
                        mutableStateOf((summary.currentBudget?.pocketMoney ?: summary.totalPocketMoney).toInt().toString())
                    }
                    var limitText by remember {
                        mutableStateOf((summary.currentBudget?.totalLimit ?: 0.0).toInt().toString())
                    }
                    AlertDialog(
                        onDismissRequest = { showBudgetDialog = false },
                        title = { Text("Set Monthly Pocket Money & Budget") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = pocketText,
                                    onValueChange = { pocketText = it },
                                    label = { Text("Monthly Pocket Money (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("pocket_money_input"),
                                )
                                OutlinedTextField(
                                    value = limitText,
                                    onValueChange = { limitText = it },
                                    label = { Text("Monthly Spending Budget (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("monthly_limit_input"),
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val p = pocketText.toDoubleOrNull() ?: 0.0
                                    val l = limitText.toDoubleOrNull() ?: 0.0
                                    onSaveMonthlyBudget(p, l)
                                    showBudgetDialog = false
                                },
                                modifier = Modifier.testTag("save_monthly_budget_button"),
                            ) { Text("Save") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showBudgetDialog = false }) { Text("Cancel") }
                        },
                    )
                }

                if (editingCategory != null) {
                    val cat = editingCategory!!
                    val currentLim = summary.categoryBudgets.firstOrNull { it.category == cat }?.limitAmount ?: 0.0
                    var catText by remember { mutableStateOf(if (currentLim > 0) currentLim.toInt().toString() else "") }
                    AlertDialog(
                        onDismissRequest = { editingCategory = null },
                        title = { Text("$cat Monthly Limit") },
                        text = {
                            OutlinedTextField(
                                value = catText,
                                onValueChange = { catText = it },
                                label = { Text("Limit (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                onSaveCategoryBudget(cat, catText.toDoubleOrNull() ?: 0.0)
                                editingCategory = null
                            }) { Text("Save") }
                        },
                        dismissButton = {
                            TextButton(onClick = { editingCategory = null }) { Text("Cancel") }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun SmartAlertsScreen(
    state: UiState<DashboardSummary>,
    onMarkRead: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current

    Scaffold(
        topBar = { TrackStackTopBar(title = "Smart Spending Alerts", onBack = onBackHome) },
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
                val alerts = state.data.alerts
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = extra.accentCyan)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("Automatic Threshold Protection", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "TrackStack triggers one deduplicated alert per month when spending crosses 50%, 75%, 90%, or 100% of your budget.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        if (alerts.isEmpty()) {
                            item {
                                EmptyWalletState(
                                    title = "All clear — no alerts triggered",
                                    subtitle = "Set a monthly budget and TrackStack will warn you automatically before you overspend.",
                                )
                            }
                        } else {
                            items(alerts, key = { it.id }) { alert ->
                                val tint = when {
                                    alert.thresholdPercent >= 100 -> extra.danger
                                    alert.thresholdPercent >= 75 -> extra.warning
                                    else -> extra.accentCyan
                                }
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "${alert.thresholdPercent}%",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tint,
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(alert.title, style = MaterialTheme.typography.titleMedium)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = alert.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Period: ${alert.monthKey}" + if (alert.read) " • Read" else " • Unread",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (alert.read) MaterialTheme.colorScheme.onSurfaceVariant else tint,
                                            )
                                        }
                                        Row {
                                            if (!alert.read) {
                                                IconButton(onClick = { onMarkRead(alert.id) }) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = "Mark Read", tint = extra.positive)
                                                }
                                            }
                                            IconButton(onClick = { onDeleteAlert(alert.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete Alert", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

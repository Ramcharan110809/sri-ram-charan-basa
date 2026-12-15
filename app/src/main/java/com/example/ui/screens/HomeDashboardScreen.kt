package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.formatInr
import com.example.model.formatShortDate
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyWalletState
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientHeroCard
import com.example.ui.components.SparkLineCanvasChart
import com.example.ui.theme.LocalTrackStackColors
import com.example.viewmodel.DashboardSummary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    state: UiState<DashboardSummary>,
    darkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenQuickAddExpense: () -> Unit,
    onOpenQuickAddIncome: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSavings: () -> Unit,
    onOpenMoneyScore: () -> Unit,
    onOpenFuturePredictor: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onOpenNoSpend: () -> Unit,
    onOpenAiCoach: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val extra = LocalTrackStackColors.current

    when (state) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard {
                    Text("Unable to load dashboard", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        is UiState.Success -> {
            val summary = state.data
            val name = summary.profile?.displayName?.substringBefore(" ").orEmpty().ifBlank { "Student" }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome back, $name",
                                    style = MaterialTheme.typography.headlineMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Track Your Money. Control Your Future.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onToggleTheme(!darkTheme) },
                                    modifier = Modifier.testTag("dashboard_theme_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = "Toggle Dark or Light Mode",
                                    )
                                }
                                IconButton(
                                    onClick = onOpenAlerts,
                                    modifier = Modifier.testTag("dashboard_alerts_button"),
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (summary.unreadAlertCount > 0) {
                                                Badge { Text("${summary.unreadAlertCount}") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = "Smart Alerts",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Smart Alert Banner if unread alerts exist
                    if (summary.unreadAlertCount > 0) {
                        val topAlert = summary.alerts.firstOrNull { !it.read }
                        if (topAlert != null) {
                            item {
                                GlassCard(
                                    onClick = onOpenAlerts,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("smart_alert_banner"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(extra.warning.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsActive,
                                                contentDescription = null,
                                                tint = extra.warning,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = topAlert.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = extra.warning,
                                            )
                                            Text(
                                                text = topAlert.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Hero Balance Card
                    item {
                        GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "Available Balance",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = formatInr(summary.availableBalance),
                                        style = MaterialTheme.typography.displayLarge,
                                        color = Color.White,
                                    )
                                }
                                Surface(
                                    onClick = onOpenBudget,
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "Set Budget",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = "Pocket Money",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                    )
                                    Text(
                                        text = formatInr(summary.totalPocketMoney),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Spent This Month",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                    )
                                    Text(
                                        text = formatInr(summary.totalMonthExpenses),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            val budget = summary.monthlyBudgetLimit
                            val ratio = if (budget > 0) (summary.totalMonthExpenses / budget).toFloat().coerceIn(0f, 1f) else 0f
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (budget > 0) "Monthly Budget: ${formatInr(budget)}" else "No monthly budget set yet",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                )
                                if (budget > 0) {
                                    Text(
                                        text = "${((summary.totalMonthExpenses / budget) * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                color = if (budget > 0 && summary.totalMonthExpenses > budget) extra.danger else Color.White,
                                trackColor = Color.White.copy(alpha = 0.24f),
                            )
                        }
                    }

                    // Quick Action Buttons
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onOpenQuickAddIncome,
                                        modifier = Modifier.testTag("quick_add_income_button"),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text("+ Income")
                                    }
                                    Button(
                                        onClick = onOpenQuickAddExpense,
                                        modifier = Modifier.testTag("quick_add_expense_button"),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Expense")
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                maxItemsInEachRow = 4,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                QuickActionTile("Receipt", Icons.Default.CameraAlt, extra.accentViolet, "qa_receipt", onOpenReceiptScanner)
                                QuickActionTile("Predictor", Icons.AutoMirrored.Filled.TrendingUp, extra.accentCyan, "qa_predictor", onOpenFuturePredictor)
                                QuickActionTile("Budget", Icons.Default.AccountBalanceWallet, MaterialTheme.colorScheme.primary, "qa_budget", onOpenBudget)
                                QuickActionTile("Goals", Icons.Default.Savings, extra.positive, "qa_savings", onOpenSavings)
                                QuickActionTile("Challenges", Icons.Default.EmojiEvents, extra.warning, "qa_nospend", onOpenNoSpend)
                                QuickActionTile("Score", Icons.Default.Shield, extra.accentCyan, "qa_score", onOpenMoneyScore)
                                QuickActionTile("AI Coach", Icons.Default.AutoAwesome, extra.accentViolet, "qa_ai", onOpenAiCoach)
                                QuickActionTile("Reports", Icons.Default.Analytics, MaterialTheme.colorScheme.primary, "qa_analytics", onOpenAnalytics)
                            }
                        }
                    }

                    // Student Money Score & Savings Progress Row
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GlassCard(
                                onClick = onOpenMoneyScore,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_money_score_card"),
                            ) {
                                Text("Money Score", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${summary.scoreBreakdown.totalScore}/100",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = extra.accentCyan,
                                )
                                Text(
                                    text = summary.scoreBreakdown.tier,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            GlassCard(
                                onClick = onOpenSavings,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_savings_card"),
                            ) {
                                Text("Savings Progress", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = formatInr(summary.totalSavingsAccumulated),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = extra.positive,
                                )
                                Text(
                                    text = "${summary.savingsGoals.size} goals • ${summary.noSpendStreak}d streak",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }

                    // Future Balance Prediction + Spending Overview Sparkline
                    item {
                        GlassCard(
                            onClick = onOpenFuturePredictor,
                            modifier = Modifier.fillMaxWidth().testTag("dashboard_predictor_card"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = extra.accentCyan)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Future Balance Predictor", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    text = formatInr(summary.forecast.projectedEndOfMonthBalance),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (summary.forecast.projectedEndOfMonthBalance >= 0) extra.positive else extra.danger,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${summary.forecast.statusLabel} • Safe daily spend: ${formatInr(summary.forecast.safeDailyAllowance)}/day",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            SparkLineCanvasChart(
                                points = summary.forecast.trendPoints,
                                lineColor = extra.accentCyan,
                            )
                        }
                    }

                    // Recent Transactions
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Recent Transactions", style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = onOpenExpenses) {
                                Text("View All")
                            }
                        }
                    }

                    if (summary.transactions.isEmpty()) {
                        item {
                            EmptyWalletState(
                                title = "No transactions yet",
                                subtitle = "Add your first ₹ expense or income manually, or scan a receipt image.",
                                actionLabel = "Add First Expense",
                                onAction = onOpenQuickAddExpense,
                            )
                        }
                    } else {
                        items(summary.transactions.take(5), key = { it.id }) { tx ->
                            val isIncome = tx.type == TransactionType.INCOME.name
                            GlassCard(
                                onClick = onOpenExpenses,
                                contentPadding = 12.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CategoryIconBadge(category = tx.category)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.description.ifBlank { tx.merchant.ifBlank { tx.category } },
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${tx.category} • ${tx.paymentMethod} • ${formatShortDate(tx.dateMillis)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = (if (isIncome) "+" else "-") + formatInr(tx.amount),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isIncome) extra.positive else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    // Profile quick link footer
                    item {
                        GlassCard(
                            onClick = onOpenProfile,
                            contentPadding = 14.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = summary.profile?.collegeName?.takeIf { it.isNotBlank() }
                                        ?: "Complete your Student Profile & Settings",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text("Profile →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

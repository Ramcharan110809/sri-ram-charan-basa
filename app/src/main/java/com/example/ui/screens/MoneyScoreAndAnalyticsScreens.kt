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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.formatInr
import com.example.model.monthStartMillis
import com.example.ui.components.CategoryDonutCanvasChart
import com.example.ui.components.EmptyWalletState
import com.example.ui.components.GlassCard
import com.example.ui.components.MoneyScoreGauge
import com.example.ui.components.SparkLineCanvasChart
import com.example.ui.components.SpendingBarCanvasChart
import com.example.ui.components.TrackStackTopBar
import com.example.ui.theme.LocalTrackStackColors
import com.example.viewmodel.DashboardSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun MoneyScoreScreen(
    state: UiState<DashboardSummary>,
    onSaveScoreSnapshot: () -> Unit,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current

    Scaffold(
        topBar = { TrackStackTopBar(title = "Student Money Score", onBack = onBackHome) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        when (state) {
            is UiState.Loading -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(state.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val summary = state.data
                val score = summary.scoreBreakdown

                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    MoneyScoreGauge(score = score.totalScore, tier = score.tier)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = onSaveScoreSnapshot,
                                        modifier = Modifier.testTag("save_score_snapshot_button"),
                                    ) {
                                        Text("Save Score to History")
                                    }
                                }
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("How Your Score Is Calculated (100 pts)", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                ScorePillarRow("Budget Management", score.budgetScore, 30, extra.accentCyan)
                                ScorePillarRow("Spending Consistency", score.consistencyScore, 20, MaterialTheme.colorScheme.primary)
                                ScorePillarRow("Savings Progress", score.savingsScore, 20, extra.positive)
                                ScorePillarRow("Expense Tracking", score.trackingScore, 15, extra.accentViolet)
                                ScorePillarRow("No-Spend Participation", score.noSpendScore, 15, extra.warning)
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Personalized Suggestions", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))
                                score.suggestions.forEach { tip ->
                                    Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }
                        }

                        if (summary.moneyScores.isNotEmpty()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("Score History", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    SparkLineCanvasChart(
                                        points = summary.moneyScores.map { it.dateKey.takeLast(5) to it.score.toDouble() },
                                        lineColor = extra.positive,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorePillarRow(
    label: String,
    points: Int,
    maxPoints: Int,
    color: androidx.compose.ui.graphics.Color,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("$points / $maxPoints", style = MaterialTheme.typography.labelLarge, color = color)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (points.toFloat() / maxPoints.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(6.dp)),
            color = color,
        )
    }
}

private enum class AnalyticsRange(val label: String) {
    SEVEN_DAYS("7 Days"),
    THIRTY_DAYS("30 Days"),
    THIS_MONTH("This Month"),
    ALL_TIME("All Time"),
}

@Composable
fun AnalyticsScreen(
    state: UiState<DashboardSummary>,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current
    var selectedRange by remember { mutableStateOf(AnalyticsRange.THIS_MONTH) }

    Scaffold(
        topBar = { TrackStackTopBar(title = "Analytics & Reports", onBack = onBackHome) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        when (state) {
            is UiState.Loading -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(state.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val summary = state.data
                val now = System.currentTimeMillis()
                val minMillis = when (selectedRange) {
                    AnalyticsRange.SEVEN_DAYS -> now - 7L * 24L * 3600L * 1000L
                    AnalyticsRange.THIRTY_DAYS -> now - 30L * 24L * 3600L * 1000L
                    AnalyticsRange.THIS_MONTH -> monthStartMillis(now)
                    AnalyticsRange.ALL_TIME -> 0L
                }
                val rangedTx = summary.transactions.filter { it.dateMillis >= minMillis }
                val rangedExpenses = rangedTx.filter { it.type == TransactionType.EXPENSE.name }
                val rangedIncome = rangedTx.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount } +
                    (summary.currentBudget?.pocketMoney ?: summary.profile?.monthlyPocketMoney ?: 0.0)
                val totalExpense = rangedExpenses.sumOf { it.amount }

                val categoryEntries = rangedExpenses.groupBy { it.category }
                    .mapValues { (_, list) -> list.sumOf { it.amount } }
                    .entries.sortedByDescending { it.value }
                    .map { it.key to it.value }

                val dailyBars = remember(rangedExpenses) {
                    val fmt = SimpleDateFormat("dd", Locale.getDefault())
                    val cal = Calendar.getInstance()
                    (6 downTo 0).map { offset ->
                        cal.timeInMillis = now
                        cal.add(Calendar.DAY_OF_YEAR, -offset)
                        val dayLabel = fmt.format(Date(cal.timeInMillis))
                        val dayTotal = rangedExpenses.filter {
                            fmt.format(Date(it.dateMillis)) == dayLabel
                        }.sumOf { it.amount }
                        dayLabel to dayTotal
                    }
                }

                val monthlyBars = remember(summary.transactions) {
                    val fmt = SimpleDateFormat("MMM", Locale.getDefault())
                    summary.transactions
                        .filter { it.type == TransactionType.EXPENSE.name }
                        .groupBy { fmt.format(Date(it.dateMillis)) }
                        .entries
                        .take(5)
                        .map { it.key to it.value.sumOf { tx -> tx.amount } }
                }

                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnalyticsRange.entries) { range ->
                                    FilterChip(
                                        selected = selectedRange == range,
                                        onClick = { selectedRange = range },
                                        label = { Text(range.label) },
                                    )
                                }
                            }
                        }

                        if (rangedExpenses.isEmpty() && summary.transactions.isEmpty()) {
                            item {
                                EmptyWalletState(
                                    title = "No analytics data yet",
                                    subtitle = "Log expenses or pocket money to unlock spending charts, category insights, and balance forecasts.",
                                )
                            }
                        } else {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("Pocket Money vs Expenses", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text("Income / Pocket Money", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(formatInr(rangedIncome), style = MaterialTheme.typography.titleLarge, color = extra.positive)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Expenses (${selectedRange.label})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(formatInr(totalExpense), style = MaterialTheme.typography.titleLarge, color = extra.danger)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val ratio = if (rangedIncome > 0) (totalExpense / rangedIncome).toFloat().coerceIn(0f, 1f) else 0f
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(8.dp)),
                                        color = if (totalExpense > rangedIncome) extra.danger else extra.accentCyan,
                                    )
                                }
                            }

                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("Daily Spending (Last 7 Days)", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    SpendingBarCanvasChart(
                                        bars = dailyBars,
                                        barColor = extra.accentCyan,
                                        secondaryColor = extra.accentViolet,
                                    )
                                }
                            }

                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("Category Breakdown", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    CategoryDonutCanvasChart(entries = categoryEntries)
                                }
                            }

                            if (monthlyBars.isNotEmpty()) {
                                item {
                                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Text("Monthly Comparison", style = MaterialTheme.typography.titleMedium)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        SpendingBarCanvasChart(
                                            bars = monthlyBars,
                                            barColor = MaterialTheme.colorScheme.primary,
                                            secondaryColor = extra.accentViolet,
                                        )
                                    }
                                }
                            }

                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("Savings Progress & Balance Projection", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Saved ${formatInr(summary.totalSavingsAccumulated)} across ${summary.savingsGoals.size} goals • Projected month-end: ${formatInr(summary.forecast.projectedEndOfMonthBalance)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    SparkLineCanvasChart(
                                        points = summary.forecast.trendPoints,
                                        lineColor = extra.positive,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

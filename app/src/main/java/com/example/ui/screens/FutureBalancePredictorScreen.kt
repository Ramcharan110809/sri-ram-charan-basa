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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.UiState
import com.example.model.formatInr
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientHeroCard
import com.example.ui.components.SparkLineCanvasChart
import com.example.ui.components.TrackStackTopBar
import com.example.ui.theme.LocalTrackStackColors
import com.example.viewmodel.DashboardSummary
import kotlin.math.abs

@Composable
fun FutureBalancePredictorScreen(
    state: UiState<DashboardSummary>,
    onOpenBudget: () -> Unit,
    onOpenAiCoach: () -> Unit,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current

    Scaffold(
        topBar = { TrackStackTopBar(title = "Future Balance Predictor", onBack = onBackHome) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        when (state) {
            is UiState.Loading -> Box(
                Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            is UiState.Error -> Box(
                Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) { Text(state.message, color = MaterialTheme.colorScheme.error) }

            is UiState.Success -> {
                val summary = state.data
                val forecast = summary.forecast
                val defaultDaily = forecast.dailyAverageSpend.toFloat().coerceAtLeast(0f)
                var simulatedDailySpend by remember(defaultDaily) { mutableFloatStateOf(defaultDaily) }

                val maxSlider = maxOf(1500f, defaultDaily * 2.5f)
                val simulatedEndBalance = forecast.currentBalance - (simulatedDailySpend.toDouble() * forecast.daysRemaining)
                val simulatedPoints = remember(forecast.currentBalance, forecast.daysRemaining, simulatedDailySpend) {
                    val daily = simulatedDailySpend.toDouble()
                    listOf(
                        "Now" to forecast.currentBalance,
                        "+5d" to (forecast.currentBalance - daily * minOf(5, forecast.daysRemaining)),
                        "+10d" to (forecast.currentBalance - daily * minOf(10, forecast.daysRemaining)),
                        "+15d" to (forecast.currentBalance - daily * minOf(15, forecast.daysRemaining)),
                        "End" to simulatedEndBalance,
                    )
                }

                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = Color.White,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Projected Month-End Balance",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = formatInr(forecast.projectedEndOfMonthBalance),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${forecast.statusLabel} • ${forecast.daysRemaining} days left in month",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                GlassCard(modifier = Modifier.weight(1f)) {
                                    Text("Daily Burn Rate", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${formatInr(forecast.dailyAverageSpend)}/day",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = extra.warning,
                                    )
                                }
                                GlassCard(modifier = Modifier.weight(1f)) {
                                    Text("Safe Daily Limit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${formatInr(forecast.safeDailyAllowance)}/day",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = extra.positive,
                                    )
                                }
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Interactive Daily Spend Simulator", style = MaterialTheme.typography.titleMedium)
                                    TextButton(onClick = { simulatedDailySpend = defaultDaily }) {
                                        Text("Reset")
                                    }
                                }
                                Text(
                                    text = "Adjust your daily spending target to preview how your balance ends the month:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Simulated Daily Spend", style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        text = "${formatInr(simulatedDailySpend.toDouble())}/day",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = extra.accentCyan,
                                    )
                                }
                                Slider(
                                    value = simulatedDailySpend,
                                    onValueChange = { simulatedDailySpend = it },
                                    valueRange = 0f..maxSlider,
                                    modifier = Modifier.fillMaxWidth().testTag("predictor_daily_slider"),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Simulated End Balance", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = if (simulatedEndBalance >= 0) {
                                            formatInr(simulatedEndBalance)
                                        } else {
                                            "-${formatInr(abs(simulatedEndBalance))} deficit"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (simulatedEndBalance >= 0) extra.positive else extra.danger,
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                SparkLineCanvasChart(
                                    points = simulatedPoints,
                                    lineColor = if (simulatedEndBalance >= 0) extra.accentCyan else extra.danger,
                                )
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Recommended Next Steps", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                val gap = forecast.dailyAverageSpend - forecast.safeDailyAllowance
                                Text(
                                    text = if (summary.totalPocketMoney <= 0.0) {
                                        "Set your monthly pocket money in Budgets so TrackStack can forecast your cashflow accurately."
                                    } else if (gap > 10.0) {
                                        "Trimming ${formatInr(gap)}/day from your current pace keeps you debt-free until month-end."
                                    } else {
                                        "You are on track! Staying at or below ${formatInr(forecast.safeDailyAllowance)}/day preserves a surplus."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = onOpenBudget, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Edit Budget")
                                    }
                                    OutlinedButton(onClick = onOpenAiCoach, modifier = Modifier.weight(1f)) {
                                        Text("Ask AI Coach")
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

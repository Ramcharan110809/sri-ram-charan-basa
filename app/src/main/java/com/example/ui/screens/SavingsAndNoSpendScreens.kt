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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.SavingsGoal
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.currentDateKey
import com.example.model.currentMonthKey
import com.example.model.formatInr
import com.example.ui.components.EmptyWalletState
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientHeroCard
import com.example.ui.components.TrackStackTopBar
import com.example.ui.theme.LocalTrackStackColors
import com.example.viewmodel.DashboardSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun SavingsGoalsScreen(
    state: UiState<DashboardSummary>,
    onSaveGoal: (existingId: String?, title: String, target: Double, saved: Double, dateLabel: String, badge: String) -> Unit,
    onContribute: (goal: SavingsGoal, amount: Double, note: String) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var contributingGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    Scaffold(
        topBar = { TrackStackTopBar(title = "Savings Goals & Badges", onBack = onBackHome) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingGoal = null
                    showCreateDialog = true
                },
                modifier = Modifier.testTag("fab_add_goal"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Savings Goal")
            }
        },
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
                val goals = summary.savingsGoals
                val completedCount = goals.count { it.completed }

                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text("Total Saved", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                                        Text(
                                            text = formatInr(summary.totalSavingsAccumulated),
                                            style = MaterialTheme.typography.displayMedium,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "$completedCount of ${goals.size} goals completed",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                    }
                                    Icon(
                                        Icons.Default.Savings,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(44.dp),
                                    )
                                }
                            }
                        }

                        if (goals.isEmpty()) {
                            item {
                                EmptyWalletState(
                                    title = "No savings goals yet",
                                    subtitle = "Create a goal like Emergency Fund, New Laptop, or Trip and earn achievement badges!",
                                    actionLabel = "Create First Goal",
                                    onAction = {
                                        editingGoal = null
                                        showCreateDialog = true
                                    },
                                )
                            }
                        } else {
                            items(goals, key = { it.id }) { goal ->
                                val progress = if (goal.targetAmount > 0) (goal.savedAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
                                val pct = (progress * 100).toInt()
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(goal.title, style = MaterialTheme.typography.titleMedium)
                                            if (goal.targetDateLabel.isNotBlank()) {
                                                Text(
                                                    text = "Target date: ${goal.targetDateLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Row {
                                            IconButton(onClick = {
                                                editingGoal = goal
                                                showCreateDialog = true
                                            }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit Goal")
                                            }
                                            IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete Goal", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("${formatInr(goal.savedAmount)} saved", style = MaterialTheme.typography.bodyMedium, color = extra.positive)
                                        Text("Target ${formatInr(goal.targetAmount)} ($pct%)", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(8.dp)),
                                        color = if (goal.completed) extra.positive else MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AssistChip(
                                            onClick = {},
                                            label = { Text(if (goal.completed) "Unlocked: ${goal.badgeName}" else "Badge: ${goal.badgeName}") },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.EmojiEvents,
                                                    contentDescription = null,
                                                    tint = if (goal.completed) extra.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                        )
                                        Button(
                                            onClick = { contributingGoal = goal },
                                            modifier = Modifier.testTag("add_money_goal_${goal.id}"),
                                        ) {
                                            Text("+ Add ₹")
                                        }
                                    }
                                }
                            }
                        }

                        if (summary.savingsContributions.isNotEmpty()) {
                            item {
                                Text("Recent Deposits", style = MaterialTheme.typography.titleMedium)
                            }
                            items(summary.savingsContributions.take(5), key = { it.id }) { contrib ->
                                GlassCard(contentPadding = 12.dp, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(contrib.goalTitle, style = MaterialTheme.typography.titleMedium)
                                            if (contrib.note.isNotBlank()) {
                                                Text(contrib.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text("+${formatInr(contrib.amount)}", style = MaterialTheme.typography.titleMedium, color = extra.positive)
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

    if (showCreateDialog) {
        var title by remember { mutableStateOf(editingGoal?.title.orEmpty()) }
        var targetText by remember { mutableStateOf(editingGoal?.targetAmount?.toInt()?.toString().orEmpty()) }
        var savedText by remember { mutableStateOf(editingGoal?.savedAmount?.toInt()?.toString() ?: "0") }
        var dateText by remember { mutableStateOf(editingGoal?.targetDateLabel ?: "2027-03-01") }
        var badgeText by remember { mutableStateOf(editingGoal?.badgeName ?: "Campus Saver") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (editingGoal == null) "Create Savings Goal" else "Edit Savings Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Goal Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("goal_title_input"),
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("Target Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("goal_target_input"),
                    )
                    OutlinedTextField(
                        value = savedText,
                        onValueChange = { savedText = it },
                        label = { Text("Already Saved (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Target Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = badgeText,
                        onValueChange = { badgeText = it },
                        label = { Text("Achievement Badge Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val t = targetText.toDoubleOrNull()
                        if (title.isBlank() || t == null || t <= 0) {
                            err = "Enter a valid title and target amount"
                            return@Button
                        }
                        onSaveGoal(editingGoal?.id, title, t, savedText.toDoubleOrNull() ?: 0.0, dateText, badgeText)
                        showCreateDialog = false
                    },
                    modifier = Modifier.testTag("goal_save_button"),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } },
        )
    }

    if (contributingGoal != null) {
        val goal = contributingGoal!!
        var amountText by remember { mutableStateOf("200") }
        var noteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { contributingGoal = null },
            title = { Text("Add to ${goal.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        onContribute(goal, amt, noteText)
                        contributingGoal = null
                    }
                }) { Text("Deposit") }
            },
            dismissButton = { TextButton(onClick = { contributingGoal = null }) { Text("Cancel") } },
        )
    }
}

@Composable
fun NoSpendChallengeScreen(
    state: UiState<DashboardSummary>,
    onToggleNoSpendDay: (dateKey: String, marked: Boolean, note: String) -> Unit,
    onToggleIgnoreEssentials: (Boolean) -> Unit,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current
    var noteInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = { TrackStackTopBar(title = "No-Spend Challenge", onBack = onBackHome) },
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
                val todayKey = currentDateKey()
                val monthPrefix = currentMonthKey()
                val ignoreEssentials = summary.settings.ignoreEssentialsInNoSpend
                val todayExpenses = summary.transactions.filter {
                    it.type == TransactionType.EXPENSE.name && currentDateKey(it.dateMillis) == todayKey
                }
                val nonEssentialToday = todayExpenses.filter { !it.essential }
                val hasSpendDisqualifier = if (ignoreEssentials) nonEssentialToday.isNotEmpty() else todayExpenses.isNotEmpty()
                val todayRecord = summary.noSpendDays.firstOrNull { it.dateKey == todayKey }
                val todayMarked = todayRecord?.noSpendMarked == true

                val monthSuccessCount = summary.noSpendDays.count { it.noSpendMarked && it.dateKey.startsWith(monthPrefix) }
                val last7Days = remember {
                    val fmt = SimpleDateFormat("EEE", Locale.getDefault())
                    (6 downTo 0).map { offset ->
                        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
                        currentDateKey(cal.timeInMillis) to fmt.format(cal.time)
                    }
                }
                val weekSuccessCount = last7Days.count { (k, _) ->
                    summary.noSpendDays.any { it.dateKey == k && it.noSpendMarked }
                }

                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Current No-Spend Streak", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("${summary.noSpendStreak} Days", style = MaterialTheme.typography.displayLarge, color = Color.White)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "This week: $weekSuccessCount/7 days • This month: $monthSuccessCount days",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Today ($todayKey)", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = when {
                                        todayMarked -> "Today is marked as a No-Spend Day!"
                                        hasSpendDisqualifier -> "Non-essential spending logged today (${todayExpenses.size} tx). You can still mark tomorrow!"
                                        else -> "Zero non-essential spending logged today. Lock in your streak!"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (todayMarked) extra.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = noteInput,
                                    onValueChange = { noteInput = it },
                                    label = { Text("Challenge reflection (e.g., Cooked in hostel)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { onToggleNoSpendDay(todayKey, !todayMarked, noteInput) },
                                        enabled = !hasSpendDisqualifier || todayMarked,
                                        modifier = Modifier.testTag("toggle_nospend_today_button"),
                                    ) {
                                        Text(if (todayMarked) "Unmark Today" else "Mark Today No-Spend")
                                    }
                                }
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Weekly Progress", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    last7Days.forEach { (key, dayLabel) ->
                                        val done = summary.noSpendDays.any { it.dateKey == key && it.noSpendMarked }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (done) extra.positive else MaterialTheme.colorScheme.surfaceVariant
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (done) {
                                                    Icon(Icons.Default.Check, contentDescription = dayLabel, tint = Color.White, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(dayLabel, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Allow Essential Expenses", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Education, health & bills won't break your no-spend streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = ignoreEssentials,
                                        onCheckedChange = onToggleIgnoreEssentials,
                                    )
                                }
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Challenge Badges", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(
                                        onClick = {},
                                        label = { Text("3-Day Starter") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.EmojiEvents,
                                                contentDescription = null,
                                                tint = if (summary.noSpendStreak >= 3) extra.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                    AssistChip(
                                        onClick = {},
                                        label = { Text("7-Day Hero") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.EmojiEvents,
                                                contentDescription = null,
                                                tint = if (summary.noSpendStreak >= 7) extra.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        if (summary.noSpendDays.isNotEmpty()) {
                            item { Text("Challenge History", style = MaterialTheme.typography.titleMedium) }
                            items(summary.noSpendDays.take(15), key = { it.dateKey }) { day ->
                                GlassCard(contentPadding = 12.dp, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text(day.dateKey, style = MaterialTheme.typography.titleMedium)
                                            if (day.note.isNotBlank()) {
                                                Text(day.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text(
                                            text = if (day.noSpendMarked) "Completed" else "Skipped",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (day.noSpendMarked) extra.positive else MaterialTheme.colorScheme.onSurfaceVariant,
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
}

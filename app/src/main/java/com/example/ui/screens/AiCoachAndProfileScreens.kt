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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.signOutUser
import com.example.model.AssistantMessage
import com.example.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.TrackStackTopBar
import com.example.ui.theme.LocalTrackStackColors
import com.example.viewmodel.AiStreamState
import com.example.viewmodel.DashboardSummary

@Composable
fun AiBudgetCoachScreen(
    messagesState: UiState<List<AssistantMessage>>,
    aiStreamState: AiStreamState,
    onSendMessage: (question: String, offlineOnly: Boolean) -> Unit,
    onGenerateOfflineFallback: (String) -> Unit,
    onClearError: () -> Unit,
    onBackHome: () -> Unit,
) {
    val extra = LocalTrackStackColors.current
    var inputText by remember { mutableStateOf("") }
    var lastQuestion by remember { mutableStateOf("") }
    var offlineMode by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val quickPrompts = listOf(
        "Where am I overspending this month?",
        "How can I save ₹1,000 more?",
        "Predict my month-end balance",
        "Recommend a realistic student budget",
    )

    Scaffold(
        topBar = { TrackStackTopBar(title = "AI Budget Coach", onBack = onBackHome) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (offlineMode) "Rule-Based Offline Mode" else "Powered by Firebase AI (Gemini)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (offlineMode) extra.warning else extra.accentCyan,
                    )
                    FilterChip(
                        selected = offlineMode,
                        onClick = { offlineMode = !offlineMode },
                        label = { Text(if (offlineMode) "Offline Active" else "Offline Fallback") },
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(quickPrompts) { prompt ->
                        AssistChip(
                            onClick = {
                                lastQuestion = prompt
                                onSendMessage(prompt, offlineMode)
                            },
                            label = { Text(prompt) },
                        )
                    }
                }

                val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

                LaunchedEffect(messages.size, aiStreamState) {
                    if (messages.isNotEmpty()) {
                        listState.animateScrollToItem(messages.size - 1)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (messages.isEmpty() && aiStreamState == AiStreamState.Idle) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = extra.accentViolet)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Ask TrackStack AI Coach", style = MaterialTheme.typography.titleMedium)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Your coach automatically reads your live ₹ expenses, budget limits, savings goals, and Money Score to give tailored student advice.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.sender == "USER"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isUser) MaterialTheme.colorScheme.primary else extra.glassSurface,
                                modifier = Modifier.widthIn(max = 520.dp),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    if (!isUser) {
                                        Text(
                                            text = if (msg.offlineFallback) "Offline Coach" else "TrackStack AI",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (msg.offlineFallback) extra.warning else extra.accentCyan,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    when (aiStreamState) {
                        is AiStreamState.Loading -> {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text("Analyzing your ₹ finances...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        is AiStreamState.Streaming -> {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = extra.glassSurface,
                                    modifier = Modifier.widthIn(max = 520.dp),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text("TrackStack AI", style = MaterialTheme.typography.labelSmall, color = extra.accentCyan)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(aiStreamState.partialText, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                        is AiStreamState.Error -> {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = aiStreamState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            onClearError()
                                            onGenerateOfflineFallback(lastQuestion)
                                        }) {
                                            Text("Use Offline Rule-Based Answer")
                                        }
                                        OutlinedButton(onClick = onClearError) {
                                            Text("Dismiss")
                                        }
                                    }
                                }
                            }
                        }
                        AiStreamState.Idle -> Unit
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Ask about budgets, food spend, savings...") },
                        modifier = Modifier.weight(1f).testTag("ai_chat_input"),
                        maxLines = 3,
                    )
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                lastQuestion = inputText
                                onSendMessage(inputText, offlineMode)
                                inputText = ""
                            }
                        },
                        enabled = inputText.isNotBlank() && aiStreamState !is AiStreamState.Loading,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("ai_send_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileSettingsScreen(
    state: UiState<DashboardSummary>,
    darkTheme: Boolean,
    onUpdateProfile: (displayName: String, collegeName: String, monthlyPocketMoney: Double) -> Unit,
    onUpdateSettings: (darkMode: Boolean, ignoreEssentials: Boolean, alertsEnabled: Boolean) -> Unit,
    onBackHome: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    Scaffold(
        topBar = { TrackStackTopBar(title = "Profile & Settings", onBack = onBackHome) },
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
                val profile = summary.profile
                val settings = summary.settings

                var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
                var collegeInput by remember(profile?.collegeName) { mutableStateOf(profile?.collegeName.orEmpty()) }
                var pocketInput by remember(profile?.monthlyPocketMoney) {
                    mutableStateOf((profile?.monthlyPocketMoney ?: 0.0).toInt().toString())
                }

                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(profile?.displayName ?: "Student", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = profile?.email.orEmpty().ifBlank { "Google Account" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Edit Student Profile", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it },
                                    label = { Text("Full Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = collegeInput,
                                    onValueChange = { collegeInput = it },
                                    label = { Text("College / University") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = pocketInput,
                                    onValueChange = { pocketInput = it },
                                    label = { Text("Default Monthly Pocket Money (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        onUpdateProfile(nameInput, collegeInput, pocketInput.toDoubleOrNull() ?: 0.0)
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("save_profile_button"),
                                ) {
                                    Text("Save Profile")
                                }
                            }
                        }

                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Appearance & Preferences", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(10.dp))

                                SettingsToggleRow(
                                    title = "Dark Navy Theme",
                                    subtitle = "Midnight Navy default; turn off for Light Mode",
                                    checked = darkTheme,
                                    tag = "settings_dark_mode_switch",
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings(enabled, settings.ignoreEssentialsInNoSpend, settings.alertsEnabled)
                                    },
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                SettingsToggleRow(
                                    title = "Smart Budget Alerts",
                                    subtitle = "Notify at 50%, 75%, 90%, and 100% spend",
                                    checked = settings.alertsEnabled,
                                    tag = "settings_alerts_switch",
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings(darkTheme, settings.ignoreEssentialsInNoSpend, enabled)
                                    },
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                SettingsToggleRow(
                                    title = "Exclude Essentials from No-Spend Failure",
                                    subtitle = "Education, Health & Bills won't break streaks",
                                    checked = settings.ignoreEssentialsInNoSpend,
                                    tag = "settings_essentials_switch",
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings(darkTheme, enabled, settings.alertsEnabled)
                                    },
                                )
                            }
                        }

                        item {
                            Button(
                                onClick = { signOutUser(credentialManager, scope) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
fun MoreHubScreen(
    unreadAlerts: Int,
    onOpenBudget: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSavings: () -> Unit,
    onOpenMoneyScore: () -> Unit,
    onOpenVoiceEntry: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onOpenNoSpend: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val extra = LocalTrackStackColors.current
    val itemsList = listOf(
        Triple("Monthly Budget", "Pocket money & category limits", Icons.Default.AccountBalanceWallet) to onOpenBudget,
        Triple("Smart Spending Alerts", if (unreadAlerts > 0) "$unreadAlerts unread notifications" else "50%, 75%, 90%, 100% guards", Icons.Default.NotificationsActive) to onOpenAlerts,
        Triple("Savings Goals & Badges", "Targets, deposits & milestones", Icons.Default.Savings) to onOpenSavings,
        Triple("Student Money Score", "0–100 score & formula breakdown", Icons.Default.Shield) to onOpenMoneyScore,
        Triple("Voice Expense Entry", "Speak or type natural expenses", Icons.Default.Mic) to onOpenVoiceEntry,
        Triple("Receipt Scanner", "CameraX / Photo Picker + ML Kit OCR", Icons.Default.CameraAlt) to onOpenReceiptScanner,
        Triple("No-Spend Challenge", "Daily check-ins, streaks & history", Icons.Default.EmojiEvents) to onOpenNoSpend,
        Triple("Profile & Theme Settings", "Account, ₹ pocket money, Dark/Light mode", Icons.Default.DarkMode) to onOpenProfile,
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("All TrackStack Features", style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    "Every smart finance module in one place",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(itemsList) { (meta, action) ->
                val (title, sub, icon) = meta
                GlassCard(
                    onClick = action,
                    contentPadding = 14.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(extra.accentCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = title, tint = extra.accentCyan)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Open", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

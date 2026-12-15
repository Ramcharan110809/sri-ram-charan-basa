package com.example.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.ui.screens.AiBudgetCoachScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.FutureBalancePredictorScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MoneyScoreScreen
import com.example.ui.screens.MonthlyBudgetScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.NoSpendChallengeScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ReceiptScannerScreen
import com.example.ui.screens.SavingsGoalsScreen
import com.example.ui.screens.SmartAlertsScreen
import com.example.viewmodel.TrackStackViewModel
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute
@Serializable data object ExpensesRoute
@Serializable data object AiCoachRoute
@Serializable data object AnalyticsRoute
@Serializable data object MoreHubRoute
@Serializable data object BudgetRoute
@Serializable data object AlertsRoute
@Serializable data object SavingsRoute
@Serializable data object MoneyScoreRoute
@Serializable data object FutureBalanceRoute
@Serializable data object ReceiptScannerRoute
@Serializable data object NoSpendRoute
@Serializable data object ProfileRoute

private data class TopLevelTab<T : Any>(
    val route: T,
    val label: String,
    val icon: ImageVector,
    val tag: String,
)

@Composable
fun TrackStackAppShell(
    viewModel: TrackStackViewModel,
    darkTheme: Boolean,
    onToggleThemeLocal: (Boolean) -> Unit,
    onSignOut: () -> Unit,
) {
    val navController = rememberNavController()
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val messagesState by viewModel.assistantMessagesState.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiState.collectAsStateWithLifecycle()
    val receiptDraft by viewModel.receiptDraft.collectAsStateWithLifecycle()
    val receiptRawText by viewModel.receiptRawText.collectAsStateWithLifecycle()
    val receiptImageUri by viewModel.receiptImageUri.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var openExpenseEditorOnNavigate by remember { mutableStateOf(false) }
    var quickAddTransactionType by remember { mutableStateOf(TransactionType.EXPENSE) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val unreadAlerts = (dashboardState as? UiState.Success)?.data?.unreadAlertCount ?: 0

    // Sync theme setting if Firestore user_settings differs after sign-in
    val settingsDark = (dashboardState as? UiState.Success)?.data?.settings?.darkModeEnabled
    LaunchedEffect(settingsDark) {
        if (settingsDark != null && settingsDark != darkTheme) {
            onToggleThemeLocal(settingsDark)
        }
    }

    val tabs = listOf(
        TopLevelTab(DashboardRoute, "Home", Icons.Default.Home, "nav_home"),
        TopLevelTab(ExpensesRoute, "Expenses", Icons.AutoMirrored.Filled.ReceiptLong, "nav_expenses"),
        TopLevelTab(AiCoachRoute, "AI Coach", Icons.Default.AutoAwesome, "nav_ai"),
        TopLevelTab(AnalyticsRoute, "Analytics", Icons.Default.Analytics, "nav_analytics"),
        TopLevelTab(MoreHubRoute, "More", Icons.Default.GridView, "nav_more"),
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    fun navigateToTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun backHome() {
        navController.navigate(DashboardRoute) {
            popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(tab.route) },
                                modifier = Modifier.testTag(tab.tag),
                                icon = {
                                    if (tab.route is MoreHubRoute && unreadAlerts > 0) {
                                        BadgedBox(badge = { Badge { Text("$unreadAlerts") } }) {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(tab.route) },
                                modifier = Modifier.testTag(tab.tag),
                                icon = {
                                    if (tab.route is MoreHubRoute && unreadAlerts > 0) {
                                        BadgedBox(badge = { Badge { Text("$unreadAlerts") } }) {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute,
                    ) {
                        composable<DashboardRoute> {
                            HomeDashboardScreen(
                                state = dashboardState,
                                darkTheme = darkTheme,
                                onToggleTheme = { enabled ->
                                    onToggleThemeLocal(enabled)
                                    val s = (dashboardState as? UiState.Success)?.data?.settings
                                    viewModel.updateSettings(
                                        darkModeEnabled = enabled,
                                        ignoreEssentialsInNoSpend = s?.ignoreEssentialsInNoSpend ?: true,
                                        alertsEnabled = s?.alertsEnabled ?: true,
                                    )
                                },
                                onOpenExpenses = { navigateToTopLevel(ExpensesRoute) },
                                onOpenQuickAddExpense = {
                                    quickAddTransactionType = TransactionType.EXPENSE
                                    openExpenseEditorOnNavigate = true
                                    navigateToTopLevel(ExpensesRoute)
                                },
                                onOpenQuickAddIncome = {
                                    quickAddTransactionType = TransactionType.INCOME
                                    openExpenseEditorOnNavigate = true
                                    navigateToTopLevel(ExpensesRoute)
                                },
                                onOpenBudget = { navController.navigate(BudgetRoute) },
                                onOpenAlerts = { navController.navigate(AlertsRoute) },
                                onOpenSavings = { navController.navigate(SavingsRoute) },
                                onOpenMoneyScore = { navController.navigate(MoneyScoreRoute) },
                                onOpenFuturePredictor = { navController.navigate(FutureBalanceRoute) },
                                onOpenReceiptScanner = { navController.navigate(ReceiptScannerRoute) },
                                onOpenNoSpend = { navController.navigate(NoSpendRoute) },
                                onOpenAiCoach = { navigateToTopLevel(AiCoachRoute) },
                                onOpenAnalytics = { navigateToTopLevel(AnalyticsRoute) },
                                onOpenProfile = { navController.navigate(ProfileRoute) },
                            )
                        }

                        composable<ExpensesRoute> {
                            ExpensesScreen(
                                state = dashboardState,
                                openAddImmediately = openExpenseEditorOnNavigate,
                                initialEditorType = quickAddTransactionType,
                                onConsumeQuickAdd = { openExpenseEditorOnNavigate = false },
                                onSaveTransaction = { id, type, amt, cat, pm, desc, merch, millis, ess, src ->
                                    viewModel.addOrUpdateTransaction(id, type, amt, cat, pm, desc, merch, millis, ess, src)
                                },
                                onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<BudgetRoute> {
                            MonthlyBudgetScreen(
                                state = dashboardState,
                                onSaveMonthlyBudget = { pocket, limit -> viewModel.saveMonthlyBudget(pocket, limit) },
                                onSaveCategoryBudget = { cat, lim -> viewModel.saveCategoryBudget(cat, lim) },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<AlertsRoute> {
                            SmartAlertsScreen(
                                state = dashboardState,
                                onMarkRead = { viewModel.markAlertRead(it) },
                                onDeleteAlert = { viewModel.deleteAlert(it) },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<SavingsRoute> {
                            SavingsGoalsScreen(
                                state = dashboardState,
                                onSaveGoal = { id, title, target, saved, dateLabel, badge ->
                                    viewModel.saveSavingsGoal(id, title, target, saved, dateLabel, badge)
                                },
                                onContribute = { goal, amt, note -> viewModel.contributeToGoal(goal, amt, note) },
                                onDeleteGoal = { viewModel.deleteSavingsGoal(it) },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<MoneyScoreRoute> {
                            MoneyScoreScreen(
                                state = dashboardState,
                                onSaveScoreSnapshot = { viewModel.syncMoneyScoreSnapshot() },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<FutureBalanceRoute> {
                            FutureBalancePredictorScreen(
                                state = dashboardState,
                                onOpenBudget = { navController.navigate(BudgetRoute) },
                                onOpenAiCoach = { navigateToTopLevel(AiCoachRoute) },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<ReceiptScannerRoute> {
                            ReceiptScannerScreen(
                                draft = receiptDraft,
                                rawOcrText = receiptRawText,
                                imageUri = receiptImageUri,
                                onScanResult = { uri, text -> viewModel.setReceiptScanResult(uri, text) },
                                onClearDraft = { viewModel.clearReceiptDraft() },
                                onConfirmSave = { merch, amt, cat, pm, date, ess ->
                                    viewModel.confirmReceiptExpense(merch, amt, cat, pm, date, ess)
                                },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<NoSpendRoute> {
                            NoSpendChallengeScreen(
                                state = dashboardState,
                                onToggleNoSpendDay = { dateKey, marked, note ->
                                    viewModel.toggleNoSpendDay(dateKey, marked, note)
                                },
                                onToggleIgnoreEssentials = { enabled ->
                                    val s = (dashboardState as? UiState.Success)?.data?.settings
                                    viewModel.updateSettings(
                                        darkModeEnabled = darkTheme,
                                        ignoreEssentialsInNoSpend = enabled,
                                        alertsEnabled = s?.alertsEnabled ?: true,
                                    )
                                },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<AiCoachRoute> {
                            AiBudgetCoachScreen(
                                messagesState = messagesState,
                                aiStreamState = aiStreamState,
                                onSendMessage = { q, offline -> viewModel.sendCoachMessage(q, offline) },
                                onGenerateOfflineFallback = { q -> viewModel.generateOfflineFallbackReply(q) },
                                onClearError = { viewModel.clearAiError() },
                                onBackHome = { backHome() },
                            )
                        }

                        composable<AnalyticsRoute> {
                            AnalyticsScreen(
                                state = dashboardState,
                                onBackHome = { backHome() },
                            )
                        }

                        composable<ProfileRoute> {
                            ProfileSettingsScreen(
                                state = dashboardState,
                                darkTheme = darkTheme,
                                onUpdateProfile = { name, college, pocket ->
                                    viewModel.updateProfile(name, college, pocket)
                                },
                                onUpdateSettings = { dark, ignoreEss, alerts, apkUrl ->
                                    onToggleThemeLocal(dark)
                                    viewModel.updateSettings(dark, ignoreEss, alerts, apkUrl)
                                },
                                onSignOut = onSignOut,
                                onBackHome = { backHome() },
                            )
                        }

                        composable<MoreHubRoute> {
                            MoreHubScreen(
                                unreadAlerts = unreadAlerts,
                                onOpenAddExpense = {
                                    quickAddTransactionType = TransactionType.EXPENSE
                                    openExpenseEditorOnNavigate = true
                                    navigateToTopLevel(ExpensesRoute)
                                },
                                onOpenAddIncome = {
                                    quickAddTransactionType = TransactionType.INCOME
                                    openExpenseEditorOnNavigate = true
                                    navigateToTopLevel(ExpensesRoute)
                                },
                                onOpenBudget = { navController.navigate(BudgetRoute) },
                                onOpenAlerts = { navController.navigate(AlertsRoute) },
                                onOpenSavings = { navController.navigate(SavingsRoute) },
                                onOpenMoneyScore = { navController.navigate(MoneyScoreRoute) },
                                onOpenFuturePredictor = { navController.navigate(FutureBalanceRoute) },
                                onOpenReceiptScanner = { navController.navigate(ReceiptScannerRoute) },
                                onOpenNoSpend = { navController.navigate(NoSpendRoute) },
                                onOpenProfile = { navController.navigate(ProfileRoute) },
                            )
                        }
                    }
                }
            }
        }
    }
}

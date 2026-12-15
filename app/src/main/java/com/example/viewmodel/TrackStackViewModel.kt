package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ThemePreferenceStore
import com.example.data.AiCoachRepository
import com.example.data.TrackStackRepository
import com.example.domain.BalanceForecast
import com.example.domain.BalanceForecastEngine
import com.example.domain.MoneyScoreBreakdown
import com.example.domain.MoneyScoreEngine
import com.example.domain.OfflineBudgetCoachEngine
import com.example.domain.ParsedExpenseDraft
import com.example.domain.ReceiptOcrParser
import com.example.domain.SmartAlertEngine
import com.example.domain.VoiceExpenseParser
import com.example.domain.calculateNoSpendStreak
import com.example.model.AssistantMessage
import com.example.model.CategoryBudget
import com.example.model.ExpenseCategory
import com.example.model.MoneyScoreRecord
import com.example.model.MonthlyBudget
import com.example.model.NoSpendDay
import com.example.model.PaymentMethod
import com.example.model.ReceiptRecord
import com.example.model.SavingsContribution
import com.example.model.SavingsGoal
import com.example.model.SpendingAlert
import com.example.model.TransactionRecord
import com.example.model.TransactionSource
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserSettings
import com.example.model.currentDateKey
import com.example.model.currentMonthKey
import com.example.model.formatInr
import com.example.model.monthStartMillis
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "TrackStackVM"

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

data class DashboardSummary(
    val profile: UserProfile? = null,
    val settings: UserSettings = UserSettings(),
    val transactions: List<TransactionRecord> = emptyList(),
    val monthTransactions: List<TransactionRecord> = emptyList(),
    val currentBudget: MonthlyBudget? = null,
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val savingsContributions: List<SavingsContribution> = emptyList(),
    val alerts: List<SpendingAlert> = emptyList(),
    val moneyScores: List<MoneyScoreRecord> = emptyList(),
    val noSpendDays: List<NoSpendDay> = emptyList(),
    val receipts: List<ReceiptRecord> = emptyList(),
    val totalPocketMoney: Double = 0.0,
    val totalMonthExpenses: Double = 0.0,
    val availableBalance: Double = 0.0,
    val monthlyBudgetLimit: Double = 0.0,
    val totalSavingsAccumulated: Double = 0.0,
    val totalSavingsTarget: Double = 0.0,
    val unreadAlertCount: Int = 0,
    val noSpendStreak: Int = 0,
    val scoreBreakdown: MoneyScoreBreakdown = MoneyScoreEngine.calculate(emptyList(), null, emptyList(), emptyList()),
    val forecast: BalanceForecast = BalanceForecastEngine.forecast(emptyList(), null, 0.0),
    val categorySpendMap: Map<String, Double> = emptyMap(),
)

private data class CoreStreamsTuple(
    val profile: UserProfile?,
    val settings: UserSettings,
    val transactions: List<TransactionRecord>,
    val budgets: List<MonthlyBudget>,
    val catBudgets: List<CategoryBudget>,
)

private data class HabitStreamsTuple(
    val goals: List<SavingsGoal>,
    val contributions: List<SavingsContribution>,
    val alerts: List<SpendingAlert>,
    val scores: List<MoneyScoreRecord>,
    val noSpendDays: List<NoSpendDay>,
    val receipts: List<ReceiptRecord>,
)

class TrackStackViewModel(
    private val repository: TrackStackRepository,
    private val aiRepository: AiCoachRepository,
    private val themeStore: ThemePreferenceStore,
    private val currentUserId: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _aiState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiState: StateFlow<AiStreamState> = _aiState.asStateFlow()

    private val _voiceDraft = MutableStateFlow<ParsedExpenseDraft?>(null)
    val voiceDraft: StateFlow<ParsedExpenseDraft?> = _voiceDraft.asStateFlow()

    private val _receiptDraft = MutableStateFlow<ParsedExpenseDraft?>(null)
    val receiptDraft: StateFlow<ParsedExpenseDraft?> = _receiptDraft.asStateFlow()

    private val _receiptRawText = MutableStateFlow("")
    val receiptRawText: StateFlow<String> = _receiptRawText.asStateFlow()

    private val _receiptImageUri = MutableStateFlow<Uri?>(null)
    val receiptImageUri: StateFlow<Uri?> = _receiptImageUri.asStateFlow()

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                if (user.uid == currentUserId) {
                    repository.ensureUserBootstrap(user)
                }
            }
        }
    }

    private fun <T> Flow<T>.toSafeUiState(defaultError: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, defaultError, root)
                emit(UiState.Error(root.message ?: defaultError))
            }

    private val coreFlow: Flow<CoreStreamsTuple> = combine(
        repository.observeProfile(currentUserId),
        repository.observeSettings(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeMonthlyBudgets(currentUserId),
        repository.observeCategoryBudgets(currentUserId),
    ) { profile, settings, txs, budgets, catBudgets ->
        CoreStreamsTuple(profile, settings, txs, budgets, catBudgets)
    }

    private val habitFlow: Flow<HabitStreamsTuple> = combine(
        repository.observeSavingsGoals(currentUserId),
        repository.observeSavingsContributions(currentUserId),
        repository.observeAlerts(currentUserId),
        repository.observeMoneyScores(currentUserId),
        repository.observeNoSpendDays(currentUserId),
    ) { goals, contributions, alerts, scores, noSpend ->
        HabitStreamsTuple(goals, contributions, alerts, scores, noSpend, emptyList())
    }.combine(repository.observeReceipts(currentUserId)) { tuple, receipts ->
        tuple.copy(receipts = receipts)
    }

    val dashboardState: StateFlow<UiState<DashboardSummary>> = combine(coreFlow, habitFlow) { core, habit ->
        val monthKey = currentMonthKey()
        val monthStart = monthStartMillis()
        val currentBudget = core.budgets.firstOrNull { it.monthKey == monthKey }
        val monthTx = core.transactions.filter { it.dateMillis >= monthStart }
        val monthExpenses = monthTx.filter { it.type == TransactionType.EXPENSE.name }
        val monthIncomes = monthTx.filter { it.type == TransactionType.INCOME.name }

        val basePocketMoney = currentBudget?.pocketMoney?.takeIf { it > 0.0 }
            ?: core.profile?.monthlyPocketMoney
            ?: 0.0
        val totalPocket = basePocketMoney + monthIncomes.sumOf { it.amount }
        val totalSpent = monthExpenses.sumOf { it.amount }
        val availableBalance = totalPocket - totalSpent
        val budgetLimit = currentBudget?.totalLimit ?: 0.0

        val categoryMap = monthExpenses.groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val score = MoneyScoreEngine.calculate(
            transactions = core.transactions,
            budget = currentBudget,
            goals = habit.goals,
            noSpendDays = habit.noSpendDays,
        )

        val forecast = BalanceForecastEngine.forecast(
            transactions = core.transactions,
            budget = currentBudget,
            profilePocketMoney = core.profile?.monthlyPocketMoney ?: 0.0,
        )

        DashboardSummary(
            profile = core.profile,
            settings = core.settings,
            transactions = core.transactions,
            monthTransactions = monthTx,
            currentBudget = currentBudget,
            categoryBudgets = core.catBudgets.filter { it.monthKey == monthKey },
            savingsGoals = habit.goals,
            savingsContributions = habit.contributions,
            alerts = habit.alerts,
            moneyScores = habit.scores,
            noSpendDays = habit.noSpendDays,
            receipts = habit.receipts,
            totalPocketMoney = totalPocket,
            totalMonthExpenses = totalSpent,
            availableBalance = availableBalance,
            monthlyBudgetLimit = budgetLimit,
            totalSavingsAccumulated = habit.goals.sumOf { it.savedAmount },
            totalSavingsTarget = habit.goals.sumOf { it.targetAmount },
            unreadAlertCount = habit.alerts.count { !it.read },
            noSpendStreak = calculateNoSpendStreak(habit.noSpendDays),
            scoreBreakdown = score,
            forecast = forecast,
            categorySpendMap = categoryMap,
        )
    }
        .toSafeUiState("Failed to load TrackStack dashboard")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val assistantMessagesState: StateFlow<UiState<List<AssistantMessage>>> =
        repository.observeAssistantMessages(currentUserId)
            .toSafeUiState("Failed to load AI coach messages")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    private fun checkAndTriggerSmartAlerts(summary: DashboardSummary, extraSpend: Double = 0.0) {
        if (!summary.settings.alertsEnabled) return
        val limit = summary.monthlyBudgetLimit
        if (limit <= 0.0) return
        val monthKey = currentMonthKey()
        val existingThresholds = summary.alerts.filter { it.monthKey == monthKey }
            .map { it.thresholdPercent }.toSet()
        val projectedSpent = summary.totalMonthExpenses + extraSpend
        val triggers = SmartAlertEngine.evaluateThresholds(projectedSpent, limit, existingThresholds)
        if (triggers.isNotEmpty()) {
            viewModelScope.launch {
                triggers.forEach { trigger ->
                    repository.createAlertIfAbsent(
                        uid = currentUserId,
                        monthKey = monthKey,
                        thresholdPercent = trigger.thresholdPercent,
                        title = trigger.title,
                        message = trigger.message,
                    )
                }
            }
        }
    }

    fun syncMoneyScoreSnapshot() {
        val summary = (dashboardState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.saveMoneyScoreSnapshot(currentUserId, summary.scoreBreakdown)
        }
    }

    fun addOrUpdateTransaction(
        existingId: String? = null,
        type: TransactionType,
        amount: Double,
        category: String,
        paymentMethod: String,
        description: String,
        merchant: String,
        dateMillis: Long,
        essential: Boolean,
        source: TransactionSource = TransactionSource.MANUAL,
    ) {
        viewModelScope.launch {
            val res = repository.saveTransaction(
                uid = currentUserId,
                existingId = existingId,
                type = type,
                amount = amount,
                category = category,
                paymentMethod = paymentMethod,
                description = description,
                merchant = merchant,
                dateMillis = dateMillis,
                essential = essential,
                source = source,
            )
            res.onSuccess {
                _events.tryEmit(if (existingId == null) "Transaction saved" else "Transaction updated")
                val summary = (dashboardState.value as? UiState.Success)?.data
                if (summary != null && type == TransactionType.EXPENSE && existingId == null) {
                    checkAndTriggerSmartAlerts(summary, extraSpend = amount)
                }
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to save transaction")
            }
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, id)
                .onSuccess { _events.tryEmit("Transaction deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete transaction") }
        }
    }

    fun saveMonthlyBudget(pocketMoney: Double, totalLimit: Double) {
        viewModelScope.launch {
            val monthKey = currentMonthKey()
            repository.saveMonthlyBudget(currentUserId, monthKey, pocketMoney, totalLimit)
                .onSuccess {
                    _events.tryEmit("Monthly budget updated")
                    val summary = (dashboardState.value as? UiState.Success)?.data
                    if (summary != null && totalLimit > 0.0) {
                        val existing = summary.alerts.filter { it.monthKey == monthKey }.map { it.thresholdPercent }.toSet()
                        SmartAlertEngine.evaluateThresholds(summary.totalMonthExpenses, totalLimit, existing)
                            .forEach { trigger ->
                                repository.createAlertIfAbsent(currentUserId, monthKey, trigger.thresholdPercent, trigger.title, trigger.message)
                            }
                    }
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update budget") }
        }
    }

    fun saveCategoryBudget(category: String, limitAmount: Double) {
        viewModelScope.launch {
            repository.saveCategoryBudget(currentUserId, currentMonthKey(), category, limitAmount)
                .onSuccess { _events.tryEmit("$category budget saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save category budget") }
        }
    }

    fun markAlertRead(alertId: String) {
        viewModelScope.launch {
            repository.markAlertRead(currentUserId, alertId)
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            repository.deleteAlert(currentUserId, alertId)
        }
    }

    fun saveSavingsGoal(
        existingId: String? = null,
        title: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDateLabel: String,
        badgeName: String,
    ) {
        viewModelScope.launch {
            repository.saveSavingsGoal(
                uid = currentUserId,
                existingId = existingId,
                title = title,
                targetAmount = targetAmount,
                savedAmount = savedAmount,
                targetDateLabel = targetDateLabel,
                badgeName = badgeName,
            )
                .onSuccess { _events.tryEmit("Savings goal saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save goal") }
        }
    }

    fun contributeToGoal(goal: SavingsGoal, amount: Double, note: String) {
        viewModelScope.launch {
            repository.contributeToGoal(currentUserId, goal, amount, note)
                .onSuccess {
                    val completedNow = goal.savedAmount + amount >= goal.targetAmount
                    _events.tryEmit(
                        if (completedNow) "Goal completed! Unlocked ${goal.badgeName} badge"
                        else "Added ${formatInr(amount)} to ${goal.title}"
                    )
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Contribution failed") }
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(currentUserId, goalId)
                .onSuccess { _events.tryEmit("Savings goal removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete goal") }
        }
    }

    fun toggleNoSpendDay(dateKey: String, marked: Boolean, note: String) {
        viewModelScope.launch {
            repository.toggleNoSpendDay(currentUserId, dateKey, marked, note)
                .onSuccess {
                    _events.tryEmit(if (marked) "No-Spend Day logged!" else "Day unmarked")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update No-Spend Day") }
        }
    }

    fun updateProfile(displayName: String, collegeName: String, monthlyPocketMoney: Double) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, displayName, collegeName, monthlyPocketMoney)
                .onSuccess { _events.tryEmit("Profile saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update profile") }
        }
    }

    fun updateSettings(
        darkModeEnabled: Boolean,
        ignoreEssentialsInNoSpend: Boolean,
        alertsEnabled: Boolean,
    ) {
        viewModelScope.launch {
            themeStore.setDarkMode(darkModeEnabled)
            repository.updateSettings(
                uid = currentUserId,
                darkModeEnabled = darkModeEnabled,
                ignoreEssentialsInNoSpend = ignoreEssentialsInNoSpend,
                alertsEnabled = alertsEnabled,
            )
                .onSuccess { _events.tryEmit("Settings updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save settings") }
        }
    }

    fun parseVoiceTranscript(transcript: String) {
        _voiceDraft.value = VoiceExpenseParser.parse(transcript)
    }

    fun clearVoiceDraft() {
        _voiceDraft.value = null
    }

    fun confirmVoiceExpense(
        amount: Double,
        category: ExpenseCategory,
        paymentMethod: PaymentMethod,
        description: String,
        essential: Boolean,
    ) {
        addOrUpdateTransaction(
            type = TransactionType.EXPENSE,
            amount = amount,
            category = category.label,
            paymentMethod = paymentMethod.label,
            description = description,
            merchant = "",
            dateMillis = System.currentTimeMillis(),
            essential = essential,
            source = TransactionSource.VOICE,
        )
        _voiceDraft.value = null
    }

    fun setReceiptScanResult(imageUri: Uri?, rawOcrText: String) {
        _receiptImageUri.value = imageUri
        _receiptRawText.value = rawOcrText
        _receiptDraft.value = ReceiptOcrParser.parse(rawOcrText)
    }

    fun clearReceiptDraft() {
        _receiptImageUri.value = null
        _receiptRawText.value = ""
        _receiptDraft.value = null
    }

    fun confirmReceiptExpense(
        merchant: String,
        amount: Double,
        category: ExpenseCategory,
        paymentMethod: PaymentMethod,
        dateLabel: String,
        essential: Boolean,
    ) {
        val uri = _receiptImageUri.value
        val raw = _receiptRawText.value
        viewModelScope.launch {
            repository.saveReceiptAndTransaction(
                uid = currentUserId,
                merchant = merchant,
                amount = amount,
                category = category.label,
                paymentMethod = paymentMethod.label,
                receiptDateLabel = dateLabel,
                rawOcrText = raw,
                localImageUri = uri,
                essential = essential,
            )
                .onSuccess {
                    _events.tryEmit("Receipt & expense saved")
                    clearReceiptDraft()
                    val summary = (dashboardState.value as? UiState.Success)?.data
                    if (summary != null) checkAndTriggerSmartAlerts(summary, extraSpend = amount)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save receipt") }
        }
    }

    fun sendCoachMessage(question: String, useOfflineFallbackOnly: Boolean = false) {
        val clean = question.trim()
        if (clean.isBlank()) return
        val summary = (dashboardState.value as? UiState.Success)?.data
        val history = (assistantMessagesState.value as? UiState.Success)?.data ?: emptyList()

        viewModelScope.launch {
            repository.saveAssistantMessage(currentUserId, "USER", clean, offlineFallback = false)

            val topCategoryEntry = summary?.categorySpendMap?.maxByOrNull { it.value }
            if (useOfflineFallbackOnly) {
                val reply = OfflineBudgetCoachEngine.answer(
                    question = clean,
                    pocketMoney = summary?.totalPocketMoney ?: 0.0,
                    monthSpent = summary?.totalMonthExpenses ?: 0.0,
                    budgetLimit = summary?.monthlyBudgetLimit ?: 0.0,
                    topCategory = topCategoryEntry?.key,
                    topCategoryAmount = topCategoryEntry?.value ?: 0.0,
                    forecast = summary?.forecast ?: BalanceForecastEngine.forecast(emptyList(), null, 0.0),
                    score = summary?.scoreBreakdown ?: MoneyScoreEngine.calculate(emptyList(), null, emptyList(), emptyList()),
                )
                repository.saveAssistantMessage(currentUserId, "ASSISTANT", reply, offlineFallback = true)
                _aiState.value = AiStreamState.Idle
                return@launch
            }

            _aiState.value = AiStreamState.Loading
            val contextBlock = buildString {
                if (summary == null) {
                    append("No financial records loaded yet.")
                } else {
                    append("Month: ${currentMonthKey()}, ")
                    append("Pocket Money: ${formatInr(summary.totalPocketMoney)}, ")
                    append("Spent: ${formatInr(summary.totalMonthExpenses)}, ")
                    append("Available Balance: ${formatInr(summary.availableBalance)}, ")
                    append("Monthly Budget: ${formatInr(summary.monthlyBudgetLimit)}, ")
                    append("Projected End Balance: ${formatInr(summary.forecast.projectedEndOfMonthBalance)}, ")
                    append("Money Score: ${summary.scoreBreakdown.totalScore}/100 (${summary.scoreBreakdown.tier}), ")
                    append("No-Spend Streak: ${summary.noSpendStreak} days, ")
                    append("Category Breakdown: ${summary.categorySpendMap.entries.joinToString { "${it.key}=${formatInr(it.value)}" }}, ")
                    append("Savings Goals: ${summary.savingsGoals.joinToString { "${it.title}(${formatInr(it.savedAmount)}/${formatInr(it.targetAmount)})" }}")
                }
            }

            try {
                var finalReply = ""
                aiRepository.streamCoachReply(history, contextBlock, clean).collect { accumulated ->
                    finalReply = accumulated
                    _aiState.value = AiStreamState.Streaming(accumulated)
                }
                if (finalReply.isNotBlank()) {
                    repository.saveAssistantMessage(currentUserId, "ASSISTANT", finalReply, offlineFallback = false)
                }
                _aiState.value = AiStreamState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI coach timed out", e)
                _aiState.value = AiStreamState.Error("AI Coach timed out. Try again or tap 'Offline Rule-Based Answer'.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI coach failed", e)
                _aiState.value = AiStreamState.Error(e.localizedMessage ?: "AI Coach unavailable right now.")
            }
        }
    }

    fun generateOfflineFallbackReply(lastQuestion: String) {
        sendCoachMessage(lastQuestion.ifBlank { "Summarize my spending and savings" }, useOfflineFallbackOnly = true)
    }

    fun clearAiError() {
        if (_aiState.value is AiStreamState.Error) {
            _aiState.value = AiStreamState.Idle
        }
    }
}

package com.example.domain

import com.example.model.ExpenseCategory
import com.example.model.MonthlyBudget
import com.example.model.NoSpendDay
import com.example.model.PaymentMethod
import com.example.model.SavingsGoal
import com.example.model.TransactionRecord
import com.example.model.TransactionType
import com.example.model.currentDateKey
import com.example.model.currentDayOfMonth
import com.example.model.currentMonthKey
import com.example.model.daysInMonth
import com.example.model.formatInr
import com.example.model.monthStartMillis
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

data class MoneyScoreBreakdown(
    val totalScore: Int,
    val tier: String,
    val budgetScore: Int,       // out of 30
    val consistencyScore: Int,  // out of 20
    val savingsScore: Int,      // out of 20
    val trackingScore: Int,     // out of 15
    val noSpendScore: Int,      // out of 15
    val suggestions: List<String>,
)

data class BalanceForecast(
    val currentBalance: Double,
    val projectedEndOfMonthBalance: Double,
    val dailyAverageSpend: Double,
    val safeDailyAllowance: Double,
    val daysRemaining: Int,
    val trendPoints: List<Pair<String, Double>>,
    val statusLabel: String,
)

data class ParsedExpenseDraft(
    val amount: Double,
    val category: ExpenseCategory,
    val paymentMethod: PaymentMethod,
    val description: String,
    val merchant: String,
    val essential: Boolean,
    val dateLabel: String = "",
)

object MoneyScoreEngine {
    fun calculate(
        transactions: List<TransactionRecord>,
        budget: MonthlyBudget?,
        goals: List<SavingsGoal>,
        noSpendDays: List<NoSpendDay>,
    ): MoneyScoreBreakdown {
        val monthStart = monthStartMillis()
        val monthExpenses = transactions.filter {
            it.type == TransactionType.EXPENSE.name && it.dateMillis >= monthStart
        }
        val totalSpent = monthExpenses.sumOf { it.amount }
        val limit = budget?.totalLimit?.takeIf { it > 0 } ?: budget?.pocketMoney?.takeIf { it > 0 } ?: 0.0

        // 1. Budget Management (30 pts)
        val budgetScore = when {
            limit <= 0.0 -> if (monthExpenses.isEmpty()) 18 else 15
            totalSpent <= limit * 0.75 -> 30
            totalSpent <= limit -> 24
            totalSpent <= limit * 1.15 -> 14
            else -> 6
        }

        // 2. Spending Consistency (20 pts) - lower day-to-day variance is healthier
        val dailySums = monthExpenses.groupBy { currentDateKey(it.dateMillis) }.values.map { list ->
            list.sumOf { it.amount }
        }
        val consistencyScore = when {
            dailySums.isEmpty() -> 12
            dailySums.size == 1 -> 15
            else -> {
                val avg = dailySums.average().coerceAtLeast(1.0)
                val meanDev = dailySums.map { abs(it - avg) }.average()
                val ratio = meanDev / avg
                when {
                    ratio < 0.4 -> 20
                    ratio < 0.75 -> 16
                    ratio < 1.1 -> 12
                    else -> 8
                }
            }
        }

        // 3. Savings Progress (20 pts)
        val savingsScore = if (goals.isEmpty()) {
            8
        } else {
            val avgProgress = goals.map {
                if (it.targetAmount > 0) (it.savedAmount / it.targetAmount).coerceIn(0.0, 1.0) else 0.0
            }.average()
            (6 + (avgProgress * 14).roundToInt()).coerceIn(0, 20)
        }

        // 4. Tracking Consistency (15 pts) - active days logged this month
        val trackedDays = transactions.filter { it.dateMillis >= monthStart }
            .map { currentDateKey(it.dateMillis) }
            .distinct()
            .size
        val trackingScore = (trackedDays * 2).coerceIn(if (transactions.isNotEmpty()) 5 else 2, 15)

        // 5. No-Spend Day Participation (15 pts)
        val monthPrefix = currentMonthKey()
        val activeNoSpendCount = noSpendDays.count { it.noSpendMarked && it.dateKey.startsWith(monthPrefix) }
        val noSpendScore = (activeNoSpendCount * 3).coerceIn(0, 15)

        val total = (budgetScore + consistencyScore + savingsScore + trackingScore + noSpendScore)
            .coerceIn(0, 100)

        val tier = when {
            total >= 85 -> "Finance Pro"
            total >= 70 -> "Smart Saver"
            total >= 50 -> "Steady Builder"
            else -> "Needs Focus"
        }

        val suggestions = buildList {
            if (limit <= 0.0) {
                add("Set a monthly budget limit so TrackStack can protect your pocket money.")
            } else if (totalSpent > limit) {
                add("You crossed your monthly budget by ${formatInr(totalSpent - limit)}. Pause non-essential spending.")
            } else if (totalSpent > limit * 0.8) {
                add("You've used ${(totalSpent / limit * 100).roundToInt()}% of your monthly budget. Pace your daily spend.")
            }
            if (goals.isEmpty()) {
                add("Create your first savings goal to unlock up to 20 points on your Money Score.")
            } else if (savingsScore < 14) {
                add("Add a small ₹100–₹250 deposit to your top savings goal this week.")
            }
            if (activeNoSpendCount < 3) {
                add("Complete 3 No-Spend Days this month to boost your score and build a streak.")
            }
            if (trackedDays < 5) {
                add("Log expenses daily via Voice or Receipt Scanner for stronger tracking consistency.")
            }
            if (isEmpty()) {
                add("Great momentum! Keep logging daily and maintaining your no-spend streak.")
            }
        }

        return MoneyScoreBreakdown(
            totalScore = total,
            tier = tier,
            budgetScore = budgetScore,
            consistencyScore = consistencyScore,
            savingsScore = savingsScore,
            trackingScore = trackingScore,
            noSpendScore = noSpendScore,
            suggestions = suggestions,
        )
    }
}

object BalanceForecastEngine {
    fun forecast(
        transactions: List<TransactionRecord>,
        budget: MonthlyBudget?,
        profilePocketMoney: Double,
    ): BalanceForecast {
        val monthStart = monthStartMillis()
        val monthTx = transactions.filter { it.dateMillis >= monthStart }
        val incomeEntries = monthTx.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
        val totalPocketMoney = (budget?.pocketMoney?.takeIf { it > 0 } ?: profilePocketMoney) + incomeEntries
        val monthSpent = monthTx.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }

        val currentBalance = totalPocketMoney - monthSpent
        val day = currentDayOfMonth()
        val totalDays = daysInMonth()
        val daysRemaining = (totalDays - day).coerceAtLeast(0)
        val dailyAvg = if (day > 0) monthSpent / day else 0.0
        val projectedEnd = currentBalance - (dailyAvg * daysRemaining)
        val safeDaily = if (daysRemaining > 0) (currentBalance / daysRemaining).coerceAtLeast(0.0) else currentBalance.coerceAtLeast(0.0)

        // Generate 5 projection checkpoints across the month
        val points = listOf(
            "Now" to currentBalance,
            "+5d" to (currentBalance - dailyAvg * minOf(5, daysRemaining)),
            "+10d" to (currentBalance - dailyAvg * minOf(10, daysRemaining)),
            "+15d" to (currentBalance - dailyAvg * minOf(15, daysRemaining)),
            "End" to projectedEnd,
        )

        val status = when {
            totalPocketMoney <= 0.0 -> "Set Pocket Money to Forecast"
            projectedEnd >= totalPocketMoney * 0.2 -> "Healthy Surplus Projected"
            projectedEnd >= 0.0 -> "Tight Finish — Watch Daily Spend"
            else -> "Projected Deficit of ${formatInr(abs(projectedEnd))}"
        }

        return BalanceForecast(
            currentBalance = currentBalance,
            projectedEndOfMonthBalance = projectedEnd,
            dailyAverageSpend = dailyAvg,
            safeDailyAllowance = safeDaily,
            daysRemaining = daysRemaining,
            trendPoints = points,
            statusLabel = status,
        )
    }
}

object SmartAlertEngine {
    data class AlertTrigger(
        val thresholdPercent: Long,
        val title: String,
        val message: String,
    )

    fun evaluateThresholds(
        monthSpent: Double,
        budgetLimit: Double,
        existingThresholds: Set<Long>,
    ): List<AlertTrigger> {
        if (budgetLimit <= 0.0) return emptyList()
        val pct = (monthSpent / budgetLimit) * 100.0
        val triggers = mutableListOf<AlertTrigger>()

        val thresholds = listOf(
            50L to ("Halfway Budget Check (50%)" to "You've spent ${formatInr(monthSpent)} of your ${formatInr(budgetLimit)} monthly budget."),
            75L to ("75% Budget Warning" to "Heads up! ${formatInr(budgetLimit - monthSpent)} remains for the rest of the month."),
            90L to ("Critical 90% Budget Alert" to "Only ${formatInr((budgetLimit - monthSpent).coerceAtLeast(0.0))} left in your monthly budget!"),
            100L to ("Monthly Budget Exceeded" to "You exceeded your ${formatInr(budgetLimit)} budget by ${formatInr((monthSpent - budgetLimit).coerceAtLeast(0.0))}."),
        )

        for ((threshold, copy) in thresholds) {
            if (pct >= threshold && threshold !in existingThresholds) {
                triggers += AlertTrigger(threshold, copy.first, copy.second)
            }
        }
        return triggers
    }
}

object VoiceExpenseParser {
    private val amountRegex = Regex("""(?:rs\.?|inr|₹)?\s*(\d+(?:[.,]\d{1,2})?)\s*(?:rupees|rs|inr|₹)?""", RegexOption.IGNORE_CASE)

    fun parse(transcript: String): ParsedExpenseDraft {
        val clean = transcript.trim()
        val match = amountRegex.find(clean)
        val amount = match?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0

        val lower = clean.lowercase()
        val category = when {
            listOf("food", "lunch", "dinner", "breakfast", "coffee", "tea", "chai", "canteen", "biryani", "pizza", "snack", "swiggy", "zomato").any { it in lower } -> ExpenseCategory.FOOD
            listOf("bus", "metro", "auto", "cab", "uber", "ola", "rapido", "train", "petrol", "fuel", "travel", "ticket").any { it in lower } -> ExpenseCategory.TRAVEL
            listOf("book", "notebook", "pen", "tuition", "fee", "exam", "course", "print", "xerox", "stationery", "college").any { it in lower } -> ExpenseCategory.EDUCATION
            listOf("shirt", "shoes", "amazon", "flipkart", "myntra", "clothes", "shopping", "bag").any { it in lower } -> ExpenseCategory.SHOPPING
            listOf("movie", "cinema", "game", "netflix", "spotify", "outing", "party", "concert").any { it in lower } -> ExpenseCategory.ENTERTAINMENT
            listOf("bill", "recharge", "wifi", "internet", "electricity", "rent", "hostel", "water", "mobile").any { it in lower } -> ExpenseCategory.BILLS
            listOf("medicine", "doctor", "pharmacy", "hospital", "clinic", "health", "gym").any { it in lower } -> ExpenseCategory.HEALTH
            else -> ExpenseCategory.OTHER
        }

        val paymentMethod = when {
            listOf("cash", "coins", "notes").any { it in lower } -> PaymentMethod.CASH
            listOf("card", "debit", "credit").any { it in lower } -> PaymentMethod.CARD
            listOf("bank", "neft", "imps", "transfer").any { it in lower } -> PaymentMethod.BANK_TRANSFER
            else -> PaymentMethod.UPI
        }

        return ParsedExpenseDraft(
            amount = amount,
            category = category,
            paymentMethod = paymentMethod,
            description = clean.ifBlank { "Voice expense" },
            merchant = "",
            essential = category.essentialDefault,
        )
    }
}

object ReceiptOcrParser {
    private val totalLineRegex = Regex("""(?i)(?:grand\s*total|net\s*amount|total\s*payable|amount\s*paid|total|bill\s*amount)\D{0,12}(\d[\d,]*(?:\.\d{1,2})?)""")
    private val currencyRegex = Regex("""(?:₹|rs\.?|inr)\s*(\d[\d,]*(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val numberRegex = Regex("""\b(\d{1,6}\.\d{2})\b""")
    private val dateRegex = Regex("""\b(\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{1,2}\s+[A-Za-z]{3,9}\s+\d{2,4})\b""")

    fun parse(rawText: String): ParsedExpenseDraft {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val merchant = lines.firstOrNull { line ->
            line.length in 3..45 && line.any { it.isLetter() } && !line.contains("tax", ignoreCase = true) && !line.contains("invoice", ignoreCase = true)
        } ?: "Scanned Merchant"

        val totalMatch = totalLineRegex.find(rawText)?.groupValues?.getOrNull(1)
            ?.replace(",", "")?.toDoubleOrNull()

        val currencyMax = currencyRegex.findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() }
            .maxOrNull()

        val decimalMax = numberRegex.findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.toDoubleOrNull() }
            .maxOrNull()

        val amount = totalMatch ?: currencyMax ?: decimalMax ?: 0.0
        val dateLabel = dateRegex.find(rawText)?.value ?: currentDateKey()

        val lower = rawText.lowercase()
        val category = when {
            listOf("cafe", "restaurant", "bakery", "canteen", "kitchen", "mart", "food", "tea", "coffee").any { it in lower } -> ExpenseCategory.FOOD
            listOf("pharmacy", "medical", "clinic", "apollo", "medplus").any { it in lower } -> ExpenseCategory.HEALTH
            listOf("book", "xerox", "stationery", "print", "campus").any { it in lower } -> ExpenseCategory.EDUCATION
            listOf("metro", "fuel", "petrol", "travels", "irctc").any { it in lower } -> ExpenseCategory.TRAVEL
            else -> ExpenseCategory.SHOPPING
        }

        return ParsedExpenseDraft(
            amount = amount,
            category = category,
            paymentMethod = PaymentMethod.UPI,
            description = "Receipt from $merchant",
            merchant = merchant,
            essential = category.essentialDefault,
            dateLabel = dateLabel,
        )
    }
}

object OfflineBudgetCoachEngine {
    fun answer(
        question: String,
        pocketMoney: Double,
        monthSpent: Double,
        budgetLimit: Double,
        topCategory: String?,
        topCategoryAmount: Double,
        forecast: BalanceForecast,
        score: MoneyScoreBreakdown,
    ): String {
        val q = question.lowercase()
        val remaining = (budgetLimit - monthSpent).coerceAtLeast(0.0)
        return when {
            "save" in q || "cut" in q || "reduce" in q -> buildString {
                append("Based on your current numbers (offline rule-based coach):\n\n")
                if (topCategory != null && topCategoryAmount > 0) {
                    val saveTarget = (topCategoryAmount * 0.2).roundToInt().toDouble()
                    append("• Your highest spend category is $topCategory at ${formatInr(topCategoryAmount)}. Trimming 20% saves ${formatInr(saveTarget)} this month.\n")
                }
                append("• Keep daily non-essential spending under ${formatInr(forecast.safeDailyAllowance)} for the remaining ${forecast.daysRemaining} days.\n")
                append("• Adding 2 more No-Spend Days this week boosts both your savings and your Money Score (${score.totalScore}/100).")
            }
            "predict" in q || "balance" in q || "end" in q -> buildString {
                append("Month-End Balance Forecast (offline analysis):\n\n")
                append("• Current Balance: ${formatInr(forecast.currentBalance)}\n")
                append("• Daily Burn Rate: ${formatInr(forecast.dailyAverageSpend)}/day\n")
                append("• Projected End-of-Month Balance: ${formatInr(forecast.projectedEndOfMonthBalance)}\n")
                append("• Safe Daily Allowance: ${formatInr(forecast.safeDailyAllowance)}/day (${forecast.daysRemaining} days left).")
            }
            "budget" in q || "recommend" in q -> buildString {
                val base = pocketMoney.takeIf { it > 0 } ?: budgetLimit.takeIf { it > 0 } ?: 5000.0
                append("Recommended Student Budget Split for ${formatInr(base)}:\n\n")
                append("• Essentials & Food (50%): ${formatInr(base * 0.50)}\n")
                append("• Travel, Study & Lifestyle (30%): ${formatInr(base * 0.30)}\n")
                append("• Savings Goals Reserve (20%): ${formatInr(base * 0.20)}\n\n")
                append("Remaining budget right now: ${formatInr(remaining)}.")
            }
            else -> buildString {
                append("TrackStack Offline Summary:\n\n")
                append("• Spent this month: ${formatInr(monthSpent)}")
                if (budgetLimit > 0) append(" of ${formatInr(budgetLimit)} budget")
                append("\n• Money Score: ${score.totalScore}/100 (${score.tier})\n")
                if (topCategory != null) append("• Top category: $topCategory (${formatInr(topCategoryAmount)})\n")
                append("• Projected month-end balance: ${formatInr(forecast.projectedEndOfMonthBalance)}")
            }
        }
    }
}

fun calculateNoSpendStreak(days: List<NoSpendDay>): Int {
    val activeDates = days.filter { it.noSpendMarked }.map { it.dateKey }.toSet()
    if (activeDates.isEmpty()) return 0
    val cal = Calendar.getInstance()
    var streak = 0
    // Start checking from today, or yesterday if today isn't marked yet
    val todayKey = currentDateKey(cal.timeInMillis)
    if (todayKey !in activeDates) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    while (true) {
        val key = currentDateKey(cal.timeInMillis)
        if (key in activeDates) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        } else {
            break
        }
    }
    return streak
}

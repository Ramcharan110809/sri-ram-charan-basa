package com.example.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ExpenseCategory(val label: String, val essentialDefault: Boolean = false) {
    FOOD("Food"),
    TRAVEL("Travel"),
    EDUCATION("Education", essentialDefault = true),
    SHOPPING("Shopping"),
    ENTERTAINMENT("Entertainment"),
    BILLS("Bills", essentialDefault = true),
    HEALTH("Health", essentialDefault = true),
    OTHER("Other");

    companion object {
        fun fromLabel(raw: String): ExpenseCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: OTHER
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    CASH("Cash"),
    CARD("Card"),
    BANK_TRANSFER("Bank Transfer");

    companion object {
        fun fromLabel(raw: String): PaymentMethod =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: UPI
    }
}

enum class TransactionType {
    EXPENSE,
    INCOME;

    companion object {
        fun safeValueOf(raw: String): TransactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPENSE
    }
}

enum class TransactionSource {
    MANUAL,
    RECEIPT;

    companion object {
        fun safeValueOf(raw: String): TransactionSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Entity(
    tableName = "user_accounts",
    indices = [Index(value = ["loginId"], unique = true)],
)
data class UserAccount(
    @PrimaryKey val userId: String = "",
    val loginId: String = "",
    val displayName: String = "Student",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "user_profiles",
    indices = [Index(value = ["userId"])],
)
data class UserProfile(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val displayName: String = "Student",
    val email: String = "",
    val collegeName: String = "",
    val monthlyPocketMoney: Double = 0.0,
    val currency: String = "INR",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "user_settings",
    indices = [Index(value = ["userId"])],
)
data class UserSettings(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val darkModeEnabled: Boolean = true,
    val ignoreEssentialsInNoSpend: Boolean = true,
    val alertsEnabled: Boolean = true,
    val apkDownloadUrl: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["userId"])],
)
data class TransactionRecord(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amount: Double = 0.0,
    val category: String = ExpenseCategory.FOOD.label,
    val paymentMethod: String = PaymentMethod.UPI.label,
    val description: String = "",
    val merchant: String = "",
    val dateMillis: Long = System.currentTimeMillis(),
    val essential: Boolean = false,
    val receiptId: String? = null,
    val source: String = TransactionSource.MANUAL.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "monthly_budgets",
    indices = [Index(value = ["userId"])],
)
data class MonthlyBudget(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val monthKey: String = currentMonthKey(),
    val pocketMoney: Double = 0.0,
    val totalLimit: Double = 0.0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "category_budgets",
    indices = [Index(value = ["userId"])],
)
data class CategoryBudget(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val monthKey: String = currentMonthKey(),
    val category: String = ExpenseCategory.FOOD.label,
    val limitAmount: Double = 0.0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "savings_goals",
    indices = [Index(value = ["userId"])],
)
data class SavingsGoal(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val targetDateLabel: String = "",
    val badgeName: String = "Goal Starter",
    val completed: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "savings_contributions",
    indices = [Index(value = ["userId"])],
)
data class SavingsContribution(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val goalId: String = "",
    val goalTitle: String = "",
    val amount: Double = 0.0,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "spending_alerts",
    indices = [Index(value = ["userId"])],
)
data class SpendingAlert(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val monthKey: String = currentMonthKey(),
    val thresholdPercent: Long = 50L,
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "money_scores",
    indices = [Index(value = ["userId"])],
)
data class MoneyScoreRecord(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val dateKey: String = currentMonthKey(),
    val score: Long = 0L,
    val tier: String = "Getting Started",
    val budgetScore: Long = 0L,
    val consistencyScore: Long = 0L,
    val savingsScore: Long = 0L,
    val trackingScore: Long = 0L,
    val noSpendScore: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "no_spend_days",
    indices = [Index(value = ["userId"])],
)
data class NoSpendDay(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val dateKey: String = currentDateKey(),
    val noSpendMarked: Boolean = false,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "receipts",
    indices = [Index(value = ["userId"])],
)
data class ReceiptRecord(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val merchant: String = "",
    val amount: Double = 0.0,
    val receiptDateLabel: String = "",
    val rawOcrText: String = "",
    val localImageUri: String = "",
    val storagePath: String = "",
    val transactionId: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "assistant_messages",
    indices = [Index(value = ["userId"])],
)
data class AssistantMessage(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val sender: String = "USER",
    val text: String = "",
    val offlineFallback: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

private val inrLocale = Locale("en", "IN")

fun formatInr(amount: Double, showDecimals: Boolean = false): String {
    val formatter = NumberFormat.getCurrencyInstance(inrLocale).apply {
        maximumFractionDigits = if (showDecimals) 2 else 0
        minimumFractionDigits = if (showDecimals) 2 else 0
    }
    return formatter.format(amount)
}

fun formatShortDate(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    return sdf.format(Date(millis))
}

fun formatDayMonth(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    return sdf.format(Date(millis))
}

fun currentMonthKey(timeMillis: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    return sdf.format(Date(timeMillis))
}

fun currentDateKey(timeMillis: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date(timeMillis))
}

fun monthStartMillis(timeMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance().apply {
        this.timeInMillis = timeMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun daysInMonth(timeMillis: Long = System.currentTimeMillis()): Int {
    val cal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun currentDayOfMonth(timeMillis: Long = System.currentTimeMillis()): Int {
    val cal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
    return cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
}

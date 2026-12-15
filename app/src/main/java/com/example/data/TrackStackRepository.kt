package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.auth.PasswordHasher
import com.example.data.local.TrackStackDao
import com.example.data.local.TrackStackDatabase
import com.example.domain.MoneyScoreBreakdown
import com.example.model.AssistantMessage
import com.example.model.CategoryBudget
import com.example.model.MoneyScoreRecord
import com.example.model.MonthlyBudget
import com.example.model.NoSpendDay
import com.example.model.ReceiptRecord
import com.example.model.SavingsContribution
import com.example.model.SavingsGoal
import com.example.model.SpendingAlert
import com.example.model.TransactionRecord
import com.example.model.TransactionSource
import com.example.model.TransactionType
import com.example.model.UserAccount
import com.example.model.UserProfile
import com.example.model.UserSettings
import com.example.model.currentMonthKey
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private const val TAG = "TrackStackRepo"

class TrackStackRepository(
    private val dao: TrackStackDao,
) {
    constructor(context: Context) : this(
        TrackStackDatabase.getInstance(context.applicationContext).dao()
    )

    suspend fun registerAccount(
        rawLoginId: String,
        rawDisplayName: String,
        password: String,
        confirmPassword: String,
    ): Result<UserAccount> = withContext(Dispatchers.IO) {
        try {
            val cleanLoginId = rawLoginId.trim().lowercase()
            if (cleanLoginId.length < 3 || cleanLoginId.any { it.isWhitespace() }) {
                return@withContext Result.failure(
                    IllegalArgumentException("User ID must be at least 3 characters with no spaces.")
                )
            }
            if (password.length < 6) {
                return@withContext Result.failure(
                    IllegalArgumentException("Password must be at least 6 characters.")
                )
            }
            if (password != confirmPassword) {
                return@withContext Result.failure(
                    IllegalArgumentException("Passwords do not match.")
                )
            }
            if (dao.getAccountByLoginId(cleanLoginId) != null) {
                return@withContext Result.failure(
                    IllegalStateException("This User ID already exists. Sign in or pick a different ID.")
                )
            }

            val uid = UUID.randomUUID().toString()
            val displayName = rawDisplayName.trim().take(80).ifBlank { rawLoginId.trim().take(40) }
            val salt = PasswordHasher.generateSaltBase64()
            val hash = PasswordHasher.hashPassword(password, salt)
            val now = System.currentTimeMillis()

            val account = UserAccount(
                userId = uid,
                loginId = cleanLoginId,
                displayName = displayName,
                passwordSalt = salt,
                passwordHash = hash,
                createdAtMillis = now,
            )
            val profile = UserProfile(
                id = uid,
                userId = uid,
                displayName = displayName,
                email = cleanLoginId,
                collegeName = "",
                monthlyPocketMoney = 0.0,
                currency = "INR",
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            val settings = UserSettings(
                id = uid,
                userId = uid,
                darkModeEnabled = true,
                ignoreEssentialsInNoSpend = true,
                alertsEnabled = true,
                apkDownloadUrl = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            )

            dao.registerUserAtomic(account, profile, settings)
            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register account", e)
            Result.failure(e)
        }
    }

    suspend fun authenticateAccount(
        rawLoginId: String,
        password: String,
    ): Result<UserAccount> = withContext(Dispatchers.IO) {
        try {
            val cleanLoginId = rawLoginId.trim().lowercase()
            if (cleanLoginId.isBlank() || password.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Enter both your User ID and Password.")
                )
            }
            val account = dao.getAccountByLoginId(cleanLoginId)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("No account found for \"$cleanLoginId\". Switch to Create Account to register.")
                )

            val valid = PasswordHasher.verifyPassword(password, account.passwordSalt, account.passwordHash)
            if (!valid) {
                return@withContext Result.failure(
                    IllegalArgumentException("Incorrect password for \"$cleanLoginId\".")
                )
            }
            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to authenticate account", e)
            Result.failure(e)
        }
    }

    suspend fun ensureUserBootstrap(uid: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val account = dao.getAccountByUserId(uid)
            if (dao.getProfileOnce(uid) == null) {
                dao.upsertProfile(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = account?.displayName ?: "Student",
                        email = account?.loginId ?: "",
                        collegeName = "",
                        monthlyPocketMoney = 0.0,
                        currency = "INR",
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                )
            }
            if (dao.getSettingsOnce(uid) == null) {
                dao.upsertSettings(
                    UserSettings(
                        id = uid,
                        userId = uid,
                        darkModeEnabled = true,
                        ignoreEssentialsInNoSpend = true,
                        alertsEnabled = true,
                        apkDownloadUrl = "",
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to ensure bootstrap", e)
            Result.failure(e)
        }
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = dao.observeProfile(uid)

    fun observeSettings(uid: String): Flow<UserSettings> =
        dao.observeSettings(uid).map { it ?: UserSettings(id = uid, userId = uid) }

    fun observeTransactions(uid: String): Flow<List<TransactionRecord>> =
        dao.observeTransactions(uid)

    fun observeMonthlyBudgets(uid: String): Flow<List<MonthlyBudget>> =
        dao.observeMonthlyBudgets(uid)

    fun observeCategoryBudgets(uid: String): Flow<List<CategoryBudget>> =
        dao.observeCategoryBudgets(uid)

    fun observeSavingsGoals(uid: String): Flow<List<SavingsGoal>> =
        dao.observeSavingsGoals(uid)

    fun observeSavingsContributions(uid: String): Flow<List<SavingsContribution>> =
        dao.observeSavingsContributions(uid)

    fun observeAlerts(uid: String): Flow<List<SpendingAlert>> =
        dao.observeAlerts(uid)

    fun observeMoneyScores(uid: String): Flow<List<MoneyScoreRecord>> =
        dao.observeMoneyScores(uid)

    fun observeNoSpendDays(uid: String): Flow<List<NoSpendDay>> =
        dao.observeNoSpendDays(uid)

    fun observeReceipts(uid: String): Flow<List<ReceiptRecord>> =
        dao.observeReceipts(uid)

    fun observeAssistantMessages(uid: String): Flow<List<AssistantMessage>> =
        dao.observeAssistantMessages(uid)

    suspend fun updateProfile(
        uid: String,
        displayName: String,
        collegeName: String,
        monthlyPocketMoney: Double,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = dao.getProfileOnce(uid)
            val now = System.currentTimeMillis()
            val updated = (existing ?: UserProfile(id = uid, userId = uid, createdAtMillis = now)).copy(
                displayName = displayName.trim().take(80).ifBlank { "Student" },
                collegeName = collegeName.trim().take(120),
                monthlyPocketMoney = monthlyPocketMoney.coerceIn(0.0, 10_000_000.0),
                updatedAtMillis = now,
            )
            dao.upsertProfile(updated)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update profile", e)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        uid: String,
        darkModeEnabled: Boolean,
        ignoreEssentialsInNoSpend: Boolean,
        alertsEnabled: Boolean,
        apkDownloadUrl: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = dao.getSettingsOnce(uid)
            val now = System.currentTimeMillis()
            val safeUrl = apkDownloadUrl?.trim()?.take(500)
            val updated = (existing ?: UserSettings(id = uid, userId = uid, createdAtMillis = now)).copy(
                darkModeEnabled = darkModeEnabled,
                ignoreEssentialsInNoSpend = ignoreEssentialsInNoSpend,
                alertsEnabled = alertsEnabled,
                apkDownloadUrl = safeUrl ?: existing?.apkDownloadUrl.orEmpty(),
                updatedAtMillis = now,
            )
            dao.upsertSettings(updated)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update settings", e)
            Result.failure(e)
        }
    }

    suspend fun saveTransaction(
        uid: String,
        existingId: String? = null,
        type: TransactionType,
        amount: Double,
        category: String,
        paymentMethod: String,
        description: String,
        merchant: String,
        dateMillis: Long,
        essential: Boolean,
        source: TransactionSource,
        receiptId: String? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            require(amount > 0.0 && amount <= 10_000_000.0) { "Amount must be greater than ₹0" }
            val now = System.currentTimeMillis()
            val txId = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val existing = if (existingId.isNullOrBlank()) null else dao.getTransactionOnce(uid, existingId)
            val record = TransactionRecord(
                id = txId,
                userId = uid,
                type = type.name,
                amount = amount,
                category = category.trim().take(40).ifBlank { "Other" },
                paymentMethod = paymentMethod.trim().take(40).ifBlank { "UPI" },
                description = description.trim().take(300),
                merchant = merchant.trim().take(120),
                dateMillis = dateMillis.coerceAtLeast(1L),
                essential = essential,
                receiptId = receiptId?.takeIf { it.isNotBlank() }?.take(128) ?: existing?.receiptId,
                source = source.name,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
            )
            dao.upsertTransaction(record)
            Result.success(txId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save transaction", e)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(uid: String, transactionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(transactionId.isNotBlank())
            dao.deleteTransaction(uid, transactionId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete transaction", e)
            Result.failure(e)
        }
    }

    suspend fun saveMonthlyBudget(
        uid: String,
        monthKey: String,
        pocketMoney: Double,
        totalLimit: Double,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val existing = dao.getMonthlyBudgetOnce(uid, monthKey)
            val record = MonthlyBudget(
                id = "${uid}_$monthKey",
                userId = uid,
                monthKey = monthKey,
                pocketMoney = pocketMoney.coerceIn(0.0, 10_000_000.0),
                totalLimit = totalLimit.coerceIn(0.0, 10_000_000.0),
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
            )
            dao.upsertMonthlyBudget(record)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save monthly budget", e)
            Result.failure(e)
        }
    }

    suspend fun saveCategoryBudget(
        uid: String,
        monthKey: String,
        category: String,
        limitAmount: Double,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val safeCat = category.trim().take(40)
            val id = "${uid}_${monthKey}_$safeCat"
            val now = System.currentTimeMillis()
            val existing = dao.getCategoryBudgetOnce(id)
            val record = CategoryBudget(
                id = id,
                userId = uid,
                monthKey = monthKey,
                category = safeCat,
                limitAmount = limitAmount.coerceIn(0.0, 10_000_000.0),
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
            )
            dao.upsertCategoryBudget(record)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save category budget", e)
            Result.failure(e)
        }
    }

    suspend fun createAlertIfAbsent(
        uid: String,
        monthKey: String,
        thresholdPercent: Long,
        title: String,
        message: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val id = "${uid}_${monthKey}_$thresholdPercent"
            if (dao.getAlertOnce(id) == null) {
                val now = System.currentTimeMillis()
                dao.upsertAlert(
                    SpendingAlert(
                        id = id,
                        userId = uid,
                        monthKey = monthKey,
                        thresholdPercent = thresholdPercent,
                        title = title.take(120),
                        message = message.take(400),
                        read = false,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create alert", e)
            Result.failure(e)
        }
    }

    suspend fun markAlertRead(uid: String, alertId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            dao.markAlertRead(uid, alertId, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to mark alert read", e)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(uid: String, alertId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            dao.deleteAlert(uid, alertId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete alert", e)
            Result.failure(e)
        }
    }

    suspend fun saveSavingsGoal(
        uid: String,
        existingId: String? = null,
        title: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDateLabel: String,
        badgeName: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotBlank()) { "Goal title cannot be empty" }
            require(targetAmount > 0.0) { "Target amount must be greater than ₹0" }
            val goalId = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val existing = if (existingId.isNullOrBlank()) null else dao.getSavingsGoalOnce(uid, existingId)
            val now = System.currentTimeMillis()
            val safeTarget = targetAmount.coerceIn(1.0, 10_000_000.0)
            val safeSaved = savedAmount.coerceIn(0.0, 10_000_000.0)
            dao.upsertSavingsGoal(
                SavingsGoal(
                    id = goalId,
                    userId = uid,
                    title = safeTitle,
                    targetAmount = safeTarget,
                    savedAmount = safeSaved,
                    targetDateLabel = targetDateLabel.trim().take(40),
                    badgeName = badgeName.trim().take(60).ifBlank { "Goal Starter" },
                    completed = safeSaved >= safeTarget,
                    createdAtMillis = existing?.createdAtMillis ?: now,
                    updatedAtMillis = now,
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save savings goal", e)
            Result.failure(e)
        }
    }

    suspend fun contributeToGoal(
        uid: String,
        goal: SavingsGoal,
        amount: Double,
        note: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(amount > 0.0) { "Contribution must be greater than ₹0" }
            val now = System.currentTimeMillis()
            val newSaved = (goal.savedAmount + amount).coerceAtMost(10_000_000.0)
            val updatedGoal = goal.copy(
                savedAmount = newSaved,
                completed = newSaved >= goal.targetAmount,
                updatedAtMillis = now,
            )
            val contribution = SavingsContribution(
                id = UUID.randomUUID().toString(),
                userId = uid,
                goalId = goal.id,
                goalTitle = goal.title.take(100),
                amount = amount,
                note = note.trim().take(200),
                createdAtMillis = now,
            )
            dao.contributeToGoalAtomic(updatedGoal, contribution)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to contribute to goal", e)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsGoal(uid: String, goalId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            dao.deleteSavingsGoal(uid, goalId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete savings goal", e)
            Result.failure(e)
        }
    }

    suspend fun toggleNoSpendDay(
        uid: String,
        dateKey: String,
        marked: Boolean,
        note: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val id = "${uid}_$dateKey"
            val existing = dao.getNoSpendDayOnce(id)
            val now = System.currentTimeMillis()
            dao.upsertNoSpendDay(
                NoSpendDay(
                    id = id,
                    userId = uid,
                    dateKey = dateKey,
                    noSpendMarked = marked,
                    note = note.trim().take(200),
                    createdAtMillis = existing?.createdAtMillis ?: now,
                    updatedAtMillis = now,
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle no-spend day", e)
            Result.failure(e)
        }
    }

    suspend fun saveMoneyScoreSnapshot(
        uid: String,
        breakdown: MoneyScoreBreakdown,
        dateKey: String = currentMonthKey(),
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val id = "${uid}_$dateKey"
            val existing = dao.getMoneyScoreOnce(id)
            val now = System.currentTimeMillis()
            dao.upsertMoneyScore(
                MoneyScoreRecord(
                    id = id,
                    userId = uid,
                    dateKey = dateKey,
                    score = breakdown.totalScore.toLong(),
                    tier = breakdown.tier,
                    budgetScore = breakdown.budgetScore.toLong(),
                    consistencyScore = breakdown.consistencyScore.toLong(),
                    savingsScore = breakdown.savingsScore.toLong(),
                    trackingScore = breakdown.trackingScore.toLong(),
                    noSpendScore = breakdown.noSpendScore.toLong(),
                    createdAtMillis = existing?.createdAtMillis ?: now,
                    updatedAtMillis = now,
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save money score snapshot", e)
            Result.failure(e)
        }
    }

    suspend fun saveReceiptAndTransaction(
        uid: String,
        merchant: String,
        amount: Double,
        category: String,
        paymentMethod: String,
        receiptDateLabel: String,
        rawOcrText: String,
        localImageUri: Uri?,
        essential: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(amount > 0.0) { "Amount must be greater than ₹0" }
            val now = System.currentTimeMillis()
            val receiptId = UUID.randomUUID().toString()
            val txId = UUID.randomUUID().toString()
            val safeMerchant = merchant.trim().take(120).ifBlank { "Scanned Merchant" }
            val receipt = ReceiptRecord(
                id = receiptId,
                userId = uid,
                merchant = safeMerchant,
                amount = amount,
                receiptDateLabel = receiptDateLabel.take(40),
                rawOcrText = rawOcrText.take(10_000),
                localImageUri = localImageUri?.toString()?.take(1000).orEmpty(),
                storagePath = "",
                transactionId = txId,
                createdAtMillis = now,
            )
            val tx = TransactionRecord(
                id = txId,
                userId = uid,
                type = TransactionType.EXPENSE.name,
                amount = amount,
                category = category.take(40),
                paymentMethod = paymentMethod.take(40),
                description = "Receipt: $safeMerchant".take(300),
                merchant = safeMerchant,
                dateMillis = now,
                essential = essential,
                receiptId = receiptId,
                source = TransactionSource.RECEIPT.name,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            dao.saveReceiptAndTransactionAtomic(receipt, tx)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save receipt and transaction", e)
            Result.failure(e)
        }
    }

    suspend fun saveAssistantMessage(
        uid: String,
        sender: String,
        text: String,
        offlineFallback: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val safeText = text.trim().take(12_000)
            if (safeText.isBlank()) return@withContext Result.success(Unit)
            dao.insertAssistantMessage(
                AssistantMessage(
                    id = UUID.randomUUID().toString(),
                    userId = uid,
                    conversationId = "conv_default",
                    sender = sender,
                    text = safeText,
                    offlineFallback = offlineFallback,
                    createdAtMillis = System.currentTimeMillis(),
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save assistant message", e)
            Result.failure(e)
        }
    }
}

package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.MoneyScoreBreakdown
import com.example.model.AssistantConversation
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
import com.example.model.UserProfile
import com.example.model.UserSettings
import com.example.model.currentMonthKey
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val TAG = "TrackStackRepo"

class TrackStackRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    suspend fun ensureUserBootstrap(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val profilePath = "users/$uid"
        return try {
            requireUserId(uid)
            val profileSnap = userDoc(uid).get().await()
            if (!profileSnap.exists()) {
                val displayName = user.displayName?.takeIf { it.isNotBlank() }?.take(80) ?: "Student"
                val email = user.email.orEmpty().take(160)
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "collegeName" to "",
                    "monthlyPocketMoney" to 0.0,
                    "currency" to "INR",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userDoc(uid).set(profilePayload).await()
            }

            val settingsRef = userDoc(uid).collection("settings").document("preferences")
            val settingsSnap = settingsRef.get().await()
            if (!settingsSnap.exists()) {
                val settingsPayload = mapOf(
                    "userId" to uid,
                    "darkModeEnabled" to true,
                    "ignoreEssentialsInNoSpend" to true,
                    "alertsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                settingsRef.set(settingsPayload).await()
            }

            val convRef = userDoc(uid).collection("assistant_conversations").document("conv_default")
            val convSnap = convRef.get().await()
            if (!convSnap.exists()) {
                convRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to "Budget Coach",
                        "lastMessagePreview" to "Ask me about your monthly spending or savings goals.",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    private fun <T> observeSubcollection(
        uid: String,
        collectionName: String,
        clazz: Class<T>,
    ): Flow<List<T>> = flow {
        requireUserId(uid)
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        requireUserId(uid)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(uid: String): Flow<UserSettings> = flow {
        requireUserId(uid)
        val path = "users/$uid/settings/preferences"
        emitAll(
            userDoc(uid).collection("settings").document("preferences").snapshots()
                .map { snap ->
                    snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserSettings(userId = uid)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(uid: String): Flow<List<TransactionRecord>> =
        observeSubcollection(uid, "transactions", TransactionRecord::class.java)
            .map { list -> list.sortedByDescending { it.dateMillis } }

    fun observeMonthlyBudgets(uid: String): Flow<List<MonthlyBudget>> =
        observeSubcollection(uid, "budgets", MonthlyBudget::class.java)

    fun observeCategoryBudgets(uid: String): Flow<List<CategoryBudget>> =
        observeSubcollection(uid, "category_budgets", CategoryBudget::class.java)

    fun observeSavingsGoals(uid: String): Flow<List<SavingsGoal>> =
        observeSubcollection(uid, "savings_goals", SavingsGoal::class.java)
            .map { list -> list.sortedBy { it.completed } }

    fun observeSavingsContributions(uid: String): Flow<List<SavingsContribution>> =
        observeSubcollection(uid, "savings_contributions", SavingsContribution::class.java)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeAlerts(uid: String): Flow<List<SpendingAlert>> =
        observeSubcollection(uid, "spending_alerts", SpendingAlert::class.java)
            .map { list -> list.sortedByDescending { it.thresholdPercent } }

    fun observeMoneyScores(uid: String): Flow<List<MoneyScoreRecord>> =
        observeSubcollection(uid, "money_scores", MoneyScoreRecord::class.java)
            .map { list -> list.sortedBy { it.dateKey } }

    fun observeNoSpendDays(uid: String): Flow<List<NoSpendDay>> =
        observeSubcollection(uid, "no_spend_days", NoSpendDay::class.java)
            .map { list -> list.sortedByDescending { it.dateKey } }

    fun observeReceipts(uid: String): Flow<List<ReceiptRecord>> =
        observeSubcollection(uid, "receipts", ReceiptRecord::class.java)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeAssistantMessages(uid: String): Flow<List<AssistantMessage>> =
        observeSubcollection(uid, "assistant_messages", AssistantMessage::class.java)
            .map { list -> list.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE } }

    suspend fun updateProfile(
        uid: String,
        displayName: String,
        collegeName: String,
        monthlyPocketMoney: Double,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            val safeName = displayName.trim().take(80).ifBlank { "Student" }
            val safeCollege = collegeName.trim().take(120)
            val safePocket = monthlyPocketMoney.coerceIn(0.0, 10_000_000.0)
            userDoc(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "collegeName" to safeCollege,
                    "monthlyPocketMoney" to safePocket,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        uid: String,
        darkModeEnabled: Boolean,
        ignoreEssentialsInNoSpend: Boolean,
        alertsEnabled: Boolean,
    ): Result<Unit> {
        val path = "users/$uid/settings/preferences"
        return try {
            requireUserId(uid)
            val docRef = userDoc(uid).collection("settings").document("preferences")
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "darkModeEnabled" to darkModeEnabled,
                        "ignoreEssentialsInNoSpend" to ignoreEssentialsInNoSpend,
                        "alertsEnabled" to alertsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "darkModeEnabled" to darkModeEnabled,
                        "ignoreEssentialsInNoSpend" to ignoreEssentialsInNoSpend,
                        "alertsEnabled" to alertsEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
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
    ): Result<String> {
        val collectionRef = userDoc(uid).collection("transactions")
        val docRef = if (existingId.isNullOrBlank()) collectionRef.document() else collectionRef.document(existingId)
        val path = docRef.path
        return try {
            requireUserId(uid)
            require(amount > 0.0 && amount <= 10_000_000.0) { "Amount must be greater than ₹0" }
            val safeCategory = category.trim().take(40).ifBlank { "Other" }
            val safePayment = paymentMethod.trim().take(40).ifBlank { "UPI" }
            val safeDesc = description.trim().take(300)
            val safeMerchant = merchant.trim().take(120)
            val safeDateMillis = dateMillis.coerceAtLeast(1L)

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "type" to type.name,
                    "amount" to amount,
                    "category" to safeCategory,
                    "paymentMethod" to safePayment,
                    "description" to safeDesc,
                    "merchant" to safeMerchant,
                    "dateMillis" to safeDateMillis,
                    "essential" to essential,
                    "receiptId" to receiptId?.takeIf { it.isNotBlank() }?.take(128),
                    "source" to source.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "type" to type.name,
                    "amount" to amount,
                    "category" to safeCategory,
                    "paymentMethod" to safePayment,
                    "description" to safeDesc,
                    "merchant" to safeMerchant,
                    "dateMillis" to safeDateMillis,
                    "essential" to essential,
                    "source" to source.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!receiptId.isNullOrBlank()) {
                    updateMap["receiptId"] = receiptId.take(128)
                }
                docRef.update(updateMap).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(uid: String, transactionId: String): Result<Unit> {
        val path = "users/$uid/transactions/$transactionId"
        return try {
            requireUserId(uid)
            require(transactionId.isNotBlank())
            userDoc(uid).collection("transactions").document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMonthlyBudget(
        uid: String,
        monthKey: String,
        pocketMoney: Double,
        totalLimit: Double,
    ): Result<Unit> {
        val path = "users/$uid/budgets/$monthKey"
        return try {
            requireUserId(uid)
            val docRef = userDoc(uid).collection("budgets").document(monthKey)
            val snap = docRef.get().await()
            val safePocket = pocketMoney.coerceIn(0.0, 10_000_000.0)
            val safeLimit = totalLimit.coerceIn(0.0, 10_000_000.0)
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "pocketMoney" to safePocket,
                        "totalLimit" to safeLimit,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "pocketMoney" to safePocket,
                        "totalLimit" to safeLimit,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCategoryBudget(
        uid: String,
        monthKey: String,
        category: String,
        limitAmount: Double,
    ): Result<Unit> {
        val safeCat = category.trim().take(40)
        val docId = "${monthKey}_$safeCat"
        val path = "users/$uid/category_budgets/$docId"
        return try {
            requireUserId(uid)
            val docRef = userDoc(uid).collection("category_budgets").document(docId)
            val snap = docRef.get().await()
            val safeLimit = limitAmount.coerceIn(0.0, 10_000_000.0)
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "limitAmount" to safeLimit,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "category" to safeCat,
                        "limitAmount" to safeLimit,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createAlertIfAbsent(
        uid: String,
        monthKey: String,
        thresholdPercent: Long,
        title: String,
        message: String,
    ): Result<Unit> {
        val docId = "${monthKey}_$thresholdPercent"
        val path = "users/$uid/spending_alerts/$docId"
        return try {
            requireUserId(uid)
            val docRef = userDoc(uid).collection("spending_alerts").document(docId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "thresholdPercent" to thresholdPercent,
                        "title" to title.take(120),
                        "message" to message.take(400),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAlertRead(uid: String, alertId: String): Result<Unit> {
        val path = "users/$uid/spending_alerts/$alertId"
        return try {
            requireUserId(uid)
            userDoc(uid).collection("spending_alerts").document(alertId).update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(uid: String, alertId: String): Result<Unit> {
        val path = "users/$uid/spending_alerts/$alertId"
        return try {
            requireUserId(uid)
            userDoc(uid).collection("spending_alerts").document(alertId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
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
    ): Result<Unit> {
        val col = userDoc(uid).collection("savings_goals")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        val path = docRef.path
        return try {
            requireUserId(uid)
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotBlank()) { "Goal title cannot be empty" }
            require(targetAmount > 0.0) { "Target amount must be greater than ₹0" }
            val completed = savedAmount >= targetAmount
            if (existingId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "targetAmount" to targetAmount.coerceIn(1.0, 10_000_000.0),
                        "savedAmount" to savedAmount.coerceIn(0.0, 10_000_000.0),
                        "targetDateLabel" to targetDateLabel.trim().take(40),
                        "badgeName" to badgeName.trim().take(60).ifBlank { "Goal Starter" },
                        "completed" to completed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "targetAmount" to targetAmount.coerceIn(1.0, 10_000_000.0),
                        "savedAmount" to savedAmount.coerceIn(0.0, 10_000_000.0),
                        "targetDateLabel" to targetDateLabel.trim().take(40),
                        "badgeName" to badgeName.trim().take(60).ifBlank { "Goal Starter" },
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun contributeToGoal(
        uid: String,
        goal: SavingsGoal,
        amount: Double,
        note: String,
    ): Result<Unit> {
        val goalRef = userDoc(uid).collection("savings_goals").document(goal.id)
        val contribRef = userDoc(uid).collection("savings_contributions").document()
        return try {
            requireUserId(uid)
            require(amount > 0.0) { "Contribution must be greater than ₹0" }
            val newSaved = (goal.savedAmount + amount).coerceAtMost(10_000_000.0)
            val completed = newSaved >= goal.targetAmount
            val batch = db.batch()
            batch.update(
                goalRef,
                mapOf(
                    "savedAmount" to newSaved,
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                contribRef,
                mapOf(
                    "userId" to uid,
                    "goalId" to goal.id,
                    "goalTitle" to goal.title.take(100),
                    "amount" to amount,
                    "note" to note.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, goalRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsGoal(uid: String, goalId: String): Result<Unit> {
        val path = "users/$uid/savings_goals/$goalId"
        return try {
            requireUserId(uid)
            userDoc(uid).collection("savings_goals").document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleNoSpendDay(
        uid: String,
        dateKey: String,
        marked: Boolean,
        note: String,
    ): Result<Unit> {
        val path = "users/$uid/no_spend_days/$dateKey"
        return try {
            requireUserId(uid)
            val docRef = userDoc(uid).collection("no_spend_days").document(dateKey)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "noSpendMarked" to marked,
                        "note" to note.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "noSpendMarked" to marked,
                        "note" to note.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMoneyScoreSnapshot(
        uid: String,
        breakdown: MoneyScoreBreakdown,
        dateKey: String = currentMonthKey(),
    ): Result<Unit> {
        val path = "users/$uid/money_scores/$dateKey"
        return try {
            requireUserId(uid)
            val docRef = userDoc(uid).collection("money_scores").document(dateKey)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "score" to breakdown.totalScore.toLong(),
                        "tier" to breakdown.tier,
                        "budgetScore" to breakdown.budgetScore.toLong(),
                        "consistencyScore" to breakdown.consistencyScore.toLong(),
                        "savingsScore" to breakdown.savingsScore.toLong(),
                        "trackingScore" to breakdown.trackingScore.toLong(),
                        "noSpendScore" to breakdown.noSpendScore.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "score" to breakdown.totalScore.toLong(),
                        "tier" to breakdown.tier,
                        "budgetScore" to breakdown.budgetScore.toLong(),
                        "consistencyScore" to breakdown.consistencyScore.toLong(),
                        "savingsScore" to breakdown.savingsScore.toLong(),
                        "trackingScore" to breakdown.trackingScore.toLong(),
                        "noSpendScore" to breakdown.noSpendScore.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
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
    ): Result<Unit> {
        val receiptRef = userDoc(uid).collection("receipts").document()
        val txRef = userDoc(uid).collection("transactions").document()
        return try {
            requireUserId(uid)
            require(amount > 0.0) { "Amount must be greater than ₹0" }
            var storagePath = ""
            if (localImageUri != null) {
                storagePath = try {
                    val ref = Firebase.storage.reference.child("receipts/$uid/${receiptRef.id}.jpg")
                    ref.putFile(localImageUri).await()
                    ref.path
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Firebase Storage bucket unavailable; saving receipt metadata in Firestore.", e)
                    ""
                }
            }

            val safeMerchant = merchant.trim().take(120).ifBlank { "Scanned Merchant" }
            val batch = db.batch()
            batch.set(
                receiptRef,
                mapOf(
                    "userId" to uid,
                    "merchant" to safeMerchant,
                    "amount" to amount,
                    "receiptDateLabel" to receiptDateLabel.take(40),
                    "rawOcrText" to rawOcrText.take(10000),
                    "localImageUri" to (localImageUri?.toString()?.take(1000) ?: ""),
                    "storagePath" to storagePath.take(500),
                    "transactionId" to txRef.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.EXPENSE.name,
                    "amount" to amount,
                    "category" to category.take(40),
                    "paymentMethod" to paymentMethod.take(40),
                    "description" to "Receipt: $safeMerchant".take(300),
                    "merchant" to safeMerchant,
                    "dateMillis" to System.currentTimeMillis(),
                    "essential" to essential,
                    "receiptId" to receiptRef.id,
                    "source" to TransactionSource.RECEIPT.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, receiptRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveAssistantMessage(
        uid: String,
        sender: String,
        text: String,
        offlineFallback: Boolean,
    ): Result<Unit> {
        val msgRef = userDoc(uid).collection("assistant_messages").document()
        val convRef = userDoc(uid).collection("assistant_conversations").document("conv_default")
        return try {
            requireUserId(uid)
            val safeText = text.trim().take(12000)
            if (safeText.isBlank()) return Result.success(Unit)
            msgRef.set(
                mapOf(
                    "userId" to uid,
                    "conversationId" to "conv_default",
                    "sender" to sender,
                    "text" to safeText,
                    "offlineFallback" to offlineFallback,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val convSnap = convRef.get().await()
            if (convSnap.exists()) {
                convRef.update(
                    mapOf(
                        "lastMessagePreview" to safeText.take(280),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }
}

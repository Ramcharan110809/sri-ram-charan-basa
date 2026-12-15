package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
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
import com.example.model.UserAccount
import com.example.model.UserProfile
import com.example.model.UserSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackStackDao {
    @Query("SELECT * FROM user_accounts WHERE loginId = :normalizedLoginId LIMIT 1")
    suspend fun getAccountByLoginId(normalizedLoginId: String): UserAccount?

    @Query("SELECT * FROM user_accounts WHERE userId = :uid LIMIT 1")
    suspend fun getAccountByUserId(uid: String): UserAccount?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: UserAccount)

    @Query("SELECT * FROM user_profiles WHERE userId = :uid LIMIT 1")
    fun observeProfile(uid: String): Flow<UserProfile?>

    @Query("SELECT * FROM user_profiles WHERE userId = :uid LIMIT 1")
    suspend fun getProfileOnce(uid: String): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfile)

    @Query("SELECT * FROM user_settings WHERE userId = :uid LIMIT 1")
    fun observeSettings(uid: String): Flow<UserSettings?>

    @Query("SELECT * FROM user_settings WHERE userId = :uid LIMIT 1")
    suspend fun getSettingsOnce(uid: String): UserSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettings)

    @Query("SELECT * FROM transactions WHERE userId = :uid ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeTransactions(uid: String): Flow<List<TransactionRecord>>

    @Query("SELECT * FROM transactions WHERE userId = :uid AND id = :txId LIMIT 1")
    suspend fun getTransactionOnce(uid: String, txId: String): TransactionRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(transaction: TransactionRecord)

    @Query("DELETE FROM transactions WHERE userId = :uid AND id = :txId")
    suspend fun deleteTransaction(uid: String, txId: String)

    @Query("SELECT * FROM monthly_budgets WHERE userId = :uid ORDER BY monthKey DESC")
    fun observeMonthlyBudgets(uid: String): Flow<List<MonthlyBudget>>

    @Query("SELECT * FROM monthly_budgets WHERE userId = :uid AND monthKey = :monthKey LIMIT 1")
    suspend fun getMonthlyBudgetOnce(uid: String, monthKey: String): MonthlyBudget?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonthlyBudget(budget: MonthlyBudget)

    @Query("SELECT * FROM category_budgets WHERE userId = :uid")
    fun observeCategoryBudgets(uid: String): Flow<List<CategoryBudget>>

    @Query("SELECT * FROM category_budgets WHERE id = :id LIMIT 1")
    suspend fun getCategoryBudgetOnce(id: String): CategoryBudget?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryBudget(budget: CategoryBudget)

    @Query("SELECT * FROM savings_goals WHERE userId = :uid ORDER BY completed ASC, createdAtMillis DESC")
    fun observeSavingsGoals(uid: String): Flow<List<SavingsGoal>>

    @Query("SELECT * FROM savings_goals WHERE userId = :uid AND id = :goalId LIMIT 1")
    suspend fun getSavingsGoalOnce(uid: String, goalId: String): SavingsGoal?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavingsGoal(goal: SavingsGoal)

    @Query("DELETE FROM savings_goals WHERE userId = :uid AND id = :goalId")
    suspend fun deleteSavingsGoal(uid: String, goalId: String)

    @Query("SELECT * FROM savings_contributions WHERE userId = :uid ORDER BY createdAtMillis DESC")
    fun observeSavingsContributions(uid: String): Flow<List<SavingsContribution>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsContribution(contribution: SavingsContribution)

    @Query("SELECT * FROM spending_alerts WHERE userId = :uid ORDER BY thresholdPercent DESC")
    fun observeAlerts(uid: String): Flow<List<SpendingAlert>>

    @Query("SELECT * FROM spending_alerts WHERE id = :id LIMIT 1")
    suspend fun getAlertOnce(id: String): SpendingAlert?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(alert: SpendingAlert)

    @Query("UPDATE spending_alerts SET read = 1, updatedAtMillis = :updatedAt WHERE userId = :uid AND id = :alertId")
    suspend fun markAlertRead(uid: String, alertId: String, updatedAt: Long)

    @Query("DELETE FROM spending_alerts WHERE userId = :uid AND id = :alertId")
    suspend fun deleteAlert(uid: String, alertId: String)

    @Query("SELECT * FROM money_scores WHERE userId = :uid ORDER BY dateKey ASC")
    fun observeMoneyScores(uid: String): Flow<List<MoneyScoreRecord>>

    @Query("SELECT * FROM money_scores WHERE id = :id LIMIT 1")
    suspend fun getMoneyScoreOnce(id: String): MoneyScoreRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMoneyScore(record: MoneyScoreRecord)

    @Query("SELECT * FROM no_spend_days WHERE userId = :uid ORDER BY dateKey DESC")
    fun observeNoSpendDays(uid: String): Flow<List<NoSpendDay>>

    @Query("SELECT * FROM no_spend_days WHERE id = :id LIMIT 1")
    suspend fun getNoSpendDayOnce(id: String): NoSpendDay?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNoSpendDay(day: NoSpendDay)

    @Query("SELECT * FROM receipts WHERE userId = :uid ORDER BY createdAtMillis DESC")
    fun observeReceipts(uid: String): Flow<List<ReceiptRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptRecord)

    @Query("SELECT * FROM assistant_messages WHERE userId = :uid ORDER BY createdAtMillis ASC")
    fun observeAssistantMessages(uid: String): Flow<List<AssistantMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssistantMessage(message: AssistantMessage)

    @Transaction
    suspend fun contributeToGoalAtomic(updatedGoal: SavingsGoal, contribution: SavingsContribution) {
        upsertSavingsGoal(updatedGoal)
        insertSavingsContribution(contribution)
    }

    @Transaction
    suspend fun saveReceiptAndTransactionAtomic(receipt: ReceiptRecord, transaction: TransactionRecord) {
        insertReceipt(receipt)
        upsertTransaction(transaction)
    }

    @Transaction
    suspend fun registerUserAtomic(
        account: UserAccount,
        profile: UserProfile,
        settings: UserSettings,
    ) {
        insertAccount(account)
        upsertProfile(profile)
        upsertSettings(settings)
    }
}

@Database(
    entities = [
        UserAccount::class,
        UserProfile::class,
        UserSettings::class,
        TransactionRecord::class,
        MonthlyBudget::class,
        CategoryBudget::class,
        SavingsGoal::class,
        SavingsContribution::class,
        SpendingAlert::class,
        MoneyScoreRecord::class,
        NoSpendDay::class,
        ReceiptRecord::class,
        AssistantMessage::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TrackStackDatabase : RoomDatabase() {
    abstract fun dao(): TrackStackDao

    companion object {
        @Volatile
        private var INSTANCE: TrackStackDatabase? = null

        fun getInstance(context: Context): TrackStackDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrackStackDatabase::class.java,
                    "trackstack_local.db",
                ).build().also { INSTANCE = it }
            }
    }
}

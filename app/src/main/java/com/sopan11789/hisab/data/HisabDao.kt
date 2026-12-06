package com.sopan11789.hisab.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface HisabDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionIgnoreDuplicate(tx: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(tx: TransactionEntity)

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT 150")
    fun observeRecentTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'DEBIT' AND category NOT IN ('SHARES_MF', 'INVESTMENT') AND timestamp >= :startOfDay")
    fun observeTodaySpendOnly(startOfDay: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'DEBIT' AND category NOT IN ('SHARES_MF', 'INVESTMENT') AND timestamp >= :startOfMonth")
    fun observeMonthSpendOnly(startOfMonth: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'DEBIT' AND category IN ('SHARES_MF', 'INVESTMENT') AND timestamp >= :startOfMonth")
    fun observeMonthInvested(startOfMonth: Long): Flow<Double>

    @Query("SELECT category, SUM(amount) as total FROM transactions WHERE type = 'DEBIT' AND timestamp >= :startOfMonth GROUP BY category ORDER BY total DESC")
    fun observeMonthlyCategoryTotals(startOfMonth: Long): Flow<List<CategoryTotal>>

    @Query("SELECT COUNT(*) FROM transactions WHERE type = 'DEBIT' AND normalizedKey = :merchant AND amount BETWEEN :minAmt AND :maxAmt")
    suspend fun countMatchingMerchantDebits(merchant: String, minAmt: Double, maxAmt: Double): Int

    @Upsert
    suspend fun upsertSubscription(sub: SubscriptionEntity)

    @Query("SELECT * FROM subscriptions WHERE isActive = 1 ORDER BY nextExpectedAt ASC")
    fun observeActiveSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("DELETE FROM subscriptions WHERE normalizedMerchant = :key")
    suspend fun removeSubscription(key: String)
}

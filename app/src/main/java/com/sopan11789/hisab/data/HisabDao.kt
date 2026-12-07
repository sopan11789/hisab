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

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM subscriptions")
    suspend fun clearAllSubscriptions()

    @Query("SELECT * FROM transactions WHERE type = :txType AND timestamp >= :startMs AND timestamp < :endMs ORDER BY timestamp DESC")
    fun observeTransactionsByTypeInRange(txType: TxType, startMs: Long, endMs: Long): Flow<List<TransactionEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'DEBIT' AND timestamp >= :startOfDay")
    fun observeTodaySpendOnly(startOfDay: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = :txType AND timestamp >= :startMs AND timestamp < :endMs")
    fun observeMonthTotalByTypeInRange(txType: TxType, startMs: Long, endMs: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'DEBIT' AND category IN ('SHARES_MF', 'INVESTMENT') AND timestamp >= :startMs AND timestamp < :endMs")
    fun observeMonthInvestedInRange(startMs: Long, endMs: Long): Flow<Double>

    @Query("SELECT category, SUM(amount) as total FROM transactions WHERE type = :txType AND timestamp >= :startMs AND timestamp < :endMs GROUP BY category ORDER BY total DESC")
    fun observeCategoryTotalsByTypeInRange(txType: TxType, startMs: Long, endMs: Long): Flow<List<CategoryTotal>>

    @Query("SELECT COUNT(*) FROM transactions WHERE type = 'DEBIT' AND normalizedKey = :merchant AND amount BETWEEN :minAmt AND :maxAmt")
    suspend fun countMatchingMerchantDebits(merchant: String, minAmt: Double, maxAmt: Double): Int

    @Upsert
    suspend fun upsertSubscription(sub: SubscriptionEntity)

    @Query("SELECT * FROM subscriptions WHERE isActive = 1 ORDER BY nextExpectedAt ASC")
    fun observeActiveSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("DELETE FROM subscriptions WHERE normalizedMerchant = :key")
    suspend fun removeSubscription(key: String)
}

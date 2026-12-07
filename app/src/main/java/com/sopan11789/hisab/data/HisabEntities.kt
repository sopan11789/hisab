package com.sopan11789.hisab.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TxType {
    DEBIT,
    CREDIT,
    SELF_TRANSFER
}

enum class TxCategory(val label: String, val emoji: String) {
    GROCERIES("Groceries", "🛒"),
    FOOD("Food & Dining", "🍔"),
    SHOPPING("Shopping", "🛍️"),
    BILLS("Bills & Recharge", "⚡"),
    HEALTH("Health & Medical", "🏥"),
    EDUCATION("Education", "📚"),
    EMI("EMI & Loans", "🏦"),
    SUBSCRIPTION("Subscriptions", "🔄"),
    SHARES_MF("Shares & Mutual Funds", "📈"),
    INVESTMENT("Other Investments", "💎"),
    TRANSFER("Transfer / Sent", "💸"),
    OTHER("General & Cash", "💸")
}

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["dedupHash"], unique = true)]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val merchant: String,
    val normalizedKey: String,
    val type: TxType,
    val category: TxCategory,
    val sourceApp: String,
    val rawSnippet: String,
    val timestamp: Long,
    val dedupHash: String,
    val isSubscription: Boolean = false
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val normalizedMerchant: String,
    val displayName: String,
    val amount: Double,
    val lastChargedAt: Long,
    val nextExpectedAt: Long,
    val isActive: Boolean = true
)

data class CategoryTotal(
    val category: TxCategory,
    val total: Double
)

package com.sopan11789.hisab.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TxType {
    DEBIT,
    CREDIT,
    SELF_TRANSFER
}

enum class TxBucket {
    DAILY_SPEND,
    FIXED_EMI,
    WEALTH
}

enum class TxCategory(
    val label: String,
    val emoji: String,
    val bucket: TxBucket,
    val colorHex: Long
) {
    GROCERIES("Groceries", "🛒", TxBucket.DAILY_SPEND, 0xFF2E7D32),
    FOOD("Food & Dining", "🍲", TxBucket.DAILY_SPEND, 0xFFE65100),
    FUN("Fun & Entertainment", "🎬", TxBucket.DAILY_SPEND, 0xFF8E24AA),
    TRAVEL("Travel & Fuel", "⛽", TxBucket.DAILY_SPEND, 0xFF0277BD),
    SHOPPING("Shopping", "🛍️", TxBucket.DAILY_SPEND, 0xFFD81B60),
    BILLS("Bills & Recharge", "⚡", TxBucket.DAILY_SPEND, 0xFF00838F),
    EDUCATION("Education & Courses", "📚", TxBucket.DAILY_SPEND, 0xFF3949AB),
    HEALTH("Medical & Health", "💊", TxBucket.DAILY_SPEND, 0xFFC62828),
    SUBSCRIPTION("Subscriptions", "🔄", TxBucket.DAILY_SPEND, 0xFF5E35B1),
    EMI("EMI & Loans", "🏦", TxBucket.FIXED_EMI, 0xFF455A64),
    INVESTMENT("Investment & Gold", "🪙", TxBucket.WEALTH, 0xFF0F6B58),
    SHARES_MF("Shares & Mutual Funds", "📈", TxBucket.WEALTH, 0xFF1565C0),
    OTHER("General & Cash", "💸", TxBucket.DAILY_SPEND, 0xFF6D4C41)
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
    val cycleDays: Int = 30,
    val isActive: Boolean = true
)

data class CategoryTotal(
    val category: TxCategory,
    val total: Double
)

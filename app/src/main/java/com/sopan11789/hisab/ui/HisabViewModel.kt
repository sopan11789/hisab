package com.sopan11789.hisab.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sopan11789.hisab.data.*
import com.sopan11789.hisab.parser.HisabNotificationService
import com.sopan11789.hisab.parser.TransactionParser
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.max

data class HisabUiState(
    val monthlyBudget: Double = 15000.0,
    val spentToday: Double = 0.0,
    val spentThisMonth: Double = 0.0,
    val investedThisMonth: Double = 0.0,
    val safeToSpendToday: Double = 500.0,
    val daysLeftInMonth: Int = 15,
    val isOverMonthlyBudget: Boolean = false,
    val overBudgetAmount: Double = 0.0,
    val isListenerEnabled: Boolean = false,
    val selectedFilterCategory: TxCategory? = null,
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList()
)

class HisabViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("hisab_prefs", Context.MODE_PRIVATE)
    private val dao = HisabDatabase.getInstance(application).hisabDao()

    private val _monthlyBudget = MutableStateFlow(prefs.getFloat("monthly_budget", 15000f).toDouble())
    private val _listenerEnabled = MutableStateFlow(checkNotificationAccess(application))
    private val _selectedCategory = MutableStateFlow<TxCategory?>(null)

    private val startOfTodayMs: Long
        get() = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val startOfMonthMs: Long
        get() = LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val uiState: StateFlow<HisabUiState> = combine(
        _monthlyBudget,
        dao.observeTodaySpendOnly(startOfTodayMs),
        dao.observeMonthSpendOnly(startOfMonthMs),
        dao.observeMonthInvested(startOfMonthMs),
        dao.observeMonthlyCategoryTotals(startOfMonthMs),
        dao.observeRecentTransactions(),
        dao.observeActiveSubscriptions(),
        _listenerEnabled,
        _selectedCategory
    ) { values ->
        val budget = values[0] as Double
        val todaySpent = values[1] as Double
        val monthSpent = values[2] as Double
        val monthInvested = values[3] as Double
        @Suppress("UNCHECKED_CAST")
        val catTotals = values[4] as List<CategoryTotal>
        @Suppress("UNCHECKED_CAST")
        val allTxs = values[5] as List<TransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val subs = values[6] as List<SubscriptionEntity>
        val enabled = values[7] as Boolean
        val filterCat = values[8] as TxCategory?

        val filteredTxs = if (filterCat == null) allTxs else allTxs.filter { it.category == filterCat }

        val today = LocalDate.now()
        val totalDays = YearMonth.from(today).lengthOfMonth()
        val remainingDaysIncludingToday = max(1, totalDays - today.dayOfMonth + 1)

        val spentBeforeToday = max(0.0, monthSpent - todaySpent)
        val remainingAtStartOfToday = budget - spentBeforeToday
        val dailyAllowance = max(0.0, remainingAtStartOfToday / remainingDaysIncludingToday)
        val safeLeftToday = max(0.0, dailyAllowance - todaySpent)

        HisabUiState(
            monthlyBudget = budget,
            spentToday = todaySpent,
            spentThisMonth = monthSpent,
            investedThisMonth = monthInvested,
            safeToSpendToday = safeLeftToday,
            daysLeftInMonth = remainingDaysIncludingToday,
            isOverMonthlyBudget = monthSpent > budget,
            overBudgetAmount = max(0.0, monthSpent - budget),
            isListenerEnabled = enabled,
            selectedFilterCategory = filterCat,
            categoryTotals = catTotals,
            transactions = filteredTxs,
            subscriptions = subs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HisabUiState())

    fun selectFilterCategory(category: TxCategory?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun refreshPermissionStatus() {
        _listenerEnabled.value = checkNotificationAccess(getApplication())
    }

    fun updateMonthlyBudget(newBudget: Double) {
        if (newBudget > 0) {
            prefs.edit().putFloat("monthly_budget", newBudget.toFloat()).apply()
            _monthlyBudget.value = newBudget
        }
    }

    fun addManualExpense(amount: Double, merchant: String, category: TxCategory) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cleanMerchant = merchant.trim().ifBlank { category.label }
            dao.insertTransactionIgnoreDuplicate(
                TransactionEntity(
                    amount = amount,
                    merchant = cleanMerchant,
                    normalizedKey = TransactionParser.normalizeMerchant(cleanMerchant),
                    type = TxType.DEBIT,
                    category = category,
                    sourceApp = "Manual",
                    rawSnippet = "Manual entry",
                    timestamp = now,
                    dedupHash = "manual_${now}_$amount"
                )
            )
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch { dao.deleteTransaction(tx) }
    }

    fun updateTransactionCategory(tx: TransactionEntity, category: TxCategory) {
        viewModelScope.launch { dao.updateTransaction(tx.copy(category = category)) }
    }

    fun simulateSampleUpiAlert() {
        viewModelScope.launch {
            val samples = listOf(
                Triple("Paid to Blinkit", "₹340.00 paid via UPI to Blinkit Groceries", "GPay"),
                Triple("Paid to BookMyShow", "Sent ₹520.00 to BookMyShow Entertainment", "PhonePe"),
                Triple("Paid to Udemy", "₹499.00 debited for Udemy Course", "HDFC"),
                Triple("Bajaj Finance EMI", "₹2,450.00 debited towards Bajaj Finance EMI", "ICICI"),
                Triple("Zerodha Broking", "₹5,000.00 paid to Zerodha Mutual Fund SIP", "GPay")
            )
            val pick = samples.random()
            val now = System.currentTimeMillis()
            val parsed = TransactionParser.parse(pick.first, pick.second, now) ?: return@launch
            val now = System.currentTimeMillis()
            dao.insertTransactionIgnoreDuplicate(
                TransactionEntity(
                    amount = parsed.amount,
                    merchant = parsed.merchant,
                    normalizedKey = parsed.normalizedKey,
                    type = parsed.type,
                    category = parsed.category,
                    sourceApp = pick.third,
                    rawSnippet = pick.second,
                    timestamp = now,
                    dedupHash = "sim_${now}_${parsed.amount}",
                    isSubscription = parsed.isKnownSubscription
                )
            )
            if (parsed.isKnownSubscription) {
                dao.upsertSubscription(
                    SubscriptionEntity(
                        normalizedMerchant = parsed.normalizedKey,
                        displayName = parsed.merchant,
                        amount = parsed.amount,
                        lastChargedAt = now,
                        nextExpectedAt = now + (27L * 24 * 60 * 60 * 1000)
                    )
                )
            }
        }
    }

    private fun checkNotificationAccess(context: Context): Boolean {
        val cn = ComponentName(context, HisabNotificationService::class.java)
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return flat?.contains(cn.flattenToString()) == true
    }
}

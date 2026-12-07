package com.sopan11789.hisab.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sopan11789.hisab.data.*
import com.sopan11789.hisab.parser.HisabNotificationService
import com.sopan11789.hisab.parser.TransactionParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

data class HisabUiState(
    val selectedMonthLabel: String = "",
    val selectedTxType: TxType = TxType.DEBIT,
    val isCurrentMonth: Boolean = true,
    val canGoNextMonth: Boolean = false,
    val monthlyBudget: Double = 15000.0,
    val spentToday: Double = 0.0,
    val spentThisMonth: Double = 0.0,
    val gainedThisMonth: Double = 0.0,
    val investedThisMonth: Double = 0.0,
    val safeToSpendToday: Double = 500.0,
    val daysLeftInMonth: Int = 15,
    val isOverMonthlyBudget: Boolean = false,
    val overBudgetAmount: Double = 0.0,
    val isListenerEnabled: Boolean = false,
    val isSmsPermissionGranted: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncMessage: String? = null,
    val selectedFilterCategory: TxCategory? = null,
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class HisabViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("hisab_prefs", Context.MODE_PRIVATE)
    private val dao = HisabDatabase.getInstance(application).hisabDao()

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _selectedTxType = MutableStateFlow(TxType.DEBIT)
    private val _monthlyBudget = MutableStateFlow(prefs.getFloat("monthly_budget", 15000f).toDouble())
    private val _listenerEnabled = MutableStateFlow(checkNotificationAccess(application))
    private val _smsGranted = MutableStateFlow(checkSmsPermission(application))
    private val _selectedCategory = MutableStateFlow<TxCategory?>(null)
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncMessage = MutableStateFlow<String?>(null)

    private val monthFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())

    private val startOfTodayMs: Long
        get() = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun monthRangeMs(ym: YearMonth): Pair<Long, Long> {
        val zone = ZoneId.systemDefault()
        val start = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start to end
    }

    private data class MonthBundle(
        val debitTotal: Double,
        val creditTotal: Double,
        val investedTotal: Double,
        val categories: List<CategoryTotal>,
        val txs: List<TransactionEntity>
    )

    private val monthDataFlow = combine(_selectedMonth, _selectedTxType) { ym, txType -> ym to txType }
        .flatMapLatest { (ym, txType) ->
            val (startMs, endMs) = monthRangeMs(ym)
            combine(
                dao.observeMonthTotalByTypeInRange(TxType.DEBIT, startMs, endMs),
                dao.observeMonthTotalByTypeInRange(TxType.CREDIT, startMs, endMs),
                dao.observeMonthInvestedInRange(startMs, endMs),
                dao.observeCategoryTotalsByTypeInRange(txType, startMs, endMs),
                dao.observeTransactionsByTypeInRange(txType, startMs, endMs)
            ) { debitSum, creditSum, invested, cats, txs ->
                MonthBundle(debitSum, creditSum, invested, cats, txs)
            }
        }

    val uiState: StateFlow<HisabUiState> = combine(
        _selectedMonth,
        _selectedTxType,
        _monthlyBudget,
        dao.observeTodaySpendOnly(startOfTodayMs),
        monthDataFlow,
        dao.observeActiveSubscriptions(),
        _listenerEnabled,
        _smsGranted,
        _selectedCategory,
        _isSyncing,
        _lastSyncMessage
    ) { values ->
        val ym = values[0] as YearMonth
        val txType = values[1] as TxType
        val budget = values[2] as Double
        val todaySpent = values[3] as Double
        val bundle = values[4] as MonthBundle
        @Suppress("UNCHECKED_CAST")
        val subs = values[5] as List<SubscriptionEntity>
        val listenerOk = values[6] as Boolean
        val smsOk = values[7] as Boolean
        val filterCat = values[8] as TxCategory?
        val syncing = values[9] as Boolean
        val syncMsg = values[10] as String?

        val filteredTxs = if (filterCat == null) bundle.txs else bundle.txs.filter { it.category == filterCat }

        val currentYm = YearMonth.now()
        val isCurrent = ym == currentYm
        val today = LocalDate.now()
        val totalDays = ym.lengthOfMonth()
        val remainingDaysIncludingToday = if (isCurrent) max(1, totalDays - today.dayOfMonth + 1) else totalDays

        val spentBeforeToday = if (isCurrent) max(0.0, bundle.debitTotal - todaySpent) else bundle.debitTotal
        val remainingAtStartOfToday = budget - spentBeforeToday
        val dailyAllowance = max(0.0, remainingAtStartOfToday / remainingDaysIncludingToday)
        val safeLeftToday = if (isCurrent) max(0.0, dailyAllowance - todaySpent) else max(0.0, budget - bundle.debitTotal)

        HisabUiState(
            selectedMonthLabel = ym.format(monthFormatter),
            selectedTxType = txType,
            isCurrentMonth = isCurrent,
            canGoNextMonth = ym.isBefore(currentYm),
            monthlyBudget = budget,
            spentToday = todaySpent,
            spentThisMonth = bundle.debitTotal,
            gainedThisMonth = bundle.creditTotal,
            investedThisMonth = bundle.investedTotal,
            safeToSpendToday = safeLeftToday,
            daysLeftInMonth = remainingDaysIncludingToday,
            isOverMonthlyBudget = bundle.debitTotal > budget,
            overBudgetAmount = max(0.0, bundle.debitTotal - budget),
            isListenerEnabled = listenerOk,
            isSmsPermissionGranted = smsOk,
            isSyncing = syncing,
            lastSyncMessage = syncMsg,
            selectedFilterCategory = filterCat,
            categoryTotals = bundle.categories,
            transactions = filteredTxs,
            subscriptions = subs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HisabUiState())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            if (!prefs.getBoolean("v6_debit_credit_migrated", false)) {
                dao.clearAllTransactions()
                dao.clearAllSubscriptions()
                prefs.edit().putBoolean("v6_debit_credit_migrated", true).apply()
            }
            syncSmsInbox(silent = true)
        }
    }

    fun selectTxType(type: TxType) {
        if (_selectedTxType.value != type) {
            _selectedCategory.value = null
            _selectedTxType.value = type
        }
    }

    fun previousMonth() {
        _selectedCategory.value = null
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
        syncSmsInbox(silent = true)
    }

    fun nextMonth() {
        val current = YearMonth.now()
        if (_selectedMonth.value.isBefore(current)) {
            _selectedCategory.value = null
            _selectedMonth.value = _selectedMonth.value.plusMonths(1)
            syncSmsInbox(silent = true)
        }
    }

    fun selectFilterCategory(category: TxCategory?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun refreshPermissionsAndSync() {
        val app = getApplication<Application>()
        _listenerEnabled.value = checkNotificationAccess(app)
        _smsGranted.value = checkSmsPermission(app)
        syncSmsInbox(silent = false)
    }

    fun syncSmsInbox(silent: Boolean = false) {
        val app = getApplication<Application>()
        val hasSms = checkSmsPermission(app)
        _smsGranted.value = hasSms
        if (!hasSms) {
            if (!silent) _lastSyncMessage.value = "Grant SMS permission to sync inbox messages"
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            var addedCount = 0
            try {
                val (startMs, endMs) = monthRangeMs(_selectedMonth.value)
                val uri = Uri.parse("content://sms/inbox")
                val projection = arrayOf("address", "body", "date")
                val selection = "date >= ? AND date < ?"
                val selectionArgs = arrayOf(startMs.toString(), endMs.toString())

                app.contentResolver.query(uri, projection, selection, selectionArgs, "date DESC")?.use { cursor ->
                    val addrIdx = cursor.getColumnIndex("address")
                    val bodyIdx = cursor.getColumnIndex("body")
                    val dateIdx = cursor.getColumnIndex("date")

                    while (cursor.moveToNext()) {
                        val sender = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else ""
                        val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                        val dateMs = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()

                        val parsed = TransactionParser.parse(sender, body, dateMs) ?: continue
                        if (parsed.type != TxType.DEBIT && parsed.type != TxType.CREDIT) continue

                        val tx = TransactionEntity(
                            amount = parsed.amount,
                            merchant = parsed.merchant,
                            normalizedKey = parsed.normalizedKey,
                            type = parsed.type,
                            category = parsed.category,
                            sourceApp = if (sender.isNotBlank()) "SMS ($sender)" else "Bank SMS",
                            rawSnippet = "$sender: $body".take(180),
                            timestamp = dateMs,
                            dedupHash = parsed.dedupHash,
                            isSubscription = parsed.isKnownSubscription
                        )
                        val insertedId = dao.insertTransactionIgnoreDuplicate(tx)
                        if (insertedId != -1L) {
                            addedCount++
                        }
                    }
                }
                if (!silent) {
                    _lastSyncMessage.value = if (addedCount > 0) {
                        "Synced $addedCount new item(s) for ${_selectedMonth.value.format(monthFormatter)}"
                    } else {
                        "Up to date for ${_selectedMonth.value.format(monthFormatter)}"
                    }
                }
            } catch (_: Exception) {
                if (!silent) _lastSyncMessage.value = "Could not read SMS inbox"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun clearSyncMessage() {
        _lastSyncMessage.value = null
    }

    fun updateMonthlyBudget(newBudget: Double) {
        if (newBudget > 0) {
            prefs.edit().putFloat("monthly_budget", newBudget.toFloat()).apply()
            _monthlyBudget.value = newBudget
        }
    }

    fun addManualExpense(amount: Double, merchant: String, category: TxCategory, type: TxType = _selectedTxType.value) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cleanMerchant = merchant.trim().ifBlank { category.label }
            dao.insertTransactionIgnoreDuplicate(
                TransactionEntity(
                    amount = amount,
                    merchant = cleanMerchant,
                    normalizedKey = TransactionParser.normalizeMerchant(cleanMerchant),
                    type = type,
                    category = category,
                    sourceApp = "Manual",
                    rawSnippet = "Manual entry",
                    timestamp = now,
                    dedupHash = "manual_${type.name}_${now}_$amount"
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

    private fun checkNotificationAccess(context: Context): Boolean {
        val cn = ComponentName(context, HisabNotificationService::class.java)
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return flat?.contains(cn.flattenToString()) == true
    }

    private fun checkSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    }
}

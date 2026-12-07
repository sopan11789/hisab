package com.sopan11789.hisab.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sopan11789.hisab.data.SubscriptionEntity
import com.sopan11789.hisab.data.TransactionEntity
import com.sopan11789.hisab.data.TxCategory
import com.sopan11789.hisab.data.TxType
import com.sopan11789.hisab.ui.HisabUiState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HisabDashboardScreen(
    state: HisabUiState,
    onUpdateBudget: (Double) -> Unit,
    onAddManual: (Double, String, TxCategory) -> Unit,
    onDeleteTx: (TransactionEntity) -> Unit,
    onChangeCategory: (TransactionEntity, TxCategory) -> Unit,
    onSelectFilterCategory: (TxCategory?) -> Unit,
    onSelectTxType: (TxType) -> Unit,
    onRefreshSms: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onClearSyncMessage: () -> Unit
) {
    val context = LocalContext.current
    var showAddSheet by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.lastSyncMessage) {
        state.lastSyncMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSyncMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Hisab",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "100% Offline",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshSms, enabled = !state.isSyncing) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh & Sync SMS",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = { showBudgetDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Set Monthly Budget"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSheet = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add Entry", fontWeight = FontWeight.SemiBold) },
                shape = RoundedCornerShape(18.dp)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp)
        ) {
            item {
                MonthSelectorBar(
                    monthLabel = state.selectedMonthLabel,
                    canGoNext = state.canGoNextMonth,
                    onPrevMonth = onPrevMonth,
                    onNextMonth = onNextMonth
                )
            }

            item {
                DebitCreditToggleBar(
                    selectedType = state.selectedTxType,
                    debitTotal = state.spentThisMonth,
                    creditTotal = state.gainedThisMonth,
                    onSelectType = onSelectTxType
                )
            }

            item {
                SummaryHeroCard(
                    state = state,
                    onEditBudgetClick = { showBudgetDialog = true }
                )
            }

            if (state.categoryTotals.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (state.selectedTxType == TxType.DEBIT) {
                                    "Spend by Category (${state.selectedMonthLabel})"
                                } else {
                                    "Received by Category (${state.selectedMonthLabel})"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (state.selectedFilterCategory != null) {
                                TextButton(
                                    onClick = { onSelectFilterCategory(null) },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Show All")
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.categoryTotals, key = { it.category.name }) { item ->
                                val isSelected = state.selectedFilterCategory == item.category
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectFilterCategory(item.category) },
                                    label = {
                                        Text(
                                            text = "${item.category.emoji} ${item.category.label}: ${formatRupee(item.total)}",
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!state.isListenerEnabled || !state.isSmsPermissionGranted) {
                item {
                    AutoCaptureSetupCard(
                        isListenerEnabled = state.isListenerEnabled,
                        isSmsGranted = state.isSmsPermissionGranted,
                        onEnableNotificationClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        },
                        onEnableSmsClick = onRefreshSms
                    )
                }
            }

            if (state.selectedTxType == TxType.DEBIT && state.subscriptions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "EMI & Subscription Radar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(state.subscriptions, key = { it.normalizedMerchant }) { sub ->
                                SubscriptionChipCard(sub)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sectionPrefix = if (state.selectedTxType == TxType.DEBIT) "Debits" else "Credits / Received"
                    Text(
                        text = if (state.selectedFilterCategory != null) {
                            "${state.selectedFilterCategory.emoji} ${state.selectedFilterCategory.label}"
                        } else {
                            "$sectionPrefix in ${state.selectedMonthLabel}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap item for SMS & category",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.transactions.isEmpty()) {
                item {
                    EmptyTransactionsCard(
                        monthLabel = state.selectedMonthLabel,
                        isCredit = state.selectedTxType == TxType.CREDIT,
                        onSyncClick = onRefreshSms
                    )
                }
            } else {
                items(state.transactions, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        onClick = { editingTx = tx },
                        onDelete = { onDeleteTx(tx) }
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        AddManualExpenseSheet(
            isCredit = state.selectedTxType == TxType.CREDIT,
            onDismiss = { showAddSheet = false },
            onSave = { amt, title, cat ->
                onAddManual(amt, title, cat)
                showAddSheet = false
            }
        )
    }

    if (showBudgetDialog) {
        MonthlyBudgetDialog(
            currentBudget = state.monthlyBudget,
            onDismiss = { showBudgetDialog = false },
            onSave = {
                onUpdateBudget(it)
                showBudgetDialog = false
            }
        )
    }

    editingTx?.let { tx ->
        CategoryPickerDialog(
            tx = tx,
            onDismiss = { editingTx = null },
            onSelectCategory = { newCat ->
                onChangeCategory(tx, newCat)
                editingTx = null
            }
        )
    }
}

@Composable
private fun MonthSelectorBar(
    monthLabel: String,
    canGoNext: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevMonth) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous Month")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = monthLabel.ifBlank { "Current Month" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onNextMonth, enabled = canGoNext) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "Next Month",
                    tint = if (canGoNext) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                )
            }
        }
    }
}

@Composable
private fun DebitCreditToggleBar(
    selectedType: TxType,
    debitTotal: Double,
    creditTotal: Double,
    onSelectType: (TxType) -> Unit
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = selectedType == TxType.DEBIT,
            onClick = { onSelectType(TxType.DEBIT) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            icon = {}
        ) {
            Text(
                text = "Spend (${formatRupee(debitTotal)})",
                fontWeight = if (selectedType == TxType.DEBIT) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        SegmentedButton(
            selected = selectedType == TxType.CREDIT,
            onClick = { onSelectType(TxType.CREDIT) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            icon = {}
        ) {
            Text(
                text = "Gain / Received (${formatRupee(creditTotal)})",
                fontWeight = if (selectedType == TxType.CREDIT) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SummaryHeroCard(
    state: HisabUiState,
    onEditBudgetClick: () -> Unit
) {
    val isCreditMode = state.selectedTxType == TxType.CREDIT

    val gradientColors by animateColorAsState(
        targetValue = when {
            isCreditMode -> Color(0xFF1565C0)
            state.isOverMonthlyBudget -> Color(0xFFB3261E)
            else -> Color(0xFF0F6B58)
        },
        label = "heroColor"
    )
    val secondaryGradient = when {
        isCreditMode -> Color(0xFF0D47A1)
        state.isOverMonthlyBudget -> Color(0xFF7D1914)
        else -> Color(0xFF094236)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(gradientColors, secondaryGradient)))
                .padding(20.dp)
        ) {
            if (isCreditMode) {
                val netFlow = state.gainedThisMonth - state.spentThisMonth
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Total Received / Gain (${state.selectedMonthLabel})",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "+${formatRupee(state.gainedThisMonth)}",
                        color = Color.White,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Total Spend: ${formatRupee(state.spentThisMonth)} · Net: ${if (netFlow >= 0) "+" else ""}${formatRupee(netFlow)}",
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                val monthProgress = (state.spentThisMonth / state.monthlyBudget).coerceIn(0.0, 1.0).toFloat()
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Debit / Spend (${state.selectedMonthLabel})",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Surface(
                            onClick = onEditBudgetClick,
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Budget: ${formatRupee(state.monthlyBudget)} ✎",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = formatRupee(state.spentThisMonth),
                        color = Color.White,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Text(
                        text = if (state.isCurrentMonth) {
                            if (state.isOverMonthlyBudget) {
                                "Over monthly budget by ${formatRupee(state.overBudgetAmount)} · ${state.daysLeftInMonth} days left"
                            } else {
                                "Safe today: ${formatRupee(state.safeToSpendToday)} · Spent today: ${formatRupee(state.spentToday)}"
                            }
                        } else {
                            "Historical monthly spend for ${state.selectedMonthLabel}"
                        },
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.bodySmall
                    )

                    LinearProgressIndicator(
                        progress = { monthProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.isCurrentMonth) "${state.daysLeftInMonth} days left in month" else "Closed month",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = "${(monthProgress * 100).toInt()}% of budget used",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    if (state.investedThisMonth > 0) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📈 Included Investments (Shares / MF / SIP)",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = formatRupee(state.investedThisMonth),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoCaptureSetupCard(
    isListenerEnabled: Boolean,
    isSmsGranted: Boolean,
    onEnableNotificationClick: () -> Unit,
    onEnableSmsClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Complete Auto-Read Setup",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = "Enable SMS Inbox Sync (reads all debits & credits on app open & refresh) and Notification Access (captures live UPI popups).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isSmsGranted) {
                    Button(onClick = onEnableSmsClick, shape = RoundedCornerShape(12.dp)) {
                        Text("Allow SMS Sync")
                    }
                }
                if (!isListenerEnabled) {
                    OutlinedButton(onClick = onEnableNotificationClick, shape = RoundedCornerShape(12.dp)) {
                        Text("Allow UPI Alerts")
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionChipCard(sub: SubscriptionEntity) {
    val daysUntil = maxOf(0L, TimeUnit.MILLISECONDS.toDays(sub.nextExpectedAt - System.currentTimeMillis()))
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "🔄 ${sub.displayName}",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatRupee(sub.amount)} · Due in $daysUntil days",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun TransactionRowCard(
    tx: TransactionEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val amountPrefix = when (tx.type) {
        TxType.DEBIT -> "-"
        TxType.CREDIT -> "+"
        TxType.SELF_TRANSFER -> "⇄ "
    }
    val amountColor = when {
        tx.type == TxType.CREDIT -> Color(0xFF0F6B58)
        tx.category == TxCategory.SHARES_MF || tx.category == TxCategory.INVESTMENT -> Color(0xFF1565C0)
        tx.type == TxType.SELF_TRANSFER -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(text = tx.category.emoji, fontSize = 20.sp)
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.merchant,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${tx.category.label} · ${tx.sourceApp} · ${timeFormatter.format(Date(tx.timestamp))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = "$amountPrefix${formatRupee(tx.amount)}",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyLarge,
                color = amountColor
            )

            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Delete entry",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyTransactionsCard(
    monthLabel: String,
    isCredit: Boolean,
    onSyncClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(if (isCredit) "💰" else "🧾", fontSize = 36.sp)
            Text(
                text = if (isCredit) "No credits / received money in $monthLabel" else "No debits found for $monthLabel",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Tap below to scan your SMS inbox for bank & UPI alerts in $monthLabel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(onClick = onSyncClick) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Scan SMS Inbox Now")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddManualExpenseSheet(
    isCredit: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, String, TxCategory) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var merchantText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(if (isCredit) TxCategory.TRANSFER else TxCategory.GROCERIES) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isCredit) "Add Received / Gain Entry" else "Add Expense / Investment",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = merchantText,
                onValueChange = { merchantText = it },
                label = { Text(if (isCredit) "Sender / Source (optional)" else "Description / Fund / Shop (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TxCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text("${cat.emoji} ${cat.label}") }
                    )
                }
            }

            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt != null && amt > 0) {
                        onSave(amt, merchantText, selectedCategory)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Entry", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MonthlyBudgetDialog(
    currentBudget: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var text by remember { mutableStateOf(currentBudget.toInt().toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Monthly Spending Limit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "All account debits (expenses, transfers, EMI, Shares & Mutual Funds) count toward your monthly spend total and break down by category below.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Monthly Spend Budget (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                text.toDoubleOrNull()?.let { if (it > 0) onSave(it) }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CategoryPickerDialog(
    tx: TransactionEntity,
    onDismiss: () -> Unit,
    onSelectCategory: (TxCategory) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${tx.merchant} (${formatRupee(tx.amount)})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tx.rawSnippet.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = tx.rawSnippet,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(TxCategory.entries) { cat ->
                        TextButton(
                            onClick = { onSelectCategory(cat) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${cat.emoji}  ${cat.label}", style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

fun formatRupee(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    return formatter.format(amount)
}

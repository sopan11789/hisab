package com.sopan11789.hisab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sopan11789.hisab.ui.HisabViewModel
import com.sopan11789.hisab.ui.screens.HisabDashboardScreen

class MainActivity : ComponentActivity() {
    private var vmRef: HisabViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: HisabViewModel = viewModel()
            vmRef = vm
            val state by vm.uiState.collectAsStateWithLifecycle()

            MaterialTheme(
                colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            ) {
                HisabDashboardScreen(
                    state = state,
                    onUpdateBudget = vm::updateMonthlyBudget,
                    onAddManual = vm::addManualExpense,
                    onDeleteTx = vm::deleteTransaction,
                    onChangeCategory = vm::updateTransactionCategory,
                    onSelectFilterCategory = vm::selectFilterCategory,
                    onSelectTxType = vm::selectTxType,
                    onRefreshStatus = { vm.refreshListenerStatus(showFeedback = true) },
                    onPrevMonth = vm::previousMonth,
                    onNextMonth = vm::nextMonth,
                    onClearSyncMessage = vm::clearSyncMessage
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vmRef?.refreshListenerStatus(showFeedback = false)
    }
}

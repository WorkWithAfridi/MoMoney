package com.workwithafridi.momoney.feature.activity

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.workwithafridi.momoney.core.format.MoneyFormat
import com.workwithafridi.momoney.core.navigation.TradeDetailRoute
import com.workwithafridi.momoney.core.ui.DateFormats
import com.workwithafridi.momoney.core.ui.countOf
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.repository.TradingRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

@Immutable
data class TradeRowUi(
    val id: String,
    val isBuy: Boolean,
    val title: String,
    val subtitle: String,
    val primaryAmount: String,
    val secondaryAmount: String,
)

fun Trade.toRowUi(): TradeRowUi {
    val isBuy = side == TradeSide.BUY
    return TradeRowUi(
        id = id,
        isBuy = isBuy,
        title = if (isBuy) "Bought BTC" else "Sold BTC",
        subtitle = DateFormats.time(executedAtMillis) + " · at " + MoneyFormat.usd(price),
        primaryAmount = MoneyFormat.btc(btcQuantity, signed = true).let { if (isBuy) it else it.replaceFirst("+", "−") },
        secondaryAmount = if (isBuy) "−" + MoneyFormat.usd(notionalUsd) else "+" + MoneyFormat.usd(notionalUsd),
    )
}

enum class ActivityFilter(val label: String) { All("All"), Buy("Buy"), Sell("Sell") }

@Immutable
data class ActivityGroup(val header: String, val trades: List<TradeRowUi>)

@Immutable
data class ActivityUiState(
    val filter: ActivityFilter = ActivityFilter.All,
    val groups: List<ActivityGroup> = emptyList(),
    val hasAnyTrades: Boolean = false,
    val summary: String = "",
    val isLoading: Boolean = true,
)

sealed interface ActivityAction {
    data class SetFilter(val filter: ActivityFilter) : ActivityAction
}

class ActivityViewModel(trading: TradingRepository, private val savedState: SavedStateHandle) : ViewModel() {
    private val filter = savedState.getStateFlow(KEY_FILTER, ActivityFilter.All.name).map { ActivityFilter.valueOf(it) }

    val state: StateFlow<ActivityUiState> = combine(filter, trading.account) { f, account -> build(f, account) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActivityUiState())

    fun onAction(action: ActivityAction) {
        when (action) {
            is ActivityAction.SetFilter -> savedState[KEY_FILTER] = action.filter.name
        }
    }

    private fun build(filter: ActivityFilter, account: AccountState): ActivityUiState {
        val today = LocalDate.now()
        val trades = account.trades.filter {
            when (filter) {
                ActivityFilter.All -> true
                ActivityFilter.Buy -> it.side == TradeSide.BUY
                ActivityFilter.Sell -> it.side == TradeSide.SELL
            }
        }
        val groups = trades
            .groupBy { DateFormats.localDate(it.executedAtMillis) }
            .toSortedMap(compareByDescending { it })
            .map { (date, list) -> ActivityGroup(DateFormats.dayHeader(date, today), list.sortedByDescending { it.executedAtMillis }.map { it.toRowUi() }) }
        val buys = account.trades.count { it.side == TradeSide.BUY }
        return ActivityUiState(
            filter = filter,
            groups = groups,
            hasAnyTrades = account.trades.isNotEmpty(),
            summary = listOf(
                countOf(account.trades.size, "trade"),
                countOf(buys, "buy"),
                countOf(account.trades.size - buys, "sell"),
            ).joinToString(" · "),
            isLoading = false,
        )
    }

    companion object {
        private const val KEY_FILTER = "activity.filter"
    }
}

@Immutable
data class TradeDetailUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val isBuy: Boolean = true,
    val headline: String = "",
    val total: String = "",
    val status: String = "Filled",
    val orderRows: List<Pair<String, String>> = emptyList(),
    val balanceRows: List<Pair<String, String>> = emptyList(),
    val sourceNote: String = "",
)

class TradeDetailViewModel(trading: TradingRepository, savedState: SavedStateHandle) : ViewModel() {
    private val tradeId = savedState.toRoute<TradeDetailRoute>().tradeId

    val state: StateFlow<TradeDetailUiState> = trading.account.map { account ->
        val trade = account.trades.firstOrNull { it.id == tradeId }
            ?: return@map TradeDetailUiState(isLoading = false, notFound = true)
        val isBuy = trade.side == TradeSide.BUY
        TradeDetailUiState(
            isLoading = false,
            isBuy = isBuy,
            headline = (if (isBuy) "Bought " else "Sold ") + MoneyFormat.btc(trade.btcQuantity),
            total = (if (isBuy) "−" else "+") + MoneyFormat.usd(trade.notionalUsd),
            orderRows = listOf(
                "Type" to "Market ${if (isBuy) "buy" else "sell"}",
                "Pair" to "BTC/USD",
                "Execution price" to MoneyFormat.usd(trade.price),
                "Quantity" to MoneyFormat.btc(trade.btcQuantity),
                (if (isBuy) "Total cost" else "Total proceeds") to MoneyFormat.usd(trade.notionalUsd, scale = 2),
                "Fees" to "$0.00",
                "Executed" to DateFormats.receipt(trade.executedAtMillis),
                "Price observed" to DateFormats.receipt(trade.quoteTimestampMillis),
                "Order ID" to trade.id,
            ),
            balanceRows = listOf(
                "USD balance" to MoneyFormat.usd(trade.usdBalanceAfter),
                "BTC balance" to MoneyFormat.btc(trade.btcBalanceAfter),
            ),
            sourceNote = when (trade.source) {
                MarketDataSource.SIMULATED -> "Executed against the simulated demo feed with virtual funds. No real order was placed."
                MarketDataSource.BINANCE -> "Executed locally at the latest Binance trade price with virtual funds. No real order was placed."
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TradeDetailUiState())
}

package com.workwithafridi.momoney.feature.market

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workwithafridi.momoney.core.designsystem.chart.ChartData
import com.workwithafridi.momoney.core.designsystem.component.Trend
import com.workwithafridi.momoney.core.format.MoneyFormat
import com.workwithafridi.momoney.core.ui.ConnectionUi
import com.workwithafridi.momoney.core.ui.MarketAlertUi
import com.workwithafridi.momoney.core.ui.toAlertUi
import com.workwithafridi.momoney.core.ui.toChartData
import com.workwithafridi.momoney.core.ui.toConnectionUi
import com.workwithafridi.momoney.core.ui.trend
import com.workwithafridi.momoney.core.designsystem.component.StatusTone
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.MarketStatus
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.repository.PreferencesRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.usecase.ObserveMarketStatusUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
sealed interface ChartUiState {
    data object Loading : ChartUiState
    /** [isCached] marks candles restored from the device cache while history can't be refreshed. */
    data class Ready(val data: ChartData, val isCached: Boolean = false) : ChartUiState
    data class Error(val message: String) : ChartUiState
}

@Immutable
data class StatUi(val label: String, val value: String)

@Immutable
data class MarketUiState(
    val interval: CandleInterval = CandleInterval.Default,
    val price: String? = null,
    val priceTrend: Trend = Trend.Flat,
    val change: String? = null,
    val changePercent: String? = null,
    val changeTrend: Trend = Trend.Flat,
    val isSimulated: Boolean = true,
    val connection: ConnectionUi = ConnectionUi("Connecting…", StatusTone.Neutral, pulsing = true),
    val alert: MarketAlertUi? = null,
    val isReconnecting: Boolean = false,
    val chart: ChartUiState = ChartUiState.Loading,
    val stats: List<StatUi> = emptyList(),
    val usdAvailable: String = "",
    val btcHolding: String = "",
    val btcValue: String? = null,
    val canTrade: Boolean = false,
    val canSell: Boolean = false,
    val isLoading: Boolean = true,
)

sealed interface MarketAction {
    data class SelectInterval(val interval: CandleInterval) : MarketAction
    data object RetryChart : MarketAction
    data object Reconnect : MarketAction
}

class MarketViewModel(
    private val market: MarketRepository,
    trading: TradingRepository,
    preferences: PreferencesRepository,
    observeMarketStatus: ObserveMarketStatusUseCase,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** Route argument (expanded chart) wins; otherwise the user's default interval preference. */
    private val initialInterval = savedState.get<String>("interval")?.let(CandleInterval::fromLabel)
        ?: preferences.preferences.value.defaultInterval
    private val selectedInterval = savedState.getStateFlow(KEY_SELECTED, initialInterval.label)
        .map { CandleInterval.fromLabel(it) ?: CandleInterval.Default }

    private val chart = selectedInterval.flatMapLatest { interval ->
        market.candles(interval).map { it.toUi(interval) }
    }.flowOn(Dispatchers.Default)

    private var lastPrice: com.ionspin.kotlin.bignum.decimal.BigDecimal? = null

    val state: StateFlow<MarketUiState> = combine(
        selectedInterval,
        observeMarketStatus(),
        chart,
        trading.account,
    ) { interval, status, chartState, account ->
        buildState(interval, status, chartState, account)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MarketUiState(interval = initialInterval))

    fun onAction(action: MarketAction) {
        when (action) {
            is MarketAction.SelectInterval -> savedState[KEY_SELECTED] = action.interval.label
            MarketAction.RetryChart -> viewModelScope.launch {
                CandleInterval.entries.forEach(market::refreshCandles)
            }
            MarketAction.Reconnect -> viewModelScope.launch { market.reconnect() }
        }
    }

    private fun buildState(
        interval: CandleInterval,
        status: MarketStatus,
        chartState: ChartUiState,
        account: AccountState,
    ): MarketUiState {
        val quote = status.quote
        val previous = lastPrice
        val priceTrend = if (quote != null && previous != null) (quote.price - previous).trend() else Trend.Flat
        lastPrice = quote?.price
        val stats = status.stats
        val wallet = account.wallet
        return MarketUiState(
            interval = interval,
            price = quote?.let { MoneyFormat.usd(it.price) },
            priceTrend = priceTrend,
            change = stats?.let { MoneyFormat.usd(it.change, signed = true) },
            changePercent = stats?.let { MoneyFormat.percent(it.changePercent) },
            changeTrend = stats?.change?.trend() ?: Trend.Flat,
            isSimulated = status.connection.source == MarketDataSource.SIMULATED,
            connection = status.toConnectionUi(),
            alert = status.toAlertUi(),
            isReconnecting = status.connection.state == ConnectionState.RECONNECTING,
            chart = chartState,
            stats = if (stats == null) emptyList() else listOf(
                StatUi("24h high", MoneyFormat.usd(stats.high)),
                StatUi("24h low", MoneyFormat.usd(stats.low)),
                StatUi("24h open", MoneyFormat.usd(stats.open)),
                StatUi("24h volume", MoneyFormat.compact(stats.volume) + " BTC"),
            ),
            usdAvailable = MoneyFormat.usd(wallet.usd),
            btcHolding = MoneyFormat.btc(wallet.btc),
            btcValue = quote?.let { MoneyFormat.usd(wallet.btc * it.price) },
            canTrade = status.canTrade,
            canSell = status.canTrade && wallet.btc.signum() > 0,
            isLoading = quote == null && (status.connection.state == ConnectionState.CONNECTING || status.connection.state == ConnectionState.RECONNECTING),
        )
    }

    private fun CandleSeriesState.toUi(interval: CandleInterval): ChartUiState = when (this) {
        CandleSeriesState.Loading -> ChartUiState.Loading
        is CandleSeriesState.Failed -> ChartUiState.Error(message)
        is CandleSeriesState.Ready -> if (candles.isEmpty()) ChartUiState.Error("No candles available yet.")
        else ChartUiState.Ready(candles.toChartData(interval), isCached = isFromCache)
    }

    companion object {
        private const val KEY_SELECTED = "selectedInterval"
    }
}

package com.workwithafridi.momoney.feature.portfolio

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.toDisplayDouble
import com.workwithafridi.momoney.core.designsystem.component.StatusTone
import com.workwithafridi.momoney.core.designsystem.component.Trend
import com.workwithafridi.momoney.core.format.MoneyFormat
import com.workwithafridi.momoney.core.ui.DateFormats
import com.workwithafridi.momoney.core.ui.trend
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.PortfolioSnapshot
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.Valuation
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.usecase.ObserveMarketStatusUseCase
import com.workwithafridi.momoney.domain.usecase.ObservePortfolioUseCase
import com.workwithafridi.momoney.feature.activity.TradeRowUi
import com.workwithafridi.momoney.feature.activity.toRowUi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class ValuationUi(
    val label: String,
    /** Short form for the top-bar indicator. */
    val chip: String,
    val tone: StatusTone,
    /** True when the figure is current (live price, or exact cash): no dimming or warning. */
    val isCurrent: Boolean,
    val pulsing: Boolean = false,
)

@Immutable
data class PortfolioUiState(
    val isLoading: Boolean = true,
    val totalValue: String? = null,
    val totalPnl: String? = null,
    val totalPnlPercent: String? = null,
    val pnlTrend: Trend = Trend.Flat,
    val valuation: ValuationUi = ValuationUi("Loading", "Loading", StatusTone.Neutral, isCurrent = false),
    val usdBalance: String = "",
    val btcBalance: String = "",
    val btcValue: String? = null,
    val btcUnrealized: String? = null,
    val btcUnrealizedTrend: Trend = Trend.Flat,
    val btcAllocation: Float = 0f,
    val btcAllocationLabel: String = "0%",
    val usdAllocationLabel: String = "100%",
    val startingBalance: String = "",
    val realizedPnl: String = "",
    val tradeCount: Int = 0,
    val recentTrades: List<TradeRowUi> = emptyList(),
)

fun Valuation.toUi(): ValuationUi = when (this) {
    is Valuation.Live -> ValuationUi("Live valuation", "Live", StatusTone.Positive, isCurrent = true, pulsing = true)
    Valuation.CashOnly -> ValuationUi("All cash · exact value", "Exact", StatusTone.Neutral, isCurrent = true)
    is Valuation.Stale -> {
        val time = DateFormats.timeWithSeconds(priceTimestampMillis)
        ValuationUi("As of $time · stale", "As of $time", StatusTone.Warning, isCurrent = false)
    }
    Valuation.Unavailable -> ValuationUi("Valuation unavailable", "Unavailable", StatusTone.Negative, isCurrent = false)
}

class PortfolioViewModel(
    observePortfolio: ObservePortfolioUseCase,
    trading: TradingRepository,
) : ViewModel() {
    val state: StateFlow<PortfolioUiState> = combine(observePortfolio(), trading.account) { snapshot, account ->
        snapshot.toUi(account.trades.take(3))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioUiState())
}

internal fun PortfolioSnapshot.toUi(recent: List<Trade>): PortfolioUiState {
    val btcPct = btcAllocationPercent ?: if (btcBalance.signum() == 0) Decimals.ZERO else null
    return PortfolioUiState(
        isLoading = false,
        totalValue = totalValue?.let { MoneyFormat.usd(it) },
        totalPnl = totalPnl?.let { MoneyFormat.usd(it, signed = true) },
        totalPnlPercent = totalPnlPercent?.let { pct -> percentBeside(totalPnl, pct) },
        pnlTrend = totalPnl?.roundedTrend() ?: Trend.Flat,
        valuation = valuation.toUi(),
        usdBalance = MoneyFormat.usd(usdBalance),
        btcBalance = MoneyFormat.btc(btcBalance),
        btcValue = btcValue?.let { MoneyFormat.usd(it) },
        btcUnrealized = unrealizedPnl?.let { pnl ->
            MoneyFormat.usd(pnl, signed = true) + (unrealizedPnlPercent?.let { "  " + percentBeside(pnl, it) } ?: "")
        },
        btcUnrealizedTrend = unrealizedPnl?.roundedTrend() ?: Trend.Flat,
        btcAllocation = btcPct?.let { (it.toDisplayDouble() / 100.0).toFloat() } ?: 0f,
        btcAllocationLabel = btcPct?.let { MoneyFormat.percent(it, signed = false, decimals = 1) } ?: "—",
        usdAllocationLabel = btcPct?.let { MoneyFormat.percent(Decimals.ONE_HUNDRED - it, signed = false, decimals = 1) } ?: "—",
        startingBalance = MoneyFormat.usd(initialDepositUsd),
        realizedPnl = MoneyFormat.usd(realizedPnl, signed = true),
        tradeCount = tradeCount,
        recentTrades = recent.map { it.toRowUi() },
    )
}

/** A percentage shown next to [amount]: unsigned "0.00%" when the amount itself rounds to $0.00. */
private fun percentBeside(amount: BigDecimal?, percent: BigDecimal): String =
    if (amount == null || Decimals.roundHalfUp(amount, 2).isZero()) MoneyFormat.percent(Decimals.ZERO)
    else MoneyFormat.percent(percent)

/** Trend based on the cent-rounded value so "$0.00" is never colored as a gain or loss. */
private fun BigDecimal.roundedTrend(): Trend = Decimals.roundHalfUp(this, 2).trend()

@Immutable
data class AssetDetailUiState(
    val price: String? = null,
    val changePercent: String? = null,
    val changeTrend: Trend = Trend.Flat,
    val sparkline: List<Float> = emptyList(),
    val portfolio: PortfolioUiState = PortfolioUiState(),
    val averageCost: String? = null,
    val costBasis: String = "",
    val totalBought: String = "",
    val totalSold: String = "",
    val btcTrades: List<TradeRowUi> = emptyList(),
    val canTrade: Boolean = false,
    val canSell: Boolean = false,
)

class AssetDetailViewModel(
    observePortfolio: ObservePortfolioUseCase,
    observeMarketStatus: ObserveMarketStatusUseCase,
    market: MarketRepository,
    trading: TradingRepository,
) : ViewModel() {
    private val sparkline = market.candles(CandleInterval.ONE_HOUR).map { s ->
        (s as? CandleSeriesState.Ready)?.candles?.takeLast(48)?.map { it.close.toDisplayDouble().toFloat() } ?: emptyList()
    }

    val state: StateFlow<AssetDetailUiState> = combine(
        observePortfolio(),
        observeMarketStatus(),
        sparkline,
        trading.account,
    ) { snapshot, status, spark, account ->
        val buys = account.trades.filter { it.side == TradeSide.BUY }
        val sells = account.trades.filter { it.side == TradeSide.SELL }
        AssetDetailUiState(
            price = status.quote?.let { MoneyFormat.usd(it.price) },
            changePercent = status.stats?.let { MoneyFormat.percent(it.changePercent) },
            changeTrend = status.stats?.change?.trend() ?: Trend.Flat,
            sparkline = spark,
            portfolio = snapshot.toUi(emptyList()),
            averageCost = snapshot.averageCost?.let { MoneyFormat.usd(it) },
            costBasis = MoneyFormat.usd(snapshot.costBasis),
            totalBought = MoneyFormat.btc(buys.fold(Decimals.ZERO) { a, t -> a + t.btcQuantity }),
            totalSold = MoneyFormat.btc(sells.fold(Decimals.ZERO) { a, t -> a + t.btcQuantity }),
            btcTrades = account.trades.take(5).map { it.toRowUi() },
            canTrade = status.canTrade,
            canSell = status.canTrade && snapshot.btcBalance.signum() > 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssetDetailUiState())
}

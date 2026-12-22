package com.workwithafridi.momoney.domain.usecase

import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.MarketStatus
import com.workwithafridi.momoney.domain.model.PortfolioSnapshot
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.MarketStatsCalculator
import com.workwithafridi.momoney.domain.trading.PortfolioCalculator
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart

/** Emits periodically so time-based state (quote age, staleness) is re-evaluated without new ticks. */
fun heartbeat(periodMillis: Long = 1_000L): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(periodMillis)
    }
}

class ObserveMarketStatusUseCase(
    private val market: MarketRepository,
    private val time: TimeProvider,
    private val freshnessPolicy: PriceFreshnessPolicy,
    private val heartbeatMillis: Long = 1_000L,
) {
    operator fun invoke(): Flow<MarketStatus> {
        val dailyStats = market.dailyCandles().onStart { emit(CandleSeriesState.Loading) }
        return combine(
            market.latestQuote,
            market.connection,
            dailyStats,
            heartbeat(heartbeatMillis),
        ) { quote, connection, daily, _ ->
            val now = time.nowMillis()
            MarketStatus(
                quote = quote,
                connection = connection,
                freshness = freshnessPolicy.evaluate(quote, connection, now),
                stats = (daily as? CandleSeriesState.Ready)?.let { MarketStatsCalculator.fromHourly(it.candles, quote) },
                evaluatedAtMillis = now,
            )
        }
    }
}

class ObservePortfolioUseCase(
    private val trading: TradingRepository,
    private val observeMarketStatus: ObserveMarketStatusUseCase,
) {
    operator fun invoke(): Flow<PortfolioSnapshot> =
        combine(trading.account, observeMarketStatus()) { account, status ->
            PortfolioCalculator.calculate(account, status.quote, status.freshness)
        }.distinctUntilChanged()
}

/**
 * Executes a simulated market order at the single latest quote captured at the moment of
 * confirmation. Rejects when no fresh price is available.
 */
class ExecuteTradeUseCase(
    private val market: MarketRepository,
    private val trading: TradingRepository,
    private val time: TimeProvider,
    private val freshnessPolicy: PriceFreshnessPolicy,
) {
    suspend operator fun invoke(order: MarketOrder): TradeResult {
        val quote = market.latestQuote.value ?: return TradeResult.Rejected(RejectionReason.PRICE_UNAVAILABLE)
        val freshness = freshnessPolicy.evaluate(quote, market.connection.value, time.nowMillis())
        if (freshness !is PriceFreshness.Fresh) return TradeResult.Rejected(RejectionReason.STALE_PRICE)
        return trading.executeMarketOrder(order, quote)
    }
}

class ResetAccountUseCase(private val trading: TradingRepository) {
    suspend operator fun invoke() = trading.resetAccount()
}

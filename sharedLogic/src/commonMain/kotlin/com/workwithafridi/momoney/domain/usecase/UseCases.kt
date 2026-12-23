package com.workwithafridi.momoney.domain.usecase

import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.MarketStatus
import com.workwithafridi.momoney.domain.model.PortfolioSnapshot
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.ValuationCheckpoint
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.MarketStatsCalculator
import com.workwithafridi.momoney.domain.trading.PortfolioCalculator
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.withContext

/** Emits periodically so time-based state (quote age, staleness) is re-evaluated without new ticks. */
fun heartbeat(periodMillis: Long = 1_000L): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(periodMillis)
    }
}

/**
 * Presentation projection of the market: the raw quote is sampled (a busy trade stream can
 * deliver dozens of ticks per second) and freshness is re-evaluated on a heartbeat so expiry is
 * detected even when no events arrive. Execution never uses this projection.
 */
class ObserveMarketStatusUseCase(
    private val market: MarketRepository,
    private val time: TimeProvider,
    private val freshnessPolicy: PriceFreshnessPolicy,
    private val heartbeatMillis: Long = 1_000L,
    private val sampleMillis: Long = 250L,
) {
    operator fun invoke(): Flow<MarketStatus> {
        val quotes = if (sampleMillis > 0) market.latestQuote.sample(sampleMillis).onStart { emit(market.latestQuote.value) }
        else market.latestQuote
        return combine(
            quotes.distinctUntilChanged(),
            market.connection,
            market.dailyStats().onStart { emit(null) },
            heartbeat(heartbeatMillis),
        ) { quote, connection, daily, _ ->
            MarketStatus(
                quote = quote,
                connection = connection,
                freshness = freshnessPolicy.evaluate(quote, connection, time.elapsedMillis()),
                stats = daily?.let { MarketStatsCalculator.withLivePrice(it, quote) },
                evaluatedAtMillis = time.nowMillis(),
            )
        }
    }
}

class ObservePortfolioUseCase(
    private val trading: TradingRepository,
    private val observeMarketStatus: ObserveMarketStatusUseCase,
) {
    operator fun invoke(): Flow<PortfolioSnapshot> =
        combine(trading.account, trading.lastValuation, observeMarketStatus()) { account, checkpoint, status ->
            val quote = status.quote
            if (quote == null && checkpoint != null) {
                // No price this session (e.g. offline cold start): value at the last persisted
                // checkpoint price, explicitly marked stale with its timestamp.
                PortfolioCalculator.calculate(account, checkpoint.asQuote(), PriceFreshness.Stale(Long.MAX_VALUE))
            } else {
                PortfolioCalculator.calculate(account, quote, status.freshness)
            }
        }.distinctUntilChanged()

    /** A display-only quote for valuation; it never reaches [MarketRepository] or execution. */
    private fun ValuationCheckpoint.asQuote(): Quote? =
        price?.let { Quote(it, valuedAtMillis, MarketDataSource.BINANCE) }
}

/**
 * Executes a simulated market order at the single latest raw quote captured at the moment of
 * confirmation. The quote object is immutable, so the price cannot change while the
 * repository's transaction runs. No network access happens on this path.
 */
class ExecuteTradeUseCase(
    private val market: MarketRepository,
    private val trading: TradingRepository,
    private val time: TimeProvider,
    private val freshnessPolicy: PriceFreshnessPolicy,
) {
    suspend operator fun invoke(order: MarketOrder): TradeResult {
        val quote = market.latestQuote.value ?: return TradeResult.Rejected(RejectionReason.PRICE_UNAVAILABLE)
        val freshness = freshnessPolicy.evaluate(quote, market.connection.value, time.elapsedMillis())
        if (freshness !is PriceFreshness.Fresh) return TradeResult.Rejected(RejectionReason.STALE_PRICE)
        return try {
            trading.executeMarketOrder(order, quote)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The commit outcome is uncertain (e.g. the write failed after reaching the disk).
            // Resolve it from the ledger instead of guessing, and never retry automatically.
            withContext(NonCancellable) {
                val committed = runCatching { trading.tradeForIntent(order.intentId) }.getOrNull()
                if (committed != null) {
                    TradeResult.Filled(committed, trading.account.value.wallet)
                } else {
                    TradeResult.Rejected(RejectionReason.STORAGE_FAILURE)
                }
            }
        }
    }
}

/**
 * Persists periodic valuation checkpoints (never per tick) so an offline cold start can show
 * a timestamped last-known portfolio value. Only fresh, executable-grade quotes are recorded.
 */
class RecordValuationCheckpointsUseCase(
    private val market: MarketRepository,
    private val trading: TradingRepository,
    private val time: TimeProvider,
    private val freshnessPolicy: PriceFreshnessPolicy,
    private val periodMillis: Long = 30_000L,
) {
    suspend operator fun invoke() {
        while (true) {
            delay(periodMillis)
            val quote = market.latestQuote.value ?: continue
            if (freshnessPolicy.evaluate(quote, market.connection.value, time.elapsedMillis()) !is PriceFreshness.Fresh) continue
            try {
                trading.recordValuation(quote)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A missed checkpoint is harmless: the next period retries.
            }
        }
    }
}

class ResetAccountUseCase(private val trading: TradingRepository) {
    suspend operator fun invoke() = trading.resetAccount()
}

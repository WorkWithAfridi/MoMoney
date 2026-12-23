package com.workwithafridi.momoney

import com.workwithafridi.momoney.data.mock.DemoFixtures
import com.workwithafridi.momoney.data.mock.MockTradingRepository
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.Valuation
import com.workwithafridi.momoney.domain.model.ValuationCheckpoint
import com.workwithafridi.momoney.domain.model.Wallet
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.MarketStatsCalculator
import com.workwithafridi.momoney.domain.trading.OrderValidation
import com.workwithafridi.momoney.domain.trading.PortfolioCalculator
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeCalculator
import com.workwithafridi.momoney.domain.trading.TradeResult
import com.workwithafridi.momoney.domain.usecase.ExecuteTradeUseCase
import com.workwithafridi.momoney.domain.usecase.ObserveMarketStatusUseCase
import com.workwithafridi.momoney.domain.usecase.ObservePortfolioUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ProductionRulesTest {
    private val time = MutableTime(1_797_931_800_000L)
    private val policy = PriceFreshnessPolicy()
    private fun live(generation: Long = 3) =
        ConnectionStatus(ConnectionState.LIVE, MarketDataSource.BINANCE, time.now, 0, "test", generation = generation)

    @Test
    fun freshnessRequiresCurrentGenerationPositivePriceAndMonotonicAge() {
        val quote = Quote(dec("100"), time.now, MarketDataSource.BINANCE, receivedAtElapsedMillis = 1_000, connectionGeneration = 3)
        assertIs<PriceFreshness.Fresh>(policy.evaluate(quote, live(), nowElapsedMillis = 6_000))
        assertIs<PriceFreshness.Stale>(policy.evaluate(quote, live(), nowElapsedMillis = 6_001))
        assertIs<PriceFreshness.Stale>(policy.evaluate(quote, live(generation = 4), nowElapsedMillis = 1_000), "older connection")
        assertIs<PriceFreshness.Stale>(policy.evaluate(quote, live().copy(state = ConnectionState.RECONNECTING), 1_000))
        assertIs<PriceFreshness.Stale>(policy.evaluate(quote.copy(price = dec("0")), live(), 1_000))
        // Wall-clock jumps don't matter: only the monotonic receipt time counts.
        assertIs<PriceFreshness.Fresh>(policy.evaluate(quote.copy(timestampMillis = 0), live(), 2_000))
    }

    @Test
    fun fullBalanceSellLiquidatesDustBelowMinimum() {
        val wallet = Wallet.initial().copy(btc = dec("0.00000900"))
        val price = dec("50000") // dust worth $0.45
        assertEquals(OrderValidation.Valid, TradeCalculator.estimate(TradeSide.SELL, dec("0.000009"), AmountUnit.BTC, price, wallet).validation)
        assertEquals(
            OrderValidation.Invalid(RejectionReason.BELOW_MINIMUM),
            TradeCalculator.estimate(TradeSide.SELL, dec("0.000008"), AmountUnit.BTC, price, wallet).validation,
        )
        assertEquals(
            OrderValidation.Invalid(RejectionReason.BELOW_MINIMUM),
            TradeCalculator.estimate(TradeSide.BUY, dec("0.99"), AmountUnit.USD, price, wallet).validation,
        )
    }

    @Test
    fun cashOnlyPortfolioIsValuedWithoutAPrice() {
        val fresh = DemoFixtures.freshAccount()
        val snapshot = PortfolioCalculator.calculate(fresh, null, PriceFreshness.Unavailable)
        assertDecimalEquals("10000", snapshot.totalValue)
        assertDecimalEquals("0", snapshot.btcValue)
        assertDecimalEquals("0", snapshot.totalPnl)
        assertEquals(Valuation.CashOnly, snapshot.valuation, "cash needs no price: exact, not unavailable")

        val holding = PortfolioCalculator.calculate(DemoFixtures.populatedAccount(), null, PriceFreshness.Unavailable)
        assertNull(holding.totalValue, "BTC without a price is unknown, never zero")
        assertNull(holding.btcValue)
    }

    @Test
    fun liveStatsTrackTheTradePrice() {
        val base = MarketStatsCalculator.of(dec("100"), dec("110"), dec("90"), dec("5"), last = dec("105"))
        val moved = MarketStatsCalculator.withLivePrice(base, Quote(dec("120"), 0, MarketDataSource.BINANCE))
        assertDecimalEquals("120", moved.high)
        assertDecimalEquals("20", moved.change)
        assertDecimalEquals("20", moved.changePercent)
        assertEquals(base, MarketStatsCalculator.withLivePrice(base, null))
    }

    @Test
    fun executionUsesTheRawQuoteAndResolvesUncertainCommits() = runTest {
        val quote = Quote(dec("50000.12"), time.now, MarketDataSource.BINANCE, connectionGeneration = 3, marketTradeId = 99)
        val market = StubMarket(quote, live())
        val committed = DemoFixtures.populatedAccount().trades.first().copy(intentId = "lost")

        // The write throws after committing (e.g. the connection dropped on COMMIT's reply).
        val flaky = object : TradingRepository by MockTradingRepository(time, processingDelayMillis = 0) {
            override suspend fun executeMarketOrder(order: MarketOrder, quote: Quote): TradeResult = error("disk I/O error")
            override suspend fun tradeForIntent(intentId: String): Trade? = committed.takeIf { intentId == "lost" }
        }
        val execute = ExecuteTradeUseCase(market, flaky, time, policy)
        assertEquals(committed, assertIs<TradeResult.Filled>(execute(MarketOrder("lost", TradeSide.BUY, dec("10"), AmountUnit.USD))).trade)
        assertEquals(TradeResult.Rejected(RejectionReason.STORAGE_FAILURE), execute(MarketOrder("other", TradeSide.BUY, dec("10"), AmountUnit.USD)))

        // Happy path: the exact captured quote reaches the ledger.
        val trading = MockTradingRepository(time, processingDelayMillis = 0)
        val filled = assertIs<TradeResult.Filled>(ExecuteTradeUseCase(market, trading, time, policy)(MarketOrder("ok", TradeSide.BUY, dec("10"), AmountUnit.USD)))
        assertDecimalEquals("50000.12", filled.trade.price)
        assertEquals(99L, filled.trade.marketTradeId)
    }

    @Test
    fun ordersComposedBeforeAResetAreRejected() = runTest {
        val trading = MockTradingRepository(time, processingDelayMillis = 0)
        val quote = Quote(dec("50000"), time.now, MarketDataSource.BINANCE)
        trading.resetAccount()
        assertEquals(
            TradeResult.Rejected(RejectionReason.ACCOUNT_CHANGED),
            trading.executeMarketOrder(MarketOrder("x", TradeSide.BUY, dec("10"), AmountUnit.USD, accountEpoch = 0), quote),
        )
    }

    @Test
    fun cashOnlyPortfolioIsExactWhileOfflineOrStale() = runTest {
        val cashAfterRoundTrip = DemoFixtures.freshAccount() // no BTC: value is exactly the cash
        val checkpoint = ValuationCheckpoint(0, 0, dec("90000"), null, null, valuedAtMillis = 1_234)
        val trading = object : TradingRepository by MockTradingRepository(time, cashAfterRoundTrip, processingDelayMillis = 0) {
            override val lastValuation: StateFlow<ValuationCheckpoint?> = MutableStateFlow(checkpoint)
        }
        val offline = StubMarket(null, live().copy(state = ConnectionState.OFFLINE))
        val portfolio = ObservePortfolioUseCase(trading, ObserveMarketStatusUseCase(offline, time, policy, sampleMillis = 0)).invoke().first()
        assertEquals(Valuation.CashOnly, portfolio.valuation)
        assertDecimalEquals("10000", portfolio.totalValue)

        val stale = PortfolioCalculator.calculate(cashAfterRoundTrip, Quote(dec("90000"), 0, MarketDataSource.BINANCE), PriceFreshness.Stale(9_000))
        assertEquals(Valuation.CashOnly, stale.valuation)
        val live = PortfolioCalculator.calculate(cashAfterRoundTrip, Quote(dec("90000"), 7, MarketDataSource.BINANCE), PriceFreshness.Fresh(0))
        assertEquals(Valuation.Live(7), live.valuation, "with a live feed, cash-only still reads as live")
    }

    @Test
    fun offlinePortfolioUsesTheLastCheckpointMarkedStale() = runTest {
        val account = DemoFixtures.populatedAccount()
        val checkpoint = ValuationCheckpoint(account.wallet.revision, 0, dec("90000"), null, null, valuedAtMillis = 1_234)
        val trading = object : TradingRepository by MockTradingRepository(time, account, processingDelayMillis = 0) {
            override val lastValuation: StateFlow<ValuationCheckpoint?> = MutableStateFlow(checkpoint)
        }
        val market = StubMarket(null, live().copy(state = ConnectionState.OFFLINE))
        val portfolio = ObservePortfolioUseCase(trading, ObserveMarketStatusUseCase(market, time, policy, sampleMillis = 0)).invoke().first()
        assertEquals(Valuation.Stale(1_234), portfolio.valuation)
        assertDecimalEquals((account.wallet.usd + account.wallet.btc * dec("90000")).toStringExpanded(), portfolio.totalValue)
    }

    private class StubMarket(quote: Quote?, connection: ConnectionStatus) : MarketRepository {
        override val latestQuote: StateFlow<Quote?> = MutableStateFlow(quote)
        override val connection: StateFlow<ConnectionStatus> = MutableStateFlow(connection)
        override fun candles(interval: CandleInterval) = emptyFlow<CandleSeriesState>()
        override fun dailyStats() = flowOf<MarketStats?>(null)
        override fun refreshCandles(interval: CandleInterval) = Unit
        override suspend fun reconnect() = Unit
    }
}

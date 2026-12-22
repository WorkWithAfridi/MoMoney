package com.workwithafridi.momoney

import com.workwithafridi.momoney.data.mock.DemoMarketData
import com.workwithafridi.momoney.data.mock.DemoMarketScenario
import com.workwithafridi.momoney.data.mock.MockMarketConfig
import com.workwithafridi.momoney.data.mock.MockMarketRepository
import com.workwithafridi.momoney.data.mock.MockTradingRepository
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeResult
import com.workwithafridi.momoney.domain.usecase.ExecuteTradeUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MarketRepositoryTest {
    private val now = 1_797_931_800_000L

    @Test
    fun generatedCandlesAreValidAndDeterministic() {
        CandleInterval.entries.forEach { interval ->
            val a = DemoMarketData.candles(interval, now)
            val b = DemoMarketData.candles(interval, now)
            assertEquals(a, b)
            assertEquals(DemoMarketData.HISTORY_SIZE, a.size)
            a.zipWithNext().forEach { (prev, next) ->
                assertEquals(interval.durationMillis, next.openTimeMillis - prev.openTimeMillis)
            }
            a.forEach { c ->
                assertTrue(c.high >= c.open && c.high >= c.close && c.low <= c.open && c.low <= c.close, "invalid OHLC $c")
                assertTrue(c.volume.signum() > 0)
            }
            assertTrue(!a.last().isClosed && a.dropLast(1).all { it.isClosed })
            assertDecimalEquals("94250.00", a.last().close)
        }
    }

    @Test
    fun tickUpdatesQuoteAndLiveCandle() = runTest {
        val time = MutableTime(now)
        val repo = MockMarketRepository(backgroundScope, time, MockMarketConfig(autoStart = false, candleLoadDelayMillis = 0))
        time.now += 1_000
        repo.tick()
        val quote = repo.latestQuote.value!!
        assertEquals(time.now, quote.timestampMillis)
        val state = repo.candles(CandleInterval.ONE_MINUTE).first { it is CandleSeriesState.Ready } as CandleSeriesState.Ready
        assertEquals(0, state.candles.last().close.compareTo(quote.price))
    }

    @Test
    fun staleAndDisconnectedQuotesBlockTrading() = runTest {
        val time = MutableTime(now)
        val market = MockMarketRepository(backgroundScope, time, MockMarketConfig(autoStart = false, reconnectDelayMillis = 0))
        val trading = MockTradingRepository(time, processingDelayMillis = 0)
        val policy = PriceFreshnessPolicy()
        val execute = ExecuteTradeUseCase(market, trading, time, policy)
        val order = MarketOrder("1", TradeSide.BUY, dec("100"), AmountUnit.USD)

        assertEquals(TradeResult.Rejected(RejectionReason.PRICE_UNAVAILABLE), execute(order))

        market.setScenario(DemoMarketScenario.LIVE) // connects + first tick
        assertEquals(ConnectionState.LIVE, market.connection.value.state)
        time.now += 6_000
        assertIs<PriceFreshness.Stale>(policy.evaluate(market.latestQuote.value, market.connection.value, time.now))
        assertEquals(TradeResult.Rejected(RejectionReason.STALE_PRICE), execute(order))

        market.tick()
        assertIs<TradeResult.Filled>(execute(order))

        market.setScenario(DemoMarketScenario.DISCONNECTED)
        assertEquals(TradeResult.Rejected(RejectionReason.STALE_PRICE), execute(order.copy(intentId = "2")))

        market.reconnect()
        assertEquals(ConnectionState.LIVE, market.connection.value.state)
        assertEquals(1, market.connection.value.reconnectAttempts)
    }
}

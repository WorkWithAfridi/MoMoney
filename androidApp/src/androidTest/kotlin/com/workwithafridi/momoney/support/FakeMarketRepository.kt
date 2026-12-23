package com.workwithafridi.momoney.support

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.mock.DemoMarketData
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.trading.MarketStatsCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Deterministic stand-in for the Binance feed: a fixed price re-published as fresh trade quotes
 * while [ticking] and Live, seeded candles for every interval, and controllable connection state.
 * It stands in for the network only; trading, persistence and presentation are production code.
 */
class FakeMarketRepository(scope: CoroutineScope, private val time: TimeProvider) : MarketRepository {
    val price = MutableStateFlow(BigDecimal.parseString(PRICE))
    val ticking = MutableStateFlow(true)

    private val _latestQuote = MutableStateFlow<Quote?>(null)
    override val latestQuote: StateFlow<Quote?> = _latestQuote.asStateFlow()

    private val _connection = MutableStateFlow(
        ConnectionStatus(ConnectionState.LIVE, MarketDataSource.BINANCE, null, 0, "test-feed", generation = 1),
    )
    override val connection: StateFlow<ConnectionStatus> = _connection.asStateFlow()
    private var tradeId = 0L

    init {
        scope.launch {
            while (true) {
                if (ticking.value && _connection.value.state == ConnectionState.LIVE) publish()
                delay(250)
            }
        }
    }

    private fun publish() {
        val now = time.nowMillis()
        _latestQuote.value = Quote(
            price = price.value,
            timestampMillis = now,
            source = MarketDataSource.BINANCE,
            receivedAtElapsedMillis = time.elapsedMillis(),
            marketTradeId = ++tradeId,
            connectionGeneration = _connection.value.generation,
        )
        _connection.update { it.copy(lastMessageAtMillis = now) }
    }

    /** Non-live states start a new generation, so the previous quote is never executable again. */
    fun setState(state: ConnectionState) {
        _connection.update { it.copy(state = state, generation = it.generation + 1, detail = null) }
    }

    override fun candles(interval: CandleInterval): Flow<CandleSeriesState> =
        flowOf(CandleSeriesState.Ready(interval, DemoMarketData.candles(interval, time.nowMillis(), PRICE.toDouble(), count = 200)))

    override fun dailyStats(): Flow<MarketStats?> = flowOf(
        MarketStatsCalculator.of(
            open = BigDecimal.parseString("48000"),
            high = BigDecimal.parseString("51000"),
            low = BigDecimal.parseString("47500"),
            volume = BigDecimal.parseString("1234.5"),
            last = BigDecimal.parseString(PRICE),
        ),
    )

    override fun refreshCandles(interval: CandleInterval) = Unit
    override suspend fun reconnect() = setState(ConnectionState.LIVE)

    companion object {
        /** $1,000 buys exactly 0.02 BTC at this price, so assertions are exact. */
        const val PRICE = "50000"
    }
}

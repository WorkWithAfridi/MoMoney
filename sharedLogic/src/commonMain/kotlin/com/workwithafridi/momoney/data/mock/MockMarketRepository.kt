package com.workwithafridi.momoney.data.mock

import com.workwithafridi.momoney.core.decimal.toDisplayDouble
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.trading.MarketStatsCalculator
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.repository.MarketRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.random.Random

/** Network conditions the demo feed can simulate, so every market UI state can be reviewed. */
enum class DemoMarketScenario(val title: String, val description: String) {
    LIVE("Live", "Simulated ticks every second"),
    STALE("Stale price", "Connected, but price updates stop"),
    DISCONNECTED("Disconnected", "Stream drops; last price is retained"),
    OFFLINE_NO_DATA("Offline, no cache", "No price and no chart data available"),
    CHART_ERROR("Chart failure", "Price streams, candle history fails to load"),
}

/** Demo-only controls. Not part of [MarketRepository]; production implementations don't have them. */
interface MarketSimulationControls {
    val scenario: StateFlow<DemoMarketScenario>
    fun setScenario(scenario: DemoMarketScenario)
}

data class MockMarketConfig(
    val seed: Int = DemoMarketData.DEFAULT_SEED,
    val anchorPrice: Double = DemoMarketData.DEFAULT_ANCHOR_PRICE,
    val tickIntervalMillis: Long = 1_000L,
    val connectDelayMillis: Long = 900L,
    val candleLoadDelayMillis: Long = 650L,
    val reconnectDelayMillis: Long = 1_600L,
    /** When false, nothing runs until [MockMarketRepository.start]; use [MockMarketRepository.tick] in tests. */
    val autoStart: Boolean = true,
)

/**
 * In-memory SIMULATED market feed. A seeded random walk drives a single quote stream and keeps
 * candles for every interval in sync, mimicking the future REST history + WebSocket merge.
 */
class MockMarketRepository(
    private val scope: CoroutineScope,
    private val time: TimeProvider,
    private val config: MockMarketConfig = MockMarketConfig(),
) : MarketRepository, MarketSimulationControls {

    private val random = Random(config.seed)
    private val series = MutableStateFlow<Map<CandleInterval, List<Candle>>>(emptyMap())
    private val refreshTokens = MutableStateFlow<Map<CandleInterval, Int>>(emptyMap())
    private val _latestQuote = MutableStateFlow<Quote?>(null)
    private val _connection = MutableStateFlow(
        ConnectionStatus(
            state = ConnectionState.CONNECTING,
            source = MarketDataSource.SIMULATED,
            lastMessageAtMillis = null,
            reconnectAttempts = 0,
            endpoint = SIMULATED_ENDPOINT,
        ),
    )
    private val _scenario = MutableStateFlow(DemoMarketScenario.LIVE)
    private var lastPrice = config.anchorPrice
    private var tickerJob: Job? = null

    override val latestQuote: StateFlow<Quote?> = _latestQuote.asStateFlow()
    override val connection: StateFlow<ConnectionStatus> = _connection.asStateFlow()
    override val scenario: StateFlow<DemoMarketScenario> = _scenario.asStateFlow()

    init {
        seedHistory()
        if (config.autoStart) start()
    }

    private fun seedHistory() {
        val now = time.nowMillis()
        series.value = CandleInterval.entries.associateWith {
            DemoMarketData.candles(it, now, config.anchorPrice, seed = config.seed)
        }
        lastPrice = config.anchorPrice
    }

    /** Connects (after a short simulated handshake) and starts ticking. */
    fun start() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            delay(config.connectDelayMillis)
            markLive()
            while (isActive) {
                delay(config.tickIntervalMillis)
                if (_scenario.value == DemoMarketScenario.LIVE || _scenario.value == DemoMarketScenario.CHART_ERROR) {
                    tick()
                }
            }
        }
    }

    fun stop() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun markLive() {
        tick()
        _connection.update { it.copy(state = ConnectionState.LIVE, detail = null) }
    }

    /** Advances the simulation by one deterministic price tick. */
    fun tick() {
        val now = time.nowMillis()
        val minuteSigma = 0.00055
        val perTick = minuteSigma * kotlin.math.sqrt(config.tickIntervalMillis / 60_000.0)
        lastPrice *= exp(DemoMarketData.gaussian(random) * perTick)
        val price = DemoMarketData.cents(lastPrice)
        _latestQuote.value = Quote(price, now, MarketDataSource.SIMULATED, receivedAtElapsedMillis = time.elapsedMillis())
        _connection.update { it.copy(lastMessageAtMillis = now) }
        series.update { current -> current.mapValues { (interval, candles) -> applyTick(interval, candles, now, lastPrice) } }
    }

    private fun applyTick(interval: CandleInterval, candles: List<Candle>, now: Long, price: Double): List<Candle> {
        val last = candles.lastOrNull() ?: return candles
        val bucket = DemoMarketData.alignedOpenTime(now, interval)
        val volumeStep = 0.04 + random.nextDouble() * 0.15
        return if (bucket > last.openTimeMillis) {
            val closed = last.copy(isClosed = true)
            val open = last.close.toDisplayDouble()
            val fresh = DemoMarketData.candle(bucket, open, maxOf(open, price), minOf(open, price), price, volumeStep, closed = false)
            (candles.dropLast(1) + closed + fresh).takeLast(DemoMarketData.HISTORY_SIZE + 60)
        } else {
            val updated = DemoMarketData.candle(
                openTime = last.openTimeMillis,
                open = last.open.toDisplayDouble(),
                high = maxOf(last.high.toDisplayDouble(), price),
                low = minOf(last.low.toDisplayDouble(), price),
                close = price,
                volume = last.volume.toDisplayDouble() + volumeStep,
                closed = false,
            )
            candles.dropLast(1) + updated
        }
    }

    override fun candles(interval: CandleInterval): Flow<CandleSeriesState> =
        refreshTokens.map { it[interval] ?: 0 }.distinctUntilChanged().flatMapLatest {
            flow {
                emit(CandleSeriesState.Loading)
                delay(config.candleLoadDelayMillis)
                val intervalSeries = series.map { it[interval].orEmpty() }.distinctUntilChanged()
                emitAll(
                    combine(intervalSeries, _scenario) { candles, scenario ->
                        when (scenario) {
                            DemoMarketScenario.CHART_ERROR ->
                                CandleSeriesState.Failed("Couldn't load candle history (simulated failure).")
                            DemoMarketScenario.OFFLINE_NO_DATA ->
                                CandleSeriesState.Failed("You're offline and no cached candles are available.")
                            else -> CandleSeriesState.Ready(interval, candles)
                        }
                    },
                )
            }
        }

    override fun dailyStats(): Flow<MarketStats?> = candles(CandleInterval.ONE_HOUR).map { state ->
        (state as? CandleSeriesState.Ready)?.let { MarketStatsCalculator.fromHourly(it.candles) }
    }

    override fun refreshCandles(interval: CandleInterval) {
        refreshTokens.update { it + (interval to ((it[interval] ?: 0) + 1)) }
    }

    override suspend fun reconnect() {
        _connection.update { it.copy(state = ConnectionState.RECONNECTING, reconnectAttempts = it.reconnectAttempts + 1, detail = null) }
        delay(config.reconnectDelayMillis)
        _scenario.value = DemoMarketScenario.LIVE
        if (_latestQuote.value == null) seedHistory()
        markLive()
        CandleInterval.entries.forEach(::refreshCandles)
    }

    override fun setScenario(scenario: DemoMarketScenario) {
        _scenario.value = scenario
        when (scenario) {
            DemoMarketScenario.LIVE, DemoMarketScenario.CHART_ERROR -> {
                if (_latestQuote.value == null) seedHistory()
                markLive()
            }
            DemoMarketScenario.STALE -> _connection.update { it.copy(state = ConnectionState.LIVE, detail = "No price updates received") }
            DemoMarketScenario.DISCONNECTED -> _connection.update {
                it.copy(state = ConnectionState.DISCONNECTED, detail = "Simulated network loss")
            }
            DemoMarketScenario.OFFLINE_NO_DATA -> {
                _latestQuote.value = null
                _connection.update {
                    it.copy(state = ConnectionState.DISCONNECTED, lastMessageAtMillis = null, detail = "Device offline (simulated)")
                }
            }
        }
        CandleInterval.entries.forEach(::refreshCandles)
    }

    companion object {
        /** Clearly not a real endpoint: the demo feed runs entirely on-device. */
        const val SIMULATED_ENDPOINT = "on-device simulator"
    }
}

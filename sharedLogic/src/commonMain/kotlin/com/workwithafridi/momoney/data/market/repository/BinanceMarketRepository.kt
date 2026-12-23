package com.workwithafridi.momoney.data.market.repository

import com.workwithafridi.momoney.core.network.toDataError
import com.workwithafridi.momoney.core.platform.NetworkMonitor
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.market.local.CandleCache
import com.workwithafridi.momoney.data.market.mapper.BinanceParsers
import com.workwithafridi.momoney.data.market.mapper.StreamEvent
import com.workwithafridi.momoney.data.market.remote.BinanceRestApi
import com.workwithafridi.momoney.data.market.remote.BinanceStreams
import com.workwithafridi.momoney.data.market.remote.MarketStreamTransport
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.repository.MarketRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

data class BinanceMarketConfig(
    val streamBaseUrl: String = BinanceStreams.DEFAULT_BASE_URL,
    val historyLimit: Int = BinanceRestApi.DEFAULT_LIMIT,
    /** Upper bound of candles kept in memory per interval. */
    val maxCandles: Int = 500,
    val backoff: Backoff = Backoff(),
    /** Reconnect when the stream is silent this long (BTCUSDT trades arrive many times a second). */
    val silenceTimeoutMillis: Long = 15_000,
    val statsRefreshMillis: Long = 60_000,
    val statsRetryMillis: Long = 15_000,
    /** `lastMessageAtMillis` is published at most this often to avoid recomposing on every frame. */
    val connectionPublishMillis: Long = 1_000,
    /**
     * A loss of connectivity must last this long before the socket is torn down and the state
     * becomes Offline, so a network handover (Wi-Fi ↔ cellular) does not flash Offline. Kept well
     * under the 5 s freshness limit: no quote older than that can execute during the grace.
     */
    val offlineGraceMillis: Long = 2_000,
    val autoStart: Boolean = true,
)

/**
 * Production market data: Binance public REST history + one WebSocket per app.
 *
 * - **One connection lifecycle.** A single `collectLatest` over (foreground, online, restart)
 *   owns the socket, so there is never more than one connection or reconnect loop. Background,
 *   offline and manual reconnects all restart it cleanly.
 * - **Generations.** Every connection gets a new generation; frames and quotes from an older
 *   generation are ignored and never executable.
 * - **Streams.** Trades provide the raw execution quote; klines for all four intervals are
 *   subscribed at once, so switching the chart interval needs no resubscription and events are
 *   routed by their own interval field.
 * - **History.** Fetched per interval on demand, merged with live updates by open time
 *   ([CandleMerger]), cancelled when the last subscriber leaves, refreshed after reconnects,
 *   and cached so the chart can be restored offline.
 */
@OptIn(FlowPreview::class)
class BinanceMarketRepository(
    private val scope: CoroutineScope,
    private val rest: BinanceRestApi,
    private val transport: MarketStreamTransport,
    private val cache: CandleCache,
    private val time: TimeProvider,
    private val network: NetworkMonitor,
    private val config: BinanceMarketConfig = BinanceMarketConfig(),
    private val random: Random = Random.Default,
) : MarketRepository {

    private val streamUrl = BinanceStreams.combinedUrl(config.streamBaseUrl, intervals = CandleInterval.entries.map { it.label })

    private val _latestQuote = MutableStateFlow<Quote?>(null)
    override val latestQuote: StateFlow<Quote?> = _latestQuote.asStateFlow()

    private val _connection = MutableStateFlow(
        ConnectionStatus(
            state = ConnectionState.CONNECTING,
            source = MarketDataSource.BINANCE,
            lastMessageAtMillis = null,
            reconnectAttempts = 0,
            endpoint = config.streamBaseUrl.removePrefix("wss://"),
        ),
    )
    override val connection: StateFlow<ConnectionStatus> = _connection.asStateFlow()

    private val _stats = MutableStateFlow<MarketStats?>(null)

    private val foreground = MutableStateFlow(true)
    private val restartToken = MutableStateFlow(0)
    private var everLive = false
    private var lastPublishedElapsed = Long.MIN_VALUE

    /** Per-interval chart state. Updated with CAS (`update`) from the stream and history jobs. */
    private data class Series(
        val candles: List<Candle> = emptyList(),
        val historyLoaded: Boolean = false,
        val hasCache: Boolean = false,
        val error: String? = null,
    )

    private val series = MutableStateFlow(CandleInterval.entries.associateWith { Series() })
    private val subscriptionLock = Mutex()
    private val subscribers = mutableMapOf<CandleInterval, Int>()
    private val historyJobs = mutableMapOf<CandleInterval, Job>()

    init {
        if (config.autoStart) start()
    }

    fun start() {
        scope.launch { runConnectionLifecycle() }
        scope.launch { runStatsLoop() }
    }

    /** Called by the app's process lifecycle: the socket is closed while the app is in the background. */
    fun setForeground(isForeground: Boolean) {
        foreground.value = isForeground
    }

    override suspend fun reconnect() {
        restartToken.update { it + 1 }
    }

    override fun dailyStats(): Flow<MarketStats?> = _stats.asStateFlow()

    override fun candles(interval: CandleInterval): Flow<CandleSeriesState> = flow {
        subscribe(interval)
        try {
            emitAll(
                series.map { it.getValue(interval).toState(interval) }.distinctUntilChanged(),
            )
        } finally {
            withContext(NonCancellable) { unsubscribe(interval) }
        }
    }

    override fun refreshCandles(interval: CandleInterval) {
        scope.launch { subscriptionLock.withLock { startHistoryLocked(interval, force = true) } }
    }

    // ---------- Connection lifecycle ----------

    private suspend fun runConnectionLifecycle() {
        // The first value applies immediately (a cold start offline shows Offline at once);
        // later drops are debounced and cancelled if connectivity returns within the grace.
        val online = network.isOnline
            .withIndex()
            .debounce { (index, isOnline) -> if (isOnline || index == 0) 0L else config.offlineGraceMillis }
            .map { it.value }
        combine(foreground, online, restartToken) { fg, isOnline, token -> Triple(fg, isOnline, token) }
            .distinctUntilChanged()
            .collectLatest { (isForeground, isOnline, _) ->
                when {
                    !isOnline -> setState(ConnectionState.OFFLINE, "No internet connection")
                    !isForeground -> setState(ConnectionState.DISCONNECTED, "Paused while MoMoney is in the background")
                    else -> connectWithBackoff()
                }
            }
    }

    private suspend fun connectWithBackoff() {
        var attempt = 0
        // "Reconnecting" means an established connection dropped unexpectedly. Deliberate
        // (re)starts — first launch, returning online or to the foreground, a manual reconnect —
        // and failed attempts before any data arrived read as "Connecting".
        var dropped = false
        while (true) {
            val generation = _connection.value.generation + 1
            _connection.update {
                it.copy(
                    state = if (dropped) ConnectionState.RECONNECTING else ConnectionState.CONNECTING,
                    generation = generation,
                    reconnectAttempts = attempt,
                )
            }
            var delivered = false
            val reason = try {
                transport.open(streamUrl)
                    .timeout(config.silenceTimeoutMillis.milliseconds)
                    .collect { text ->
                        if (onFrame(text, generation)) delivered = true
                    }
                "The market stream was closed by the server"
            } catch (e: TimeoutCancellationException) {
                "No market data for ${config.silenceTimeoutMillis / 1000}s"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toDataError().message
            }
            // A connection that delivered data was healthy: start the backoff from scratch.
            attempt = if (delivered) 1 else attempt + 1
            if (delivered) dropped = true
            val retryState = if (dropped) ConnectionState.RECONNECTING else ConnectionState.CONNECTING
            _connection.update { it.copy(state = retryState, reconnectAttempts = attempt, detail = reason) }
            delay(config.backoff.delayFor(attempt, random))
        }
    }

    private fun setState(state: ConnectionState, detail: String?) {
        // Bumping the generation invalidates the last quote for execution immediately.
        _connection.update { it.copy(state = state, detail = detail, generation = it.generation + 1) }
    }

    /** Handles one frame; returns true if it was a valid event of the current connection. */
    private fun onFrame(text: String, generation: Long): Boolean {
        if (generation != _connection.value.generation) return false // obsolete socket callback
        val event = BinanceParsers.parseStreamFrame(text) ?: return false
        val now = time.nowMillis()
        val elapsed = time.elapsedMillis()
        when (event) {
            is StreamEvent.Trade -> {
                val previous = _latestQuote.value
                // Trade IDs increase monotonically per symbol; drop out-of-order frames.
                if (previous == null || previous.connectionGeneration != generation || (previous.marketTradeId ?: -1) < event.tradeId) {
                    _latestQuote.value = Quote(
                        price = event.price,
                        timestampMillis = now,
                        source = MarketDataSource.BINANCE,
                        receivedAtElapsedMillis = elapsed,
                        exchangeTimeMillis = event.tradeTimeMillis,
                        marketTradeId = event.tradeId,
                        connectionGeneration = generation,
                    )
                }
            }
            is StreamEvent.Kline -> onKline(event.interval, event.candle)
        }
        markLive(now, elapsed)
        return true
    }

    private fun markLive(now: Long, elapsed: Long) {
        val current = _connection.value
        if (current.state != ConnectionState.LIVE) {
            val isReconnect = everLive
            everLive = true
            lastPublishedElapsed = elapsed
            _connection.update { it.copy(state = ConnectionState.LIVE, lastMessageAtMillis = now, reconnectAttempts = 0, detail = null) }
            if (isReconnect) refreshAfterReconnect()
        } else if (elapsed - lastPublishedElapsed >= config.connectionPublishMillis) {
            lastPublishedElapsed = elapsed
            _connection.update { it.copy(lastMessageAtMillis = now) }
        }
    }

    private fun onKline(interval: CandleInterval, candle: Candle) {
        var closedNow: Candle? = null
        series.update { all ->
            val s = all.getValue(interval)
            val merged = CandleMerger.applyUpdate(s.candles, candle, config.maxCandles)
            if (candle.isClosed && s.candles.lastOrNull()?.let { it.openTimeMillis == candle.openTimeMillis && !it.isClosed } == true) {
                closedNow = candle
            }
            all + (interval to s.copy(candles = merged))
        }
        // Persist candles once, when they close: never a database write per tick.
        closedNow?.let { closed -> scope.launch { saveToCache(interval, listOf(closed)) } }
    }

    /** After a reconnect, history may have gaps: refetch what is on screen, invalidate the rest. */
    private fun refreshAfterReconnect() {
        scope.launch {
            subscriptionLock.withLock {
                CandleInterval.entries.forEach { interval ->
                    if ((subscribers[interval] ?: 0) > 0) startHistoryLocked(interval, force = true)
                    else series.update { it + (interval to it.getValue(interval).copy(historyLoaded = false)) }
                }
            }
        }
        scope.launch { refreshStatsOnce() }
    }

    // ---------- History ----------

    private suspend fun subscribe(interval: CandleInterval) = subscriptionLock.withLock {
        subscribers[interval] = (subscribers[interval] ?: 0) + 1
        val s = series.value.getValue(interval)
        if (!s.historyLoaded) startHistoryLocked(interval, force = false)
    }

    private suspend fun unsubscribe(interval: CandleInterval) = subscriptionLock.withLock {
        val remaining = ((subscribers[interval] ?: 1) - 1).coerceAtLeast(0)
        subscribers[interval] = remaining
        // Rapid interval switches: abandon fetches nobody is waiting for.
        if (remaining == 0) historyJobs.remove(interval)?.cancel()
    }

    private fun startHistoryLocked(interval: CandleInterval, force: Boolean) {
        if (!force && historyJobs[interval]?.isActive == true) return
        historyJobs.remove(interval)?.cancel()
        historyJobs[interval] = scope.launch {
            if (!series.value.getValue(interval).hasCache && series.value.getValue(interval).candles.isEmpty()) restoreCache(interval)
            series.update { it + (interval to it.getValue(interval).copy(error = null)) }
            try {
                val history = rest.klines(interval, config.historyLimit)
                series.update { all ->
                    val s = all.getValue(interval)
                    all + (interval to s.copy(
                        candles = CandleMerger.mergeHistory(s.candles, history, config.maxCandles),
                        historyLoaded = true,
                        error = null,
                    ))
                }
                saveToCache(interval, history)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                series.update { it + (interval to it.getValue(interval).copy(error = e.toDataError().message)) }
            }
        }
    }

    private suspend fun restoreCache(interval: CandleInterval) {
        val cached = runCatching { cache.load(interval, config.historyLimit) }.getOrDefault(emptyList())
        if (cached.isEmpty()) return
        series.update { all ->
            val s = all.getValue(interval)
            all + (interval to s.copy(
                candles = CandleMerger.mergeCache(s.candles, cached, config.maxCandles),
                hasCache = true,
            ))
        }
    }

    private fun Series.toState(interval: CandleInterval): CandleSeriesState = when {
        historyLoaded -> CandleSeriesState.Ready(interval, candles)
        // Restored cache (possibly topped up by live candles) while history is unavailable.
        hasCache && candles.isNotEmpty() -> CandleSeriesState.Ready(interval, candles, isFromCache = true)
        error != null -> CandleSeriesState.Failed(error)
        else -> CandleSeriesState.Loading
    }

    // ---------- 24h statistics ----------

    private suspend fun runStatsLoop() {
        combine(foreground, network.isOnline) { fg, online -> fg && online }
            .distinctUntilChanged()
            .collectLatest { active ->
                while (active) {
                    val ok = refreshStatsOnce()
                    delay(if (ok) config.statsRefreshMillis else config.statsRetryMillis)
                }
            }
    }

    private suspend fun refreshStatsOnce(): Boolean = try {
        _stats.value = rest.ticker24h()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false // keep the last known statistics; they are informational only
    }

    /** The cache is an optimisation: a failed write must never break the live feed. */
    private suspend fun saveToCache(interval: CandleInterval, candles: List<Candle>) {
        try {
            cache.save(interval, candles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // ignored: the next closed candle or history load writes again
        }
    }
}

package com.workwithafridi.momoney

import com.workwithafridi.momoney.core.network.createHttpClient
import com.workwithafridi.momoney.core.platform.ManualNetworkMonitor
import com.workwithafridi.momoney.data.market.local.InMemoryCandleCache
import com.workwithafridi.momoney.data.market.remote.BinanceRestApi
import com.workwithafridi.momoney.data.market.repository.Backoff
import com.workwithafridi.momoney.data.market.repository.BinanceMarketConfig
import com.workwithafridi.momoney.data.market.repository.BinanceMarketRepository
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BinanceMarketRepositoryTest {
    private val policy = PriceFreshnessPolicy()
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private class Env(
        val repo: BinanceMarketRepository,
        val transport: FakeStreamTransport,
        val network: ManualNetworkMonitor,
        val time: SchedulerTime,
        val restCalls: MutableList<String>,
        val cache: InMemoryCandleCache,
    )

    /** [klines] returns the REST body for an interval (null = HTTP 503). */
    private fun TestScope.env(
        cache: InMemoryCandleCache = InMemoryCandleCache(),
        klines: suspend (String) -> String? = { "[]" },
    ): Env {
        val time = SchedulerTime(testScheduler)
        val transport = FakeStreamTransport()
        val network = ManualNetworkMonitor()
        val calls = mutableListOf<String>()
        val engine = MockEngine.create {
            // Run requests on the test scheduler so virtual time also covers HTTP.
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
            val path = request.url.encodedPath
            calls += path + (request.url.parameters["interval"]?.let { "?$it" } ?: "")
            when (path) {
                "/api/v3/ticker/24hr" -> respond(Frames.TICKER, HttpStatusCode.OK, json)
                else -> klines(request.url.parameters["interval"]!!)?.let { respond(it, HttpStatusCode.OK, json) }
                    ?: respond("", HttpStatusCode.ServiceUnavailable)
            }
            }
        }
        val rest = BinanceRestApi(createHttpClient(engine), time, retry = com.workwithafridi.momoney.data.market.remote.RetryPolicy(maxAttempts = 1))
        val repo = BinanceMarketRepository(
            scope = backgroundScope,
            rest = rest,
            transport = transport,
            cache = cache,
            time = time,
            network = network,
            config = BinanceMarketConfig(backoff = Backoff(1_000, 8_000, jitter = 0.0)),
            random = Random(1),
        )
        runCurrent()
        return Env(repo, transport, network, time, calls, cache)
    }

    private fun Env.freshness() = policy.evaluate(repo.latestQuote.value, repo.connection.value, time.elapsedMillis())

    @Test
    fun opensOneCombinedStreamAndGoesLiveOnFirstTrade() = runTest {
        val env = env()
        assertEquals(1, env.transport.connections.value.size)
        assertEquals(
            "wss://data-stream.binance.vision/stream?streams=btcusdt@trade/btcusdt@kline_1m/btcusdt@kline_5m/btcusdt@kline_15m/btcusdt@kline_1h",
            env.transport.latest.url,
        )
        assertEquals(ConnectionState.CONNECTING, env.repo.connection.value.state)
        assertEquals(PriceFreshness.Unavailable, env.freshness())

        env.transport.latest.send(Frames.trade(1, "47142.03000000"))
        runCurrent()
        assertEquals(ConnectionState.LIVE, env.repo.connection.value.state)
        val quote = env.repo.latestQuote.value!!
        assertDecimalEquals("47142.03", quote.price)
        assertEquals(1L, quote.marketTradeId)
        assertEquals(env.repo.connection.value.generation, quote.connectionGeneration)
        assertIs<PriceFreshness.Fresh>(env.freshness())
    }

    @Test
    fun quoteExpiresWithoutNewEventsEvenWhileConnected() = runTest {
        val env = env()
        env.transport.latest.send(Frames.trade(1, "100"))
        runCurrent()
        advanceTimeBy(5_001)
        runCurrent()
        assertEquals(ConnectionState.LIVE, env.repo.connection.value.state, "socket is still open")
        assertIs<PriceFreshness.Stale>(env.freshness(), "but the price is not fresh")
    }

    @Test
    fun outOfOrderTradesAreIgnored() = runTest {
        val env = env()
        env.transport.latest.send(Frames.trade(10, "100"))
        env.transport.latest.send(Frames.trade(9, "90"))
        runCurrent()
        assertDecimalEquals("100", env.repo.latestQuote.value!!.price)
    }

    @Test
    fun dropReconnectsWithBackoffAndInvalidatesOldQuotes() = runTest {
        val env = env()
        val first = env.transport.latest
        first.send(Frames.trade(1, "100"))
        runCurrent()
        val oldGeneration = env.repo.connection.value.generation

        first.fail()
        runCurrent()
        assertEquals(ConnectionState.RECONNECTING, env.repo.connection.value.state)
        assertEquals(1, env.repo.connection.value.reconnectAttempts)
        assertTrue(env.repo.connection.value.detail!!.isNotBlank())

        env.transport.refuseNext = 1
        advanceTimeBy(1_001) // first retry after 1s: refused
        runCurrent()
        assertEquals(1, env.transport.connections.value.size)
        assertEquals(2, env.repo.connection.value.reconnectAttempts)
        advanceTimeBy(2_001) // second retry after 2s: succeeds
        runCurrent()
        assertEquals(2, env.transport.connections.value.size)
        assertTrue(env.repo.connection.value.generation > oldGeneration)
        assertIs<PriceFreshness.Stale>(env.freshness(), "a quote from the previous connection is never executable")

        first.send(Frames.trade(2, "999")) // obsolete socket callback
        env.transport.latest.send(Frames.trade(3, "101"))
        runCurrent()
        assertDecimalEquals("101", env.repo.latestQuote.value!!.price)
        assertIs<PriceFreshness.Fresh>(env.freshness())
        assertEquals(0, env.repo.connection.value.reconnectAttempts)
    }

    @Test
    fun silentStreamIsTreatedAsDead() = runTest {
        val env = env()
        env.transport.latest.send(Frames.trade(1, "100"))
        runCurrent()
        advanceTimeBy(15_001)
        runCurrent()
        assertEquals(ConnectionState.RECONNECTING, env.repo.connection.value.state)
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(2, env.transport.connections.value.size)
    }

    @Test
    fun serverCloseTriggersReconnect() = runTest {
        val env = env()
        env.transport.latest.send(Frames.trade(1, "100"))
        runCurrent()
        env.transport.latest.close()
        runCurrent()
        assertEquals(ConnectionState.RECONNECTING, env.repo.connection.value.state)
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(2, env.transport.connections.value.size)
    }

    @Test
    fun offlinePausesAttemptsAndOnlineReconnectsImmediately() = runTest {
        val env = env()
        env.transport.latest.send(Frames.trade(1, "100"))
        runCurrent()
        env.network.setOnline(false)
        runCurrent()
        assertEquals(ConnectionState.LIVE, env.repo.connection.value.state, "within the handover grace")
        advanceTimeBy(2_001)
        runCurrent()
        assertEquals(ConnectionState.OFFLINE, env.repo.connection.value.state)
        assertIs<PriceFreshness.Stale>(env.freshness())
        advanceTimeBy(120_000)
        runCurrent()
        assertEquals(1, env.transport.connections.value.size, "no retry storm while offline")

        env.network.setOnline(true)
        runCurrent()
        assertEquals(2, env.transport.connections.value.size)
    }

    @Test
    fun briefConnectivityBlipDoesNotDropTheConnection() = runTest {
        val env = env()
        env.transport.latest.send(Frames.trade(1, "100"))
        runCurrent()
        val generation = env.repo.connection.value.generation
        env.network.setOnline(false)
        advanceTimeBy(1_000)
        env.network.setOnline(true)
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(1, env.transport.connections.value.size, "socket kept across a handover")
        assertEquals(generation, env.repo.connection.value.generation)
        assertEquals(ConnectionState.LIVE, env.repo.connection.value.state)
    }

    @Test
    fun coldStartOfflineIsReportedImmediately() = runTest {
        val time = SchedulerTime(testScheduler)
        val network = ManualNetworkMonitor(initiallyOnline = false)
        val repo = BinanceMarketRepository(
            scope = backgroundScope,
            rest = BinanceRestApi(createHttpClient(MockEngine { respond("", HttpStatusCode.ServiceUnavailable) }), time),
            transport = FakeStreamTransport(),
            cache = InMemoryCandleCache(),
            time = time,
            network = network,
        )
        runCurrent()
        assertEquals(ConnectionState.OFFLINE, repo.connection.value.state)
    }

    @Test
    fun failedAttemptsBeforeAnyDataReadAsConnecting() = runTest {
        val env = env()
        env.transport.latest.fail()
        runCurrent()
        assertEquals(ConnectionState.CONNECTING, env.repo.connection.value.state)
        assertEquals(1, env.repo.connection.value.reconnectAttempts)
    }

    @Test
    fun returningToTheForegroundReadsAsConnectingNotReconnecting() = runTest {
        val env = env()
        env.transport.latest.send(Frames.trade(1, "100"))
        runCurrent()
        env.repo.setForeground(false)
        runCurrent()
        env.repo.setForeground(true)
        runCurrent()
        assertEquals(ConnectionState.CONNECTING, env.repo.connection.value.state)
    }

    @Test
    fun backgroundClosesTheSocketAndForegroundReopensIt() = runTest {
        val env = env()
        env.repo.setForeground(false)
        runCurrent()
        assertEquals(ConnectionState.DISCONNECTED, env.repo.connection.value.state)
        env.repo.setForeground(true)
        runCurrent()
        assertEquals(2, env.transport.connections.value.size)
    }

    @Test
    fun manualReconnectReplacesTheConnectionWithoutDuplicates() = runTest {
        val env = env()
        repeat(3) { env.repo.reconnect() }
        runCurrent()
        val open = env.transport.connections.value
        assertEquals(2, open.size, "rapid reconnect requests collapse into one new connection")
    }

    @Test
    fun historyMergesWithLiveCandlesThatArrivedFirst() = runTest {
        val t = SchedulerTime(testScheduler).nowMillis() / 60_000 * 60_000
        val gate = CompletableDeferred<Unit>()
        val env = env(klines = {
            gate.await()
            "[" + Frames.restRow(t - 60_000, "10", "11", "9", "10.5", "4") + "," + Frames.restRow(t, "10.5", "12", "10", "11", "2") + "]"
        })
        val states = mutableListOf<CandleSeriesState>()
        backgroundScope.launch { env.repo.candles(CandleInterval.ONE_MINUTE).collect { states += it } }
        runCurrent()
        assertIs<CandleSeriesState.Loading>(states.last())

        // Live kline (newer: volume 5) arrives before the REST response (volume 2).
        env.transport.latest.send(Frames.kline(CandleInterval.ONE_MINUTE, t, "10.5", "12.5", "10", "12", "5", false))
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        val ready = assertIs<CandleSeriesState.Ready>(states.last())
        assertEquals(listOf(t - 60_000, t), ready.candles.map { it.openTimeMillis })
        assertDecimalEquals("12", ready.candles.last().close, "stale history must not overwrite the live candle")

        // Events for other intervals never touch this series.
        env.transport.latest.send(Frames.kline(CandleInterval.FIVE_MINUTES, t, "1", "2", "0.5", "1", "1", false))
        env.transport.latest.send(Frames.kline(CandleInterval.ONE_MINUTE, t, "10.5", "13", "10", "13", "6", false))
        runCurrent()
        val updated = assertIs<CandleSeriesState.Ready>(states.last())
        assertEquals(2, updated.candles.size)
        assertDecimalEquals("13", updated.candles.last().close)
    }

    @Test
    fun rapidIntervalSwitchCancelsAbandonedRequests() = runTest {
        val slow = CompletableDeferred<Unit>()
        val env = env(klines = { interval -> if (interval == "1m") { slow.await(); "[]" } else "[]" })
        val selected = MutableStateFlow(CandleInterval.ONE_MINUTE)
        var last: CandleSeriesState? = null
        backgroundScope.launch { selected.flatMapLatest { env.repo.candles(it) }.collect { last = it } }
        runCurrent()
        selected.value = CandleInterval.ONE_HOUR
        runCurrent()
        val ready = assertIs<CandleSeriesState.Ready>(last)
        assertEquals(CandleInterval.ONE_HOUR, ready.interval)
        slow.complete(Unit) // the abandoned 1m request was cancelled and can no longer publish
        runCurrent()
        assertEquals(CandleInterval.ONE_HOUR, (last as CandleSeriesState.Ready).interval)
    }

    @Test
    fun restFailureFallsBackToCacheOrFails() = runTest {
        val cache = InMemoryCandleCache()
        cache.save(CandleInterval.ONE_MINUTE, listOf(candle(0, "10", "1", true), candle(60_000, "11", "1", true)))
        val env = env(cache = cache, klines = { null })
        val cached = env.repo.candles(CandleInterval.ONE_MINUTE).first { it !is CandleSeriesState.Loading }
        val ready = assertIs<CandleSeriesState.Ready>(cached)
        assertTrue(ready.isFromCache)
        assertEquals(2, ready.candles.size)

        val failed = env.repo.candles(CandleInterval.FIVE_MINUTES).first { it !is CandleSeriesState.Loading }
        assertIs<CandleSeriesState.Failed>(failed)
    }

    @Test
    fun reconnectRefreshesVisibleHistoryAndClosedCandlesAreCached() = runTest {
        val t = SchedulerTime(testScheduler).nowMillis() / 60_000 * 60_000
        val env = env(klines = { "[" + Frames.restRow(t, "10", "11", "9", "10.5", "1") + "]" })
        backgroundScope.launch { env.repo.candles(CandleInterval.ONE_MINUTE).collect { } }
        env.transport.latest.send(Frames.trade(1, "10"))
        runCurrent()
        assertEquals(1, env.restCalls.count { it == "/api/v3/klines?1m" })

        env.transport.latest.send(Frames.kline(CandleInterval.ONE_MINUTE, t, "10", "11", "9", "10.7", "3", true))
        runCurrent()
        assertTrue(env.cache.load(CandleInterval.ONE_MINUTE, 10).single().isClosed)

        env.transport.latest.fail()
        runCurrent()
        advanceTimeBy(1_001)
        runCurrent()
        env.transport.latest.send(Frames.trade(2, "10"))
        runCurrent()
        assertEquals(2, env.restCalls.count { it == "/api/v3/klines?1m" }, "history refreshed after reconnect")
    }

    @Test
    fun publishesTickerStats() = runTest {
        val env = env()
        val stats = env.repo.dailyStats().first { it != null }!!
        assertDecimalEquals("45665.03", stats.open)
    }
}

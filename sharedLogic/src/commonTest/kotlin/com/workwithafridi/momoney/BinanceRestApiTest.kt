package com.workwithafridi.momoney

import com.workwithafridi.momoney.core.error.DataError
import com.workwithafridi.momoney.core.error.DataException
import com.workwithafridi.momoney.core.network.createHttpClient
import com.workwithafridi.momoney.data.market.remote.BinanceRestApi
import com.workwithafridi.momoney.domain.model.CandleInterval
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BinanceRestApiTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private fun TestScope.api(handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData): Pair<BinanceRestApi, MutableList<HttpRequestData>> {
        val requests = mutableListOf<HttpRequestData>()
        val engine = MockEngine { request -> requests += request; handler(request) }
        return BinanceRestApi(createHttpClient(engine), SchedulerTime(testScheduler)) to requests
    }

    @Test
    fun fetchesKlinesWithPublicEndpointAndSortsThem() = runTest {
        val now = SchedulerTime(testScheduler).nowMillis()
        val older = now - 180_000
        val (api, requests) = api {
            respond("[" + Frames.restRow(older + 60_000, "2", "3", "1", "2.5", "1") + "," + Frames.restRow(older, "1", "2", "0.5", "2", "1") + "," + Frames.restRow(now - 30_000, "2.5", "3", "2", "2.7", "1") + "]", HttpStatusCode.OK, json)
        }
        val candles = api.klines(CandleInterval.ONE_MINUTE, 200)
        val url = requests.single().url
        assertEquals("data-api.binance.vision", url.host)
        assertEquals("/api/v3/klines", url.encodedPath)
        assertEquals("BTCUSDT", url.parameters["symbol"])
        assertEquals("1m", url.parameters["interval"])
        assertEquals("200", url.parameters["limit"])
        assertEquals(listOf(older, older + 60_000, now - 30_000), candles.map { it.openTimeMillis })
        assertTrue(candles[0].isClosed && candles[1].isClosed)
        assertFalse(candles[2].isClosed, "the current bucket is still open")
    }

    @Test
    fun retriesServerErrorsWithBoundedAttempts() = runTest {
        var calls = 0
        val (api, _) = api { calls++; if (calls < 3) respond("", HttpStatusCode.ServiceUnavailable) else respond("[]", HttpStatusCode.OK, json) }
        assertEquals(emptyList(), api.klines(CandleInterval.ONE_HOUR))
        assertEquals(3, calls)

        calls = 0
        val (failing, _) = api { calls++; respond("", HttpStatusCode.InternalServerError) }
        val error = assertFailsWith<DataException> { failing.klines(CandleInterval.ONE_HOUR) }
        assertEquals(DataError.Http(500), error.error)
        assertEquals(3, calls)
    }

    @Test
    fun honoursRetryAfterOnRateLimit() = runTest {
        var calls = 0
        val (api, _) = api {
            calls++
            if (calls == 1) respond("", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.RetryAfter, "7")) else respond("[]", HttpStatusCode.OK, json)
        }
        api.klines(CandleInterval.ONE_MINUTE)
        assertEquals(2, calls)
        assertTrue(currentTime >= 7_000, "waited ${currentTime}ms")
    }

    @Test
    fun doesNotRetryClientErrorsOrBans() = runTest {
        var calls = 0
        val (api, _) = api { calls++; respond("""{"code":-1121,"msg":"Invalid symbol."}""", HttpStatusCode.BadRequest, json) }
        assertEquals(DataError.Http(400), assertFailsWith<DataException> { api.klines(CandleInterval.ONE_MINUTE) }.error)
        assertEquals(1, calls)

        val (banned, _) = api { respond("", HttpStatusCode(418, "I'm a teapot")) }
        assertTrue(assertFailsWith<DataException> { banned.ticker24h() }.error is DataError.RateLimited)
    }

    @Test
    fun malformedAndEmptyResponsesAreDomainErrors() = runTest {
        val (garbage, _) = api { respond("<html>", HttpStatusCode.OK) }
        assertTrue(assertFailsWith<DataException> { garbage.klines(CandleInterval.ONE_MINUTE) }.error is DataError.InvalidData)

        val (allBad, _) = api { respond("""[[1,"a","b","c","d","e",2]]""", HttpStatusCode.OK, json) }
        assertTrue(assertFailsWith<DataException> { allBad.klines(CandleInterval.ONE_MINUTE) }.error is DataError.InvalidData)

        val (badTicker, _) = api { respond("""{"symbol":"BTCUSDT"}""", HttpStatusCode.OK, json) }
        assertTrue(assertFailsWith<DataException> { badTicker.ticker24h() }.error is DataError.InvalidData)
    }

    @Test
    fun parsesTicker() = runTest {
        val (api, requests) = api { respond(Frames.TICKER, HttpStatusCode.OK, json) }
        val stats = api.ticker24h()
        assertEquals("/api/v3/ticker/24hr", requests.single().url.encodedPath)
        assertDecimalEquals("49588", stats.high)
        assertDecimalEquals("44640.09", stats.low)
    }
}

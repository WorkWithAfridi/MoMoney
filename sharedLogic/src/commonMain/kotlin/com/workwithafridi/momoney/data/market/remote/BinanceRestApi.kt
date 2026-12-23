package com.workwithafridi.momoney.data.market.remote

import com.workwithafridi.momoney.core.error.DataError
import com.workwithafridi.momoney.core.error.DataException
import com.workwithafridi.momoney.core.network.MarketJson
import com.workwithafridi.momoney.core.network.toDataError
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.market.dto.Ticker24hDto
import com.workwithafridi.momoney.data.market.mapper.BinanceParsers
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.TradingPair
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

/** Bounded retry for idempotent GETs. */
data class RetryPolicy(
    val maxAttempts: Int = 3,
    val initialDelayMillis: Long = 500,
    val maxDelayMillis: Long = 4_000,
    /** A Retry-After longer than this is surfaced as an error instead of waited out. */
    val maxRetryAfterMillis: Long = 30_000,
)

/**
 * Binance public market-data REST client (`data-api.binance.vision`): no API key, no signed or
 * trading endpoints. Responses are validated and mapped to domain models here.
 */
class BinanceRestApi(
    private val client: HttpClient,
    private val time: TimeProvider,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val retry: RetryPolicy = RetryPolicy(),
    private val requestTimeoutMillis: Long = 15_000,
) {
    /** Historical candles, oldest first. The last row is open unless its close time has passed. */
    suspend fun klines(interval: CandleInterval, limit: Int = DEFAULT_LIMIT): List<Candle> {
        require(limit in 1..1000) { "limit must be 1..1000" }
        val element = getJson("/api/v3/klines") {
            parameter("symbol", TradingPair.SYMBOL)
            parameter("interval", interval.label)
            parameter("limit", limit)
        }
        val rows = runCatching { BinanceParsers.parseKlines(element) }
            .getOrElse { throw DataException(DataError.InvalidData("klines shape"), it) }
        val now = time.nowMillis()
        val candles = rows.mapNotNull { BinanceParsers.toCandle(it, isClosed = it.closeTime < now) }
            .distinctBy { it.openTimeMillis }
            .sortedBy { it.openTimeMillis }
        if ((element as JsonArray).isNotEmpty() && candles.isEmpty()) throw DataException(DataError.InvalidData("no valid klines"))
        return candles
    }

    /** Rolling 24h statistics. Never used as an execution price. */
    suspend fun ticker24h(): MarketStats {
        val element = getJson("/api/v3/ticker/24hr") { parameter("symbol", TradingPair.SYMBOL) }
        val dto = runCatching { MarketJson.decodeFromJsonElement(Ticker24hDto.serializer(), element) }
            .getOrElse { throw DataException(DataError.InvalidData("ticker"), it) }
        return BinanceParsers.toStats(dto) ?: throw DataException(DataError.InvalidData("ticker values"))
    }

    private suspend fun getJson(path: String, params: io.ktor.client.request.HttpRequestBuilder.() -> Unit): JsonElement {
        var attempt = 0
        var backoff = retry.initialDelayMillis
        while (true) {
            attempt++
            val error: DataError = try {
                val response = client.get(baseUrl + path) {
                    params()
                    timeout {
                        requestTimeoutMillis = this@BinanceRestApi.requestTimeoutMillis
                        connectTimeoutMillis = 10_000
                        socketTimeoutMillis = this@BinanceRestApi.requestTimeoutMillis
                    }
                }
                if (response.status.isSuccess()) {
                    return runCatching { MarketJson.parseToJsonElement(response.bodyAsText()) }
                        .getOrElse { throw DataException(DataError.InvalidData("malformed JSON"), it) }
                }
                response.toError()
            } catch (e: CancellationException) {
                throw e
            } catch (e: DataException) {
                throw e
            } catch (e: Exception) {
                e.toDataError()
            }
            if (!error.isTransient || attempt >= retry.maxAttempts) throw DataException(error)
            val wait = when (error) {
                is DataError.RateLimited -> error.retryAfterMillis ?: backoff
                else -> backoff
            }
            if (wait > retry.maxRetryAfterMillis) throw DataException(error)
            delay(wait)
            backoff = (backoff * 2).coerceAtMost(retry.maxDelayMillis)
        }
    }

    private fun HttpResponse.toError(): DataError = when (status.value) {
        // 429 = rate limited; 418 = IP auto-banned after ignoring 429s (never retry into a ban).
        429 -> DataError.RateLimited(headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.times(1_000))
        418 -> DataError.RateLimited(Long.MAX_VALUE)
        else -> DataError.Http(status.value)
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://data-api.binance.vision"
        const val DEFAULT_LIMIT = 200
    }
}

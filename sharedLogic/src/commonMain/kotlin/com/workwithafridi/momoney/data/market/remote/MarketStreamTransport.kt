package com.workwithafridi.momoney.data.market.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow

/**
 * A raw text-frame stream. Cold: each collection opens one connection, completes when the
 * server closes it, and throws on failure. Kept minimal so the repository's lifecycle logic
 * can be tested with an in-memory fake.
 */
fun interface MarketStreamTransport {
    fun open(url: String): Flow<String>
}

/**
 * Ktor WebSocket transport. Protocol ping/pong is answered by the engine (OkHttp and
 * NSURLSession both reply to server pings automatically); silence is detected by the
 * repository's watchdog rather than relying on engine-specific ping settings.
 */
class KtorMarketStreamTransport(private val client: HttpClient) : MarketStreamTransport {
    override fun open(url: String): Flow<String> = channelFlow {
        client.webSocket(url) {
            for (frame in incoming) {
                if (frame is Frame.Text) send(frame.readText())
            }
        }
    }
}

object BinanceStreams {
    const val DEFAULT_BASE_URL = "wss://data-stream.binance.vision"

    /** One combined stream: trades (execution price) plus every chart interval's klines. */
    fun combinedUrl(baseUrl: String = DEFAULT_BASE_URL, symbol: String = "btcusdt", intervals: List<String>): String {
        val streams = listOf("$symbol@trade") + intervals.map { "$symbol@kline_$it" }
        return "$baseUrl/stream?streams=" + streams.joinToString("/")
    }
}

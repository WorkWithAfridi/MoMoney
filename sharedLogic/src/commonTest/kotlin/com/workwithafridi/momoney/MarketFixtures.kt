package com.workwithafridi.momoney

import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.market.remote.MarketStreamTransport
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestCoroutineScheduler

/** Wall clock and monotonic clock driven by the test scheduler's virtual time. */
class SchedulerTime(private val scheduler: TestCoroutineScheduler, private val base: Long = 1_797_931_800_000L) : TimeProvider {
    override fun nowMillis(): Long = base + scheduler.currentTime
    override fun elapsedMillis(): Long = scheduler.currentTime
}

object Frames {
    fun trade(id: Long, price: String, symbol: String = "BTCUSDT") =
        """{"stream":"btcusdt@trade","data":{"e":"trade","E":1,"s":"$symbol","t":$id,"p":"$price","q":"0.01000000","T":1797931800000,"m":false}}"""

    fun kline(interval: CandleInterval, openTime: Long, o: String, h: String, l: String, c: String, v: String, closed: Boolean) =
        """{"stream":"btcusdt@kline_${interval.label}","data":{"e":"kline","E":1,"s":"BTCUSDT","k":{"t":$openTime,"T":${openTime + interval.durationMillis - 1},"s":"BTCUSDT","i":"${interval.label}","o":"$o","c":"$c","h":"$h","l":"$l","v":"$v","x":$closed}}}"""

    fun restRow(openTime: Long, o: String, h: String, l: String, c: String, v: String, interval: CandleInterval = CandleInterval.ONE_MINUTE) =
        """[$openTime,"$o","$h","$l","$c","$v",${openTime + interval.durationMillis - 1},"0",1,"0","0","0"]"""

    const val TICKER =
        """{"symbol":"BTCUSDT","priceChange":"1477.00","priceChangePercent":"3.234","openPrice":"45665.03000000","highPrice":"49588.00000000","lowPrice":"44640.09000000","lastPrice":"47142.03000000","volume":"34381.19480000","closeTime":1797996847012,"count":5734133}"""
}

fun candle(open: Long, close: String, volume: String, closed: Boolean, price: String = close) =
    Candle(open, dec(price), dec(maxOf(price, close, compareBy { dec(it) })), dec(minOf(price, close, compareBy { dec(it) })), dec(close), dec(volume), closed)

/** In-memory WebSocket stand-in: each open() is one controllable connection. */
class FakeStreamTransport : MarketStreamTransport {
    class Connection(val url: String) {
        internal val channel = Channel<String>(Channel.UNLIMITED)
        fun send(text: String) { channel.trySend(text) }
        fun close() { channel.close() }
        fun fail(error: Throwable = kotlinx.io.IOException("connection reset")) { channel.close(error) }
    }

    val connections = MutableStateFlow<List<Connection>>(emptyList())
    var refuseNext = 0
    val latest: Connection get() = connections.value.last()

    override fun open(url: String): Flow<String> = flow {
        if (refuseNext > 0) {
            refuseNext--
            throw kotlinx.io.IOException("connection refused")
        }
        val connection = Connection(url)
        connections.update { it + connection }
        emitAll(connection.channel.receiveAsFlow())
    }
}

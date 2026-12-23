package com.workwithafridi.momoney.domain.model

import com.ionspin.kotlin.bignum.decimal.BigDecimal

/**
 * The single market MoMoney trades: Binance spot BTCUSDT, presented as BTC/USD.
 * USDT is treated as 1:1 with USD for presentation, as the assessment specifies (ADR-016).
 */
object TradingPair {
    const val SYMBOL = "BTCUSDT"
    const val BASE = "BTC"
    const val QUOTE = "USD"
    const val DISPLAY_NAME = "BTC/USD"
    const val ASSET_NAME = "Bitcoin"
}

/** [label] doubles as the Binance interval code (`1m`, `5m`, `15m`, `1h`). */
enum class CandleInterval(val label: String, val durationMillis: Long) {
    ONE_MINUTE("1m", 60_000L),
    FIVE_MINUTES("5m", 5 * 60_000L),
    FIFTEEN_MINUTES("15m", 15 * 60_000L),
    ONE_HOUR("1h", 60 * 60_000L);

    companion object {
        val Default = ONE_MINUTE
        fun fromLabel(label: String): CandleInterval? = entries.firstOrNull { it.label == label }
    }
}

/**
 * One OHLCV candlestick. Prices are exact decimals; [openTimeMillis] is the bucket start and
 * the candle's identity within its interval. The close time is `open + duration − 1`.
 */
data class Candle(
    val openTimeMillis: Long,
    val open: BigDecimal,
    val high: BigDecimal,
    val low: BigDecimal,
    val close: BigDecimal,
    val volume: BigDecimal,
    val isClosed: Boolean,
) {
    val isBullish: Boolean get() = close >= open
}

/** Where market data comes from. The UI must never present SIMULATED data as live exchange data. */
enum class MarketDataSource(val displayName: String) {
    SIMULATED("Simulated demo feed"),
    BINANCE("Binance public market data"),
}

/**
 * A single trade-price observation. Immutable: execution captures exactly one of these.
 *
 * @param timestampMillis wall-clock time the quote was received on this device.
 * @param receivedAtElapsedMillis monotonic receipt time ([com.workwithafridi.momoney.core.time.TimeProvider.elapsedMillis]),
 *   used for freshness so device clock changes cannot make a stale price look fresh.
 * @param exchangeTimeMillis the exchange's trade time, kept for provenance only.
 * @param marketTradeId the exchange trade ID, when the quote came from a trade event.
 * @param connectionGeneration the stream connection that delivered it; quotes from an older
 *   connection are never executable.
 */
data class Quote(
    val price: BigDecimal,
    val timestampMillis: Long,
    val source: MarketDataSource,
    val receivedAtElapsedMillis: Long = timestampMillis,
    val exchangeTimeMillis: Long? = null,
    val marketTradeId: Long? = null,
    val connectionGeneration: Long = 0,
)

enum class ConnectionState {
    CONNECTING,
    LIVE,
    RECONNECTING,
    /** The stream is down (error, server close or paused in the background). */
    DISCONNECTED,
    /** The device reports no network; no reconnect attempts are made until it returns. */
    OFFLINE,
}

data class ConnectionStatus(
    val state: ConnectionState,
    val source: MarketDataSource,
    val lastMessageAtMillis: Long?,
    val reconnectAttempts: Int,
    val endpoint: String,
    val detail: String? = null,
    /** Increments on every new stream connection. */
    val generation: Long = 0,
)

/** Freshness of the latest quote relative to the trading policy. */
sealed interface PriceFreshness {
    data class Fresh(val ageMillis: Long) : PriceFreshness
    data class Stale(val ageMillis: Long) : PriceFreshness
    data object Unavailable : PriceFreshness
}

/** Rolling 24h statistics. For Binance they come from the 24h ticker; for the demo feed, simulated candles. */
data class MarketStats(
    val open: BigDecimal,
    val high: BigDecimal,
    val low: BigDecimal,
    val volume: BigDecimal,
    val change: BigDecimal,
    val changePercent: BigDecimal,
)

/** Combined, time-evaluated view of the market used by presentation and the trading use case. */
data class MarketStatus(
    val quote: Quote?,
    val connection: ConnectionStatus,
    val freshness: PriceFreshness,
    val stats: MarketStats?,
    val evaluatedAtMillis: Long,
) {
    val canTrade: Boolean
        get() = quote != null && freshness is PriceFreshness.Fresh && connection.state == ConnectionState.LIVE
}

sealed interface CandleSeriesState {
    data object Loading : CandleSeriesState

    /** [isFromCache] is true while the candles come from the local cache rather than a fresh fetch. */
    data class Ready(
        val interval: CandleInterval,
        val candles: List<Candle>,
        val isFromCache: Boolean = false,
    ) : CandleSeriesState

    data class Failed(val message: String) : CandleSeriesState
}

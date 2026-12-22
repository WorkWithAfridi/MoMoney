package com.workwithafridi.momoney.domain.model

import com.ionspin.kotlin.bignum.decimal.BigDecimal

/** The single market MoMoney trades. Binance BTCUSDT, presented as BTC/USD. */
object TradingPair {
    const val SYMBOL = "BTCUSDT"
    const val BASE = "BTC"
    const val QUOTE = "USD"
    const val DISPLAY_NAME = "BTC/USD"
    const val ASSET_NAME = "Bitcoin"
}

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

/** One OHLCV candlestick. Prices are exact decimals; [openTimeMillis] is the bucket start. */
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

/** A single trade-price observation. Immutable: execution captures exactly one of these. */
data class Quote(
    val price: BigDecimal,
    val timestampMillis: Long,
    val source: MarketDataSource,
)

enum class ConnectionState { CONNECTING, LIVE, RECONNECTING, DISCONNECTED }

data class ConnectionStatus(
    val state: ConnectionState,
    val source: MarketDataSource,
    val lastMessageAtMillis: Long?,
    val reconnectAttempts: Int,
    val endpoint: String,
    val detail: String? = null,
)

/** Freshness of the latest quote relative to the trading policy. */
sealed interface PriceFreshness {
    data class Fresh(val ageMillis: Long) : PriceFreshness
    data class Stale(val ageMillis: Long) : PriceFreshness
    data object Unavailable : PriceFreshness
}

/** Derived 24h statistics. For the simulated feed these are computed from simulated candles. */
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
    data class Ready(val interval: CandleInterval, val candles: List<Candle>) : CandleSeriesState
    data class Failed(val message: String) : CandleSeriesState
}

package com.workwithafridi.momoney.data.market.dto

import kotlinx.serialization.Serializable

/**
 * One row of `GET /api/v3/klines`. Binance encodes klines as heterogeneous JSON arrays
 * (`[openTime, "open", "high", "low", "close", "volume", closeTime, …]`), so this is decoded
 * by hand in [com.workwithafridi.momoney.data.market.mapper.BinanceParsers]. Prices stay strings
 * until they are parsed straight into BigDecimal (never through Double).
 */
data class KlineDto(
    val openTime: Long,
    val open: String,
    val high: String,
    val low: String,
    val close: String,
    val volume: String,
    val closeTime: Long,
)

/** `GET /api/v3/ticker/24hr?symbol=BTCUSDT` (only the fields MoMoney uses). */
@Serializable
data class Ticker24hDto(
    val symbol: String,
    val openPrice: String,
    val highPrice: String,
    val lowPrice: String,
    val lastPrice: String,
    val volume: String,
    val closeTime: Long,
)

/** `<symbol>@trade` stream payload. */
data class TradeEventDto(
    val symbol: String,
    val tradeId: Long,
    val price: String,
    val tradeTime: Long,
)

/** `<symbol>@kline_<interval>` stream payload (`k` object). */
data class KlineEventDto(
    val symbol: String,
    val interval: String,
    val kline: KlineDto,
    val isClosed: Boolean,
)

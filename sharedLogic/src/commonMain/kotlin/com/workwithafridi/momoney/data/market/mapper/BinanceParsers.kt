package com.workwithafridi.momoney.data.market.mapper

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.isGreaterThanZero
import com.workwithafridi.momoney.core.network.MarketJson
import com.workwithafridi.momoney.data.market.dto.KlineDto
import com.workwithafridi.momoney.data.market.dto.KlineEventDto
import com.workwithafridi.momoney.data.market.dto.Ticker24hDto
import com.workwithafridi.momoney.data.market.dto.TradeEventDto
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.TradingPair
import com.workwithafridi.momoney.domain.trading.MarketStatsCalculator
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/** A parsed, validated stream event. */
sealed interface StreamEvent {
    data class Trade(val price: BigDecimal, val tradeId: Long, val tradeTimeMillis: Long) : StreamEvent
    data class Kline(val interval: CandleInterval, val candle: Candle) : StreamEvent
}

/**
 * Pure parsing and validation for Binance payloads. Malformed or implausible values are
 * rejected (null) rather than thrown, so one bad frame or row never takes the feed down.
 */
object BinanceParsers {

    // ---------- REST ----------

    /** Decodes a klines response. Throws only if the payload is not a JSON array at all. */
    fun parseKlines(element: JsonElement): List<KlineDto> {
        val rows = element as? JsonArray ?: throw IllegalArgumentException("klines response is not an array")
        return rows.mapNotNull { row -> (row as? JsonArray)?.let(::klineRow) }
    }

    private fun klineRow(row: JsonArray): KlineDto? {
        if (row.size < 7) return null
        return KlineDto(
            openTime = row[0].long() ?: return null,
            open = row[1].string() ?: return null,
            high = row[2].string() ?: return null,
            low = row[3].string() ?: return null,
            close = row[4].string() ?: return null,
            volume = row[5].string() ?: return null,
            closeTime = row[6].long() ?: return null,
        )
    }

    /** Maps a REST kline; a row is closed when its close time is already in the past. */
    fun toCandle(dto: KlineDto, isClosed: Boolean): Candle? {
        val open = price(dto.open) ?: return null
        val high = price(dto.high) ?: return null
        val low = price(dto.low) ?: return null
        val close = price(dto.close) ?: return null
        val volume = Decimals.parseOrNull(dto.volume) ?: return null
        if (dto.closeTime <= dto.openTime) return null
        if (high < low || high < open || high < close || low > open || low > close) return null
        return Candle(dto.openTime, open, high, low, close, volume, isClosed)
    }

    fun toStats(dto: Ticker24hDto): MarketStats? {
        if (dto.symbol != TradingPair.SYMBOL) return null
        val open = price(dto.openPrice) ?: return null
        val high = price(dto.highPrice) ?: return null
        val low = price(dto.lowPrice) ?: return null
        val last = price(dto.lastPrice) ?: return null
        val volume = Decimals.parseOrNull(dto.volume) ?: return null
        if (high < low) return null
        return MarketStatsCalculator.of(open = open, high = high, low = low, volume = volume, last = last)
    }

    // ---------- WebSocket ----------

    /** Parses one combined-stream frame (`{"stream": "...", "data": {...}}`). */
    fun parseStreamFrame(text: String): StreamEvent? {
        val root = runCatching { MarketJson.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
        val data = root["data"] as? JsonObject ?: return null
        return when (data["e"].string()) {
            "trade" -> tradeEvent(data)?.let { dto ->
                val price = price(dto.price) ?: return null
                StreamEvent.Trade(price, dto.tradeId, dto.tradeTime)
            }
            "kline" -> klineEvent(data)?.let { dto ->
                val interval = CandleInterval.fromLabel(dto.interval) ?: return null
                val candle = toCandle(dto.kline, dto.isClosed) ?: return null
                // A kline must describe exactly one bucket of its interval.
                if (dto.kline.closeTime - dto.kline.openTime + 1 != interval.durationMillis) return null
                StreamEvent.Kline(interval, candle)
            }
            else -> null
        }
    }

    private fun tradeEvent(data: JsonObject): TradeEventDto? {
        val dto = TradeEventDto(
            symbol = data["s"].string() ?: return null,
            tradeId = data["t"].long() ?: return null,
            price = data["p"].string() ?: return null,
            tradeTime = data["T"].long() ?: return null,
        )
        return dto.takeIf { it.symbol == TradingPair.SYMBOL }
    }

    private fun klineEvent(data: JsonObject): KlineEventDto? {
        val k = data["k"] as? JsonObject ?: return null
        val symbol = k["s"].string() ?: data["s"].string() ?: return null
        if (symbol != TradingPair.SYMBOL) return null
        return KlineEventDto(
            symbol = symbol,
            interval = k["i"].string() ?: return null,
            kline = KlineDto(
                openTime = k["t"].long() ?: return null,
                open = k["o"].string() ?: return null,
                high = k["h"].string() ?: return null,
                low = k["l"].string() ?: return null,
                close = k["c"].string() ?: return null,
                volume = k["v"].string() ?: return null,
                closeTime = k["T"].long() ?: return null,
            ),
            isClosed = (k["x"] as? JsonPrimitive)?.booleanOrNull ?: return null,
        )
    }

    // ---------- helpers ----------

    /** Positive exact decimal or null. */
    private fun price(text: String): BigDecimal? = Decimals.parseOrNull(text)?.takeIf { it.isGreaterThanZero }

    private fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    private fun JsonElement?.long(): Long? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
}

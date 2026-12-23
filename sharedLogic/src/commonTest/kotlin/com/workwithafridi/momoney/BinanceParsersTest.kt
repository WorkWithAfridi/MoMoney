package com.workwithafridi.momoney

import com.workwithafridi.momoney.core.network.MarketJson
import com.workwithafridi.momoney.data.market.mapper.BinanceParsers
import com.workwithafridi.momoney.data.market.mapper.StreamEvent
import com.workwithafridi.momoney.domain.model.CandleInterval
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BinanceParsersTest {
    private val t0 = 1_797_996_780_000L

    @Test
    fun parsesKlineRowsWithExactDecimals() {
        val json = "[" + Frames.restRow(t0, "47138.87000000", "47154.60000000", "47118.81000000", "47148.03000000", "10.10517000") + "]"
        val rows = BinanceParsers.parseKlines(MarketJson.parseToJsonElement(json))
        assertEquals(1, rows.size)
        val candle = BinanceParsers.toCandle(rows.single(), isClosed = true)!!
        assertEquals(t0, candle.openTimeMillis)
        assertDecimalEquals("47148.03", candle.close)
        assertDecimalEquals("10.10517", candle.volume)
        assertEquals(t0 + 59_999, rows.single().closeTime)
    }

    @Test
    fun malformedKlineRowsAreDroppedAndNonArraysRejected() {
        val json = """[[1,"x"], "junk", ${Frames.restRow(t0, "10", "11", "9", "10.5", "1")}, [${t0 + 60_000},"10","9","11","10","1",${t0 + 119_999}]]"""
        val rows = BinanceParsers.parseKlines(MarketJson.parseToJsonElement(json))
        // The 4th row parses structurally but has high < low and is rejected on mapping.
        assertEquals(2, rows.size)
        assertEquals(1, rows.mapNotNull { BinanceParsers.toCandle(it, true) }.size)
        assertFailsWith<IllegalArgumentException> { BinanceParsers.parseKlines(MarketJson.parseToJsonElement("""{"code":-1121}""")) }
    }

    @Test
    fun rejectsInvalidDecimalsAndNonPositivePrices() {
        listOf("abc", "-1", "0", "1e5").forEach { bad ->
            val json = "[" + Frames.restRow(t0, bad, "11", "9", "10", "1") + "]"
            val row = BinanceParsers.parseKlines(MarketJson.parseToJsonElement(json)).single()
            assertNull(BinanceParsers.toCandle(row, true), "open=$bad should be rejected")
        }
    }

    @Test
    fun parsesTradeAndKlineFrames() {
        val trade = BinanceParsers.parseStreamFrame(Frames.trade(42, "47142.03000000"))
        assertIs<StreamEvent.Trade>(trade)
        assertDecimalEquals("47142.03", trade.price)
        assertEquals(42, trade.tradeId)

        val kline = BinanceParsers.parseStreamFrame(Frames.kline(CandleInterval.FIVE_MINUTES, t0, "1", "2", "0.5", "1.5", "3", closed = true))
        assertIs<StreamEvent.Kline>(kline)
        assertEquals(CandleInterval.FIVE_MINUTES, kline.interval)
        assertTrue(kline.candle.isClosed)
    }

    @Test
    fun ignoresMalformedOrForeignFrames() {
        listOf(
            "not json",
            """{"result":null,"id":1}""",
            Frames.trade(1, "0"),
            Frames.trade(1, "-5"),
            Frames.trade(1, "100", symbol = "ETHUSDT"),
            Frames.trade(1, "100").replace("\"t\":1", "\"t\":\"1\""),
            Frames.kline(CandleInterval.ONE_MINUTE, t0, "1", "0.5", "2", "1", "1", false), // high < low
            Frames.kline(CandleInterval.ONE_MINUTE, t0, "1", "2", "0.5", "1", "1", false).replace("\"i\":\"1m\"", "\"i\":\"3m\""),
        ).forEach { assertNull(BinanceParsers.parseStreamFrame(it), it) }
    }

    @Test
    fun parsesTickerToStats() {
        val dto = MarketJson.decodeFromString(com.workwithafridi.momoney.data.market.dto.Ticker24hDto.serializer(), Frames.TICKER)
        val stats = BinanceParsers.toStats(dto)!!
        assertDecimalEquals("45665.03", stats.open)
        assertDecimalEquals("1477", stats.change)
        assertDecimalEquals("34381.1948", stats.volume)
    }
}

package com.workwithafridi.momoney

import com.workwithafridi.momoney.data.market.repository.CandleMerger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CandleMergerTest {
    private val m = 60_000L

    @Test
    fun duplicateUpdatesReplaceInsteadOfAppending() {
        val series = listOf(candle(0, "10", "1", true), candle(m, "11", "1", false))
        val updated = CandleMerger.applyUpdate(series, candle(m, "12", "2", false), 500)
        assertEquals(2, updated.size)
        assertDecimalEquals("12", updated.last().close)
    }

    @Test
    fun closedCandlesNeverRegressAndOlderFramesLose() {
        val series = listOf(candle(0, "10", "5", true))
        assertTrue(CandleMerger.applyUpdate(series, candle(0, "9", "6", false), 500).single().isClosed)
        val live = listOf(candle(0, "10", "5", false))
        assertDecimalEquals("10", CandleMerger.applyUpdate(live, candle(0, "9", "4", false), 500).single().close)
    }

    @Test
    fun newBucketClosesPreviousAndObsoleteBucketsAreIgnored() {
        val series = listOf(candle(0, "10", "1", true), candle(m, "11", "1", false))
        val next = CandleMerger.applyUpdate(series, candle(2 * m, "12", "1", false), 500)
        assertEquals(listOf(0L, m, 2 * m), next.map { it.openTimeMillis })
        assertTrue(next[1].isClosed)
        assertEquals(next, CandleMerger.applyUpdate(next, candle(-m, "1", "9", true), 500))
    }

    @Test
    fun streamBeforeHistoryKeepsTheNewerLiveCandle() {
        // WebSocket delivered the live candle (volume 9) before the REST response (volume 3).
        val live = listOf(candle(2 * m, "13", "9", false))
        val history = listOf(candle(0, "10", "1", true), candle(m, "11", "1", true), candle(2 * m, "12", "3", false))
        val merged = CandleMerger.mergeHistory(live, history, 500)
        assertEquals(listOf(0L, m, 2 * m), merged.map { it.openTimeMillis })
        assertDecimalEquals("13", merged.last().close)
        assertDecimalEquals("9", merged.last().volume)
    }

    @Test
    fun historyDropsOlderCacheAndBoundsMemory() {
        val cached = (0 until 5).map { candle(it * m, "1", "1", true) }
        val history = (100 until 110).map { candle(it * m, "2", "1", it < 109) }
        val merged = CandleMerger.mergeHistory(cached, history, 500)
        assertEquals(100 * m, merged.first().openTimeMillis)
        assertEquals(10, merged.size)
        assertEquals(4, CandleMerger.mergeHistory(cached, history, 4).size)
        assertEquals(3, CandleMerger.applyUpdate(history.take(3), candle(200 * m, "3", "1", false), 3).size)
    }

    @Test
    fun cacheNeverOverridesNewerData() {
        val current = listOf(candle(m, "20", "8", false))
        val cached = listOf(candle(0, "10", "1", true), candle(m, "11", "2", false))
        val merged = CandleMerger.mergeCache(current, cached, 500)
        assertEquals(2, merged.size)
        assertDecimalEquals("20", merged.last().close)
    }
}

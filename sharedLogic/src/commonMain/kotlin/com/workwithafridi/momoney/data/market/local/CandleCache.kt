package com.workwithafridi.momoney.data.market.local

import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval

/** Persistent candle cache used to restore the chart before (or without) the network. */
interface CandleCache {
    /** Up to [limit] most recent candles, oldest first. */
    suspend fun load(interval: CandleInterval, limit: Int): List<Candle>

    /** Upserts by (symbol, interval, open time) and prunes beyond the retention limit. */
    suspend fun save(interval: CandleInterval, candles: List<Candle>)
}

class InMemoryCandleCache : CandleCache {
    private val store = mutableMapOf<CandleInterval, Map<Long, Candle>>()
    override suspend fun load(interval: CandleInterval, limit: Int): List<Candle> =
        store[interval].orEmpty().values.sortedBy { it.openTimeMillis }.takeLast(limit)

    override suspend fun save(interval: CandleInterval, candles: List<Candle>) {
        store[interval] = store[interval].orEmpty() + candles.associateBy { it.openTimeMillis }
    }
}

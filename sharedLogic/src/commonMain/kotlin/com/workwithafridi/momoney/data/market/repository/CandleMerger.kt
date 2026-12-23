package com.workwithafridi.momoney.data.market.repository

import com.workwithafridi.momoney.domain.model.Candle

/**
 * Reconciles REST history with live stream updates. Within one interval a candle's identity is
 * its open time. When two observations of the same candle disagree, the newer one wins:
 * a closed candle beats an open one (closed candles never regress), and otherwise the higher
 * cumulative volume wins (volume only grows while a candle is open). This makes merging
 * order-independent, so a slow REST response cannot overwrite fresher stream data.
 */
object CandleMerger {

    fun newer(a: Candle, b: Candle): Candle = when {
        a.isClosed != b.isClosed -> if (a.isClosed) a else b
        a.volume != b.volume -> if (a.volume > b.volume) a else b
        else -> b
    }

    /**
     * Applies one live update. Unknown candles older than the newest known one are obsolete
     * (late frames from a superseded bucket) and ignored.
     */
    fun applyUpdate(series: List<Candle>, update: Candle, maxSize: Int): List<Candle> {
        val last = series.lastOrNull() ?: return listOf(update)
        return when {
            update.openTimeMillis > last.openTimeMillis -> {
                // A newer bucket started: the previous one is necessarily over, even if its
                // final (closed) frame was missed.
                val closedLast = if (last.isClosed) last else last.copy(isClosed = true)
                (series.dropLast(1) + closedLast + update).takeLast(maxSize)
            }
            update.openTimeMillis == last.openTimeMillis -> series.dropLast(1) + newer(last, update)
            else -> {
                val index = series.binarySearchBy(update.openTimeMillis) { it.openTimeMillis }
                if (index < 0) series else series.toMutableList().also { it[index] = newer(it[index], update) }
            }
        }
    }

    /**
     * Merges a REST history window into the current series. History is a contiguous,
     * authoritative window, so anything older than its first candle (e.g. a days-old cache) is
     * dropped to avoid gaps; newer stream candles are kept.
     */
    fun mergeHistory(current: List<Candle>, history: List<Candle>, maxSize: Int): List<Candle> {
        if (history.isEmpty()) return current.takeLast(maxSize)
        val start = history.first().openTimeMillis
        val byOpen = LinkedHashMap<Long, Candle>()
        history.forEach { byOpen[it.openTimeMillis] = it }
        current.filter { it.openTimeMillis >= start }.forEach { c ->
            byOpen[c.openTimeMillis] = byOpen[c.openTimeMillis]?.let { newer(it, c) } ?: c
        }
        return closeSuperseded(byOpen.values.sortedBy { it.openTimeMillis }).takeLast(maxSize)
    }

    /** Merges cached candles under the current series without letting them win conflicts. */
    fun mergeCache(current: List<Candle>, cached: List<Candle>, maxSize: Int): List<Candle> {
        val byOpen = LinkedHashMap<Long, Candle>()
        cached.forEach { byOpen[it.openTimeMillis] = it }
        current.forEach { c -> byOpen[c.openTimeMillis] = byOpen[c.openTimeMillis]?.let { newer(it, c) } ?: c }
        return closeSuperseded(byOpen.values.sortedBy { it.openTimeMillis }).takeLast(maxSize)
    }

    /** Only the newest candle may be open. */
    private fun closeSuperseded(sorted: List<Candle>): List<Candle> =
        sorted.mapIndexed { i, c -> if (i < sorted.lastIndex && !c.isClosed) c.copy(isClosed = true) else c }
}

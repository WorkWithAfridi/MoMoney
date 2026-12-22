package com.workwithafridi.momoney.domain.trading

import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.Quote

/** Trades require a quote no older than [maxAgeMillis] from a live connection. */
class PriceFreshnessPolicy(val maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS) {
    fun evaluate(quote: Quote?, connection: ConnectionStatus, nowMillis: Long): PriceFreshness {
        if (quote == null) return PriceFreshness.Unavailable
        val age = (nowMillis - quote.timestampMillis).coerceAtLeast(0)
        val fresh = age <= maxAgeMillis && connection.state == ConnectionState.LIVE
        return if (fresh) PriceFreshness.Fresh(age) else PriceFreshness.Stale(age)
    }

    companion object {
        const val DEFAULT_MAX_AGE_MILLIS = 5_000L
    }
}

object MarketStatsCalculator {
    /** Rolling statistics from hourly candles covering (up to) the last 24 hours. */
    fun fromHourly(candles: List<Candle>, lastPrice: Quote?): MarketStats? {
        val window = candles.takeLast(24)
        if (window.isEmpty()) return null
        val open = window.first().open
        val last = lastPrice?.price ?: window.last().close
        val high = window.maxOf { it.high }.let { if (last > it) last else it }
        val low = window.minOf { it.low }.let { if (last < it) last else it }
        val volume = window.fold(Decimals.ZERO) { acc, c -> acc + c.volume }
        val change = last - open
        return MarketStats(
            open = open,
            high = high,
            low = low,
            volume = volume,
            change = change,
            changePercent = Decimals.divide(change * Decimals.ONE_HUNDRED, open),
        )
    }
}

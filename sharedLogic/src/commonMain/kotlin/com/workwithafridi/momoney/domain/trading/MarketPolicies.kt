package com.workwithafridi.momoney.domain.trading

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.isGreaterThanZero
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.Quote

/**
 * A quote is executable only when it is positive, at most [maxAgeMillis] old (measured on the
 * monotonic clock), the connection is Live, and it was delivered by the current connection.
 * An open socket alone never makes a price fresh.
 */
class PriceFreshnessPolicy(val maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS) {
    fun evaluate(quote: Quote?, connection: ConnectionStatus, nowElapsedMillis: Long): PriceFreshness {
        if (quote == null) return PriceFreshness.Unavailable
        val age = (nowElapsedMillis - quote.receivedAtElapsedMillis).coerceAtLeast(0)
        val fresh = age <= maxAgeMillis &&
            connection.state == ConnectionState.LIVE &&
            quote.connectionGeneration == connection.generation &&
            quote.price.isGreaterThanZero
        return if (fresh) PriceFreshness.Fresh(age) else PriceFreshness.Stale(age)
    }

    companion object {
        const val DEFAULT_MAX_AGE_MILLIS = 5_000L
    }
}

object MarketStatsCalculator {
    /** Rolling statistics from hourly candles covering (up to) the last 24 hours (demo feed). */
    fun fromHourly(candles: List<Candle>): MarketStats? {
        val window = candles.takeLast(24)
        if (window.isEmpty()) return null
        return of(
            open = window.first().open,
            high = window.maxOf { it.high },
            low = window.minOf { it.low },
            volume = window.fold(Decimals.ZERO) { acc, c -> acc + c.volume },
            last = window.last().close,
        )
    }

    /**
     * Re-derives change and range against the latest trade price so the header moves with the
     * live feed between 24h ticker refreshes.
     */
    fun withLivePrice(base: MarketStats, quote: Quote?): MarketStats {
        val last = quote?.price ?: return base
        return of(
            open = base.open,
            high = if (last > base.high) last else base.high,
            low = if (last < base.low) last else base.low,
            volume = base.volume,
            last = last,
        )
    }

    fun of(open: BigDecimal, high: BigDecimal, low: BigDecimal, volume: BigDecimal, last: BigDecimal): MarketStats {
        val change = last - open
        return MarketStats(
            open = open,
            high = high,
            low = low,
            volume = volume,
            change = change,
            changePercent = if (open.isGreaterThanZero) Decimals.divide(change * Decimals.ONE_HUNDRED, open) else Decimals.ZERO,
        )
    }
}

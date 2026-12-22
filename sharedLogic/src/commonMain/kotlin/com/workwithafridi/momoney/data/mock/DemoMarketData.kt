package com.workwithafridi.momoney.data.mock

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Deterministic generator for SIMULATED BTC/USD candles. Same seed, same series, on every
 * platform. These are never presented as real exchange prices.
 */
object DemoMarketData {
    const val DEFAULT_SEED = 20261222
    const val DEFAULT_ANCHOR_PRICE = 94_250.0
    const val HISTORY_SIZE = 240

    /** Per-minute volatility of the random walk (fraction of price). */
    private const val MINUTE_VOLATILITY = 0.00055

    fun alignedOpenTime(timeMillis: Long, interval: CandleInterval): Long =
        timeMillis - (timeMillis % interval.durationMillis)

    /**
     * Builds [count] candles ending with the bucket containing [nowMillis]. The last candle is open
     * and closes at [anchorPrice], so all intervals agree on the current simulated price.
     */
    fun candles(
        interval: CandleInterval,
        nowMillis: Long,
        anchorPrice: Double = DEFAULT_ANCHOR_PRICE,
        count: Int = HISTORY_SIZE,
        seed: Int = DEFAULT_SEED,
    ): List<Candle> {
        val random = Random(seed + interval.ordinal * 7919)
        val minutes = interval.durationMillis / 60_000.0
        val sigma = MINUTE_VOLATILITY * sqrt(minutes)
        val lastOpenTime = alignedOpenTime(nowMillis, interval)

        // Walk backwards from the anchor so every series converges on the same present price.
        val closes = DoubleArray(count)
        closes[count - 1] = anchorPrice
        var drift = 0.0
        for (i in count - 1 downTo 1) {
            drift = drift * 0.92 + gaussian(random) * sigma * 0.35
            val ret = gaussian(random) * sigma + drift
            closes[i - 1] = closes[i] / exp(ret)
        }
        val firstOpen = closes[0] * exp(gaussian(random) * sigma)

        return List(count) { i ->
            val open = if (i == 0) firstOpen else closes[i - 1]
            val close = closes[i]
            val bodyHigh = maxOf(open, close)
            val bodyLow = minOf(open, close)
            val high = bodyHigh * (1 + abs(gaussian(random)) * sigma * 0.6)
            val low = bodyLow * (1 - abs(gaussian(random)) * sigma * 0.6)
            val volume = (2.0 + abs(gaussian(random)) * 4.5) * minutes * (1 + abs(close - open) / close * 400)
            candle(
                openTime = lastOpenTime - (count - 1 - i) * interval.durationMillis,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = volume,
                closed = i != count - 1,
            )
        }
    }

    fun candle(openTime: Long, open: Double, high: Double, low: Double, close: Double, volume: Double, closed: Boolean) =
        Candle(
            openTimeMillis = openTime,
            open = cents(open),
            high = cents(maxOf(high, open, close)),
            low = cents(minOf(low, open, close)),
            close = cents(close),
            volume = Decimals.roundHalfUp(BigDecimal.fromDouble(volume), 5),
            isClosed = closed,
        )

    fun cents(value: Double): BigDecimal = Decimals.roundHalfUp(BigDecimal.fromDouble(value), 2)

    /** Box–Muller standard normal sample from a seeded [Random]. */
    fun gaussian(random: Random): Double {
        var u1 = random.nextDouble()
        if (u1 < 1e-12) u1 = 1e-12
        val u2 = random.nextDouble()
        return sqrt(-2.0 * ln(u1)) * kotlin.math.cos(2.0 * kotlin.math.PI * u2)
    }
}

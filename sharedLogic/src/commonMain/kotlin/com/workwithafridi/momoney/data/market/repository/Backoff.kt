package com.workwithafridi.momoney.data.market.repository

import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/** Capped exponential backoff with ± jitter: 1s, 2s, 4s … max 30s (defaults). */
data class Backoff(
    val initialMillis: Long = 1_000,
    val maxMillis: Long = 30_000,
    val multiplier: Double = 2.0,
    val jitter: Double = 0.2,
) {
    /** Delay before retry number [attempt] (1-based). */
    fun delayFor(attempt: Int, random: Random): Long {
        val base = min(maxMillis.toDouble(), initialMillis * multiplier.pow((attempt - 1).coerceAtLeast(0)))
        val spread = base * jitter
        val jittered = if (spread > 0) base + random.nextDouble(-spread, spread) else base
        return jittered.toLong().coerceIn(0, (maxMillis * (1 + jitter)).toLong())
    }
}

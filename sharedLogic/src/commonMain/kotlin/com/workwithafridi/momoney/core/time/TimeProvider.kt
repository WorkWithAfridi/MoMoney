package com.workwithafridi.momoney.core.time

import kotlin.time.Clock
import kotlin.time.TimeSource

/**
 * Injectable clocks so time-dependent logic stays deterministic in tests.
 *
 * [nowMillis] is wall-clock time (display, provenance, persistence). [elapsedMillis] is a
 * monotonic reading used to measure ages such as quote freshness: it never jumps when the
 * user or the network changes the device clock.
 */
fun interface TimeProvider {
    fun nowMillis(): Long

    /** Monotonic milliseconds since an arbitrary origin. Fakes default to wall-clock time. */
    fun elapsedMillis(): Long = nowMillis()

    companion object {
        val System: TimeProvider = object : TimeProvider {
            private val origin = TimeSource.Monotonic.markNow()
            override fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
            override fun elapsedMillis(): Long = origin.elapsedNow().inWholeMilliseconds
        }
    }
}

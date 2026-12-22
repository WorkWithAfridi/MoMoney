package com.workwithafridi.momoney.core.time

import kotlin.time.Clock

/** Injectable wall clock so time-dependent logic stays deterministic in tests. */
fun interface TimeProvider {
    fun nowMillis(): Long

    companion object {
        val System: TimeProvider = TimeProvider { Clock.System.now().toEpochMilliseconds() }
    }
}

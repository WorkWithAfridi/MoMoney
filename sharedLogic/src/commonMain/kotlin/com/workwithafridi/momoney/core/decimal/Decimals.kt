package com.workwithafridi.momoney.core.decimal

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.ionspin.kotlin.bignum.decimal.DecimalMode
import com.ionspin.kotlin.bignum.decimal.RoundingMode

/**
 * Central decimal policy for all monetary arithmetic.
 *
 * All accounting values use arbitrary-precision [BigDecimal] (ionspin bignum, pure Kotlin
 * so it is safe for commonMain). Floating point is only ever used for chart rendering.
 */
object Decimals {
    /** Display / input precision of USD amounts. */
    const val USD_SCALE: Long = 2

    /** Smallest tradable BTC unit (1 satoshi). */
    const val BTC_SCALE: Long = 8

    val ZERO: BigDecimal = BigDecimal.ZERO
    val ONE_HUNDRED: BigDecimal = BigDecimal.fromInt(100)

    private val divisionMode = DecimalMode(
        decimalPrecision = 40,
        roundingMode = RoundingMode.FLOOR,
        scale = 18,
    )

    fun of(value: String): BigDecimal = BigDecimal.parseString(value)

    fun of(value: Int): BigDecimal = BigDecimal.fromInt(value)

    /** Parses user input; returns null for malformed or non-finite text. */
    fun parseOrNull(value: String): BigDecimal? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        if (!trimmed.matches(Regex("^\\d*(\\.\\d*)?$")) || trimmed == ".") return null
        val normalized = when {
            trimmed.startsWith(".") -> "0$trimmed"
            trimmed.endsWith(".") -> trimmed.dropLast(1)
            else -> trimmed
        }
        return runCatching { BigDecimal.parseString(normalized) }.getOrNull()
    }

    /** Division with a generous fixed scale (floored), suitable before a deliberate final rounding. */
    fun divide(dividend: BigDecimal, divisor: BigDecimal): BigDecimal =
        dividend.divide(divisor, divisionMode)

    fun floorTo(value: BigDecimal, scale: Long): BigDecimal =
        value.roundToDigitPositionAfterDecimalPoint(scale, RoundingMode.FLOOR)

    fun roundHalfUp(value: BigDecimal, scale: Long): BigDecimal =
        value.roundToDigitPositionAfterDecimalPoint(scale, RoundingMode.ROUND_HALF_AWAY_FROM_ZERO)

    fun floorBtc(value: BigDecimal): BigDecimal = floorTo(value, BTC_SCALE)

    fun floorUsd(value: BigDecimal): BigDecimal = floorTo(value, USD_SCALE)

    /** Number of digits after the decimal point in [value]'s plain representation. */
    fun fractionDigits(value: BigDecimal): Int {
        val plain = value.toCanonicalString()
        val dot = plain.indexOf('.')
        return if (dot < 0) 0 else plain.length - dot - 1
    }

    fun min(a: BigDecimal, b: BigDecimal): BigDecimal = if (a <= b) a else b

    fun max(a: BigDecimal, b: BigDecimal): BigDecimal = if (a >= b) a else b
}

/** Canonical plain decimal string with no exponent and no superfluous trailing zeros. */
fun BigDecimal.toCanonicalString(): String {
    val expanded = toStringExpanded()
    if (!expanded.contains('.')) return expanded
    val trimmed = expanded.trimEnd('0').trimEnd('.')
    return if (trimmed == "-0" || trimmed.isEmpty()) "0" else trimmed
}

/** Lossy conversion for presentation-only purposes such as chart geometry. */
fun BigDecimal.toDisplayDouble(): Double = doubleValue(exactRequired = false)

val BigDecimal.isGreaterThanZero: Boolean get() = signum() > 0
val BigDecimal.isLessThanZero: Boolean get() = signum() < 0

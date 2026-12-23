package com.workwithafridi.momoney.core.format

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.isLessThanZero
import com.workwithafridi.momoney.core.decimal.isGreaterThanZero

/**
 * Locale-neutral (en-US style) financial formatting shared by Android and iOS so both
 * native UIs present identical values from identical decimal inputs.
 */
object MoneyFormat {

    /** "$12,345.67"; [signed] adds an explicit "+" for positive values. */
    fun usd(value: BigDecimal, signed: Boolean = false, scale: Long = Decimals.USD_SCALE): String {
        val rounded = Decimals.roundHalfUp(value, scale)
        val sign = when {
            rounded.isLessThanZero -> "−"
            signed && rounded.isGreaterThanZero -> "+"
            else -> ""
        }
        return sign + "$" + group(fixed(rounded.abs(), scale.toInt()))
    }

    /** "0.01234567" with a fixed number of decimals (BTC precision by default). */
    fun btc(
        value: BigDecimal,
        decimals: Int = Decimals.BTC_SCALE.toInt(),
        signed: Boolean = false,
        withUnit: Boolean = true,
    ): String {
        val rounded = Decimals.floorTo(value.abs(), decimals.toLong())
        val sign = when {
            value.isLessThanZero -> "−"
            signed && value.isGreaterThanZero -> "+"
            else -> ""
        }
        val body = group(fixed(rounded, decimals))
        return sign + body + if (withUnit) " BTC" else ""
    }

    /** Price without currency symbol, e.g. "94,250.12". */
    fun price(value: BigDecimal): String = group(fixed(Decimals.roundHalfUp(value, 2).abs(), 2))

    /** "+1.23%" style percentage from a ratio already expressed in percent units. */
    fun percent(value: BigDecimal, signed: Boolean = true, decimals: Int = 2): String {
        val rounded = Decimals.roundHalfUp(value, decimals.toLong())
        // Signed changes keep the direction of a non-zero value that rounds to zero, so the
        // percentage never contradicts the gain/loss colour of the amount next to it.
        val direction = if (signed && rounded.isZero()) value else rounded
        val sign = when {
            signed && direction.isLessThanZero -> "−"
            !signed && rounded.isLessThanZero -> "−"
            signed && direction.isGreaterThanZero -> "+"
            else -> ""
        }
        return sign + fixed(rounded.abs(), decimals) + "%"
    }

    /** Compact notation for large figures, e.g. "1.24K", "3.5M". */
    fun compact(value: BigDecimal): String {
        val thousand = Decimals.of(1_000)
        val million = Decimals.of(1_000_000)
        val billion = Decimals.of(1_000_000_000)
        val abs = value.abs()
        return when {
            abs >= billion -> fixed(Decimals.roundHalfUp(Decimals.divide(abs, billion), 2), 2) + "B"
            abs >= million -> fixed(Decimals.roundHalfUp(Decimals.divide(abs, million), 2), 2) + "M"
            abs >= thousand -> fixed(Decimals.roundHalfUp(Decimals.divide(abs, thousand), 2), 2) + "K"
            else -> fixed(Decimals.roundHalfUp(abs, 2), 2)
        }
    }

    /** Pads/truncates the plain representation of a non-negative value to [decimals] digits. */
    internal fun fixed(value: BigDecimal, decimals: Int): String {
        val plain = value.toStringExpanded()
        val dot = plain.indexOf('.')
        val integer = if (dot < 0) plain else plain.substring(0, dot)
        val fraction = if (dot < 0) "" else plain.substring(dot + 1)
        if (decimals == 0) return integer.ifEmpty { "0" }
        val padded = fraction.padEnd(decimals, '0').take(decimals)
        return integer.ifEmpty { "0" } + "." + padded
    }

    internal fun group(plain: String): String {
        val dot = plain.indexOf('.')
        val integer = if (dot < 0) plain else plain.substring(0, dot)
        val rest = if (dot < 0) "" else plain.substring(dot)
        val grouped = integer.reversed().chunked(3).joinToString(",").reversed()
        return grouped + rest
    }
}

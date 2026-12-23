package com.workwithafridi.momoney.domain.trading

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.isGreaterThanZero
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.Wallet

/**
 * Pure paper-trading arithmetic shared by estimates (UI) and execution (repositories).
 *
 * Rules:
 * - Buy: BTC = USD / price, rounded DOWN to 8 decimals; the actual notional (BTC × price) is debited.
 * - Sell: USD proceeds = BTC × price (exact).
 * - No fees or slippage.
 * - Minimum notional $1, except a sell of the entire BTC balance (dust liquidation).
 * - Notionals and balances are kept exact (no cent rounding); only display rounds (ADR-015).
 */
object TradeCalculator {

    /** Orders below this notional are rejected to avoid meaningless dust trades. */
    val MINIMUM_NOTIONAL_USD: BigDecimal = Decimals.of(1)

    fun maxInputDecimals(unit: AmountUnit): Int = when (unit) {
        AmountUnit.USD -> Decimals.USD_SCALE.toInt()
        AmountUnit.BTC -> Decimals.BTC_SCALE.toInt()
    }

    /** Converts the typed amount into an exact BTC quantity at [price]. */
    fun quantityFor(amount: BigDecimal, unit: AmountUnit, price: BigDecimal): BigDecimal = when (unit) {
        AmountUnit.BTC -> amount
        AmountUnit.USD -> Decimals.floorBtc(Decimals.divide(amount, price))
    }

    fun estimate(
        side: TradeSide,
        amount: BigDecimal?,
        unit: AmountUnit,
        price: BigDecimal,
        wallet: Wallet,
    ): TradeEstimate {
        if (amount == null || !amount.isGreaterThanZero) {
            return TradeEstimate(
                side = side,
                btcQuantity = Decimals.ZERO,
                notionalUsd = Decimals.ZERO,
                referencePrice = price,
                usdAfter = wallet.usd,
                btcAfter = wallet.btc,
                validation = if (amount == null || amount.isZero()) OrderValidation.Empty
                else OrderValidation.Invalid(RejectionReason.INVALID_AMOUNT),
            )
        }
        val quantity = quantityFor(amount, unit, price)
        val notional = quantity * price
        val usdAfter = if (side == TradeSide.BUY) wallet.usd - notional else wallet.usd + notional
        val btcAfter = if (side == TradeSide.BUY) wallet.btc + quantity else wallet.btc - quantity
        return TradeEstimate(
            side = side,
            btcQuantity = quantity,
            notionalUsd = notional,
            referencePrice = price,
            usdAfter = usdAfter,
            btcAfter = btcAfter,
            validation = validate(side, amount, unit, quantity, notional, wallet),
        )
    }

    private fun validate(
        side: TradeSide,
        amount: BigDecimal,
        unit: AmountUnit,
        quantity: BigDecimal,
        notional: BigDecimal,
        wallet: Wallet,
    ): OrderValidation {
        if (Decimals.fractionDigits(amount) > maxInputDecimals(unit)) {
            return OrderValidation.Invalid(RejectionReason.TOO_MANY_DECIMALS)
        }
        if (!quantity.isGreaterThanZero) return OrderValidation.Invalid(RejectionReason.BELOW_MINIMUM)
        // Selling the entire remaining balance is always allowed, so sub-$1 BTC dust left by
        // earlier trades can be liquidated instead of being trapped forever (ADR-015).
        val isFullLiquidation = side == TradeSide.SELL && quantity.compareTo(wallet.btc) == 0
        if (notional < MINIMUM_NOTIONAL_USD && !isFullLiquidation) {
            return OrderValidation.Invalid(RejectionReason.BELOW_MINIMUM)
        }
        return when (side) {
            TradeSide.BUY ->
                if (notional > wallet.usd || (unit == AmountUnit.USD && amount > wallet.usd)) {
                    OrderValidation.Invalid(RejectionReason.INSUFFICIENT_USD)
                } else OrderValidation.Valid
            TradeSide.SELL ->
                if (quantity > wallet.btc) OrderValidation.Invalid(RejectionReason.INSUFFICIENT_BTC)
                else OrderValidation.Valid
        }
    }

    /**
     * Amount for a percentage shortcut, expressed in [unit]. [fraction] is 0..1; 1 means "Max".
     * Results are rounded down to the unit's input precision so they never exceed the balance.
     */
    fun amountForFraction(
        side: TradeSide,
        fraction: BigDecimal,
        unit: AmountUnit,
        price: BigDecimal?,
        wallet: Wallet,
    ): BigDecimal? {
        val scale = maxInputDecimals(unit).toLong()
        return when (side) {
            TradeSide.BUY -> {
                val usd = wallet.usd * fraction
                when (unit) {
                    AmountUnit.USD -> Decimals.floorTo(usd, scale)
                    AmountUnit.BTC -> price?.let { Decimals.floorBtc(Decimals.divide(usd, it)) }
                }
            }
            TradeSide.SELL -> {
                val btc = Decimals.floorBtc(wallet.btc * fraction)
                when (unit) {
                    AmountUnit.BTC -> btc
                    AmountUnit.USD -> price?.let { Decimals.floorTo(btc * it, scale) }
                }
            }
        }
    }
}

package com.workwithafridi.momoney.domain.trading

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.Wallet

/** A user's intent to trade. [intentId] makes execution idempotent (duplicate taps). */
data class MarketOrder(
    val intentId: String,
    val side: TradeSide,
    val amount: BigDecimal,
    val unit: AmountUnit,
)

enum class RejectionReason {
    INVALID_AMOUNT,
    BELOW_MINIMUM,
    TOO_MANY_DECIMALS,
    INSUFFICIENT_USD,
    INSUFFICIENT_BTC,
    PRICE_UNAVAILABLE,
    STALE_PRICE,
    DUPLICATE_ORDER,
}

sealed interface TradeResult {
    data class Filled(val trade: Trade, val wallet: Wallet) : TradeResult
    data class Rejected(val reason: RejectionReason) : TradeResult
}

/** Pre-trade validation outcome for live input feedback. */
sealed interface OrderValidation {
    data object Empty : OrderValidation
    data object Valid : OrderValidation
    data class Invalid(val reason: RejectionReason) : OrderValidation
}

/** Estimated result of an order at a given reference price. */
data class TradeEstimate(
    val side: TradeSide,
    val btcQuantity: BigDecimal,
    val notionalUsd: BigDecimal,
    val referencePrice: BigDecimal,
    val usdAfter: BigDecimal,
    val btcAfter: BigDecimal,
    val validation: OrderValidation,
)

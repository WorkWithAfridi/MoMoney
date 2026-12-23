package com.workwithafridi.momoney.domain.model

import com.ionspin.kotlin.bignum.decimal.BigDecimal

/** How trustworthy the valuation is, so screens never present stale numbers as live. */
sealed interface Valuation {
    data class Live(val priceTimestampMillis: Long) : Valuation
    data class Stale(val priceTimestampMillis: Long) : Valuation
    data object Unavailable : Valuation

    /**
     * No BTC is held, so the value is the cash balance: exact without any market price. Used
     * when the price is stale or missing, so an offline all-cash account is not flagged stale.
     */
    data object CashOnly : Valuation
}

data class PortfolioSnapshot(
    val usdBalance: BigDecimal,
    val btcBalance: BigDecimal,
    val markPrice: BigDecimal?,
    val btcValue: BigDecimal?,
    val totalValue: BigDecimal?,
    /** Percent (0-100) of total value held in BTC; null when unavailable. */
    val btcAllocationPercent: BigDecimal?,
    val initialDepositUsd: BigDecimal,
    /** Total value minus initial deposit. */
    val totalPnl: BigDecimal?,
    val totalPnlPercent: BigDecimal?,
    /** Average cost of currently held BTC (null when nothing held). */
    val averageCost: BigDecimal?,
    val costBasis: BigDecimal,
    val unrealizedPnl: BigDecimal?,
    val unrealizedPnlPercent: BigDecimal?,
    val realizedPnl: BigDecimal,
    val tradeCount: Int,
    val valuation: Valuation,
)

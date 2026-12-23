package com.workwithafridi.momoney.domain.trading

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.isGreaterThanZero
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.PortfolioSnapshot
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.Valuation

/** Portfolio valuation: USD cash + BTC holdings × mark price, with average-cost P/L. */
object PortfolioCalculator {

    fun calculate(account: AccountState, quote: Quote?, freshness: PriceFreshness): PortfolioSnapshot {
        val wallet = account.wallet
        val cost = averageCost(account)
        val price = quote?.price
        // With no BTC held, cash alone is a complete valuation even without a market price.
        // With BTC held and no price, the value is unknown: never present it as zero.
        val btcValue = price?.let { wallet.btc * it } ?: Decimals.ZERO.takeIf { wallet.btc.signum() == 0 }
        val total = btcValue?.let { wallet.usd + it }
        val allocation = btcValue?.let { value ->
            total?.takeIf { it.isGreaterThanZero }?.let { Decimals.divide(value * Decimals.ONE_HUNDRED, it) }
        }
        val totalPnl = total?.let { it - account.initialDepositUsd }
        val totalPnlPct = totalPnl?.let {
            Decimals.divide(it * Decimals.ONE_HUNDRED, account.initialDepositUsd)
        }
        val unrealized = btcValue?.takeIf { wallet.btc.isGreaterThanZero }?.let { it - cost.basis }
        val unrealizedPct = unrealized?.takeIf { cost.basis.isGreaterThanZero }?.let {
            Decimals.divide(it * Decimals.ONE_HUNDRED, cost.basis)
        }
        val valuation = when {
            quote != null && freshness is PriceFreshness.Fresh -> Valuation.Live(quote.timestampMillis)
            wallet.btc.signum() == 0 -> Valuation.CashOnly
            quote == null -> Valuation.Unavailable
            freshness is PriceFreshness.Fresh -> Valuation.Live(quote.timestampMillis)
            else -> Valuation.Stale(quote.timestampMillis)
        }
        return PortfolioSnapshot(
            usdBalance = wallet.usd,
            btcBalance = wallet.btc,
            markPrice = price,
            btcValue = btcValue,
            totalValue = total,
            btcAllocationPercent = allocation,
            initialDepositUsd = account.initialDepositUsd,
            totalPnl = totalPnl,
            totalPnlPercent = totalPnlPct,
            averageCost = if (wallet.btc.isGreaterThanZero) Decimals.divide(cost.basis, wallet.btc) else null,
            costBasis = cost.basis,
            unrealizedPnl = unrealized,
            unrealizedPnlPercent = unrealizedPct,
            realizedPnl = cost.realized,
            tradeCount = account.trades.size,
            valuation = valuation,
        )
    }

    data class CostBasis(val basis: BigDecimal, val realized: BigDecimal)

    /** Average-cost method over the chronological ledger. */
    fun averageCost(account: AccountState): CostBasis {
        var quantity = Decimals.ZERO
        var basis = Decimals.ZERO
        var realized = Decimals.ZERO
        for (trade in account.trades.sortedWith(compareBy({ it.executedAtMillis }, { it.sequence }))) {
            when (trade.side) {
                TradeSide.BUY -> {
                    quantity += trade.btcQuantity
                    basis += trade.notionalUsd
                }
                TradeSide.SELL -> {
                    if (!quantity.isGreaterThanZero) continue
                    val removed = Decimals.divide(basis * trade.btcQuantity, quantity)
                    realized += trade.notionalUsd - removed
                    basis -= removed
                    quantity -= trade.btcQuantity
                    if (!quantity.isGreaterThanZero) basis = Decimals.ZERO
                }
            }
        }
        return CostBasis(basis, realized)
    }
}

package com.workwithafridi.momoney.demo

import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.isLessThanZero
import com.workwithafridi.momoney.core.decimal.toDisplayDouble
import com.workwithafridi.momoney.core.format.MoneyFormat
import com.workwithafridi.momoney.data.mock.DemoFixtures
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.trading.PortfolioCalculator

/** Simple, Swift-friendly portfolio presentation item. Decimal internals stay in Kotlin. */
data class PortfolioSummaryItem(
    val title: String,
    val totalValue: String,
    val usdBalance: String,
    val btcBalance: String,
    val btcValue: String,
    val markPrice: String,
    val totalPnl: String,
    val totalPnlPercent: String,
    /** Direction of the cent-rounded P/L, so "$0.00" is neither a gain nor a loss. */
    val isPnlNegative: Boolean,
    val isPnlFlat: Boolean,
    /** 0.0–1.0, for drawing only. */
    val btcAllocationFraction: Double,
    val btcAllocationLabel: String,
    val usdAllocationLabel: String,
    val tradeCount: Int,
    val recentActivity: List<ActivityLine>,
    val dataNote: String,
)

data class ActivityLine(val title: String, val amount: String, val detail: String, val isBuy: Boolean)

/**
 * Entry point used by the SwiftUI demo. Computes everything with the shared
 * [PortfolioCalculator] so no financial logic is duplicated in Swift.
 */
class PortfolioDemoFacade {

    fun scenarios(): List<String> = listOf(SAMPLE, FRESH)

    fun summary(scenario: String): PortfolioSummaryItem = when (scenario) {
        FRESH -> build("New demo account", DemoFixtures.freshAccount())
        else -> build("Sample portfolio", DemoFixtures.populatedAccount())
    }

    private fun build(title: String, account: AccountState): PortfolioSummaryItem {
        val quote = DemoFixtures.sampleQuote()
        val snapshot = PortfolioCalculator.calculate(account, quote, DemoFixtures.freshFreshness())
        val btcPct = snapshot.btcAllocationPercent ?: Decimals.ZERO
        val pnl = snapshot.totalPnl ?: Decimals.ZERO
        val pnlCents = Decimals.roundHalfUp(pnl, Decimals.USD_SCALE)
        return PortfolioSummaryItem(
            title = title,
            totalValue = MoneyFormat.usd(snapshot.totalValue ?: snapshot.usdBalance),
            usdBalance = MoneyFormat.usd(snapshot.usdBalance),
            btcBalance = MoneyFormat.btc(snapshot.btcBalance),
            btcValue = MoneyFormat.usd(snapshot.btcValue ?: Decimals.ZERO),
            markPrice = MoneyFormat.usd(quote.price),
            totalPnl = MoneyFormat.usd(pnl, signed = true),
            totalPnlPercent = MoneyFormat.percent(snapshot.totalPnlPercent ?: Decimals.ZERO),
            isPnlNegative = pnlCents.isLessThanZero,
            isPnlFlat = pnlCents.signum() == 0,
            btcAllocationFraction = (btcPct.toDisplayDouble() / 100.0).coerceIn(0.0, 1.0),
            btcAllocationLabel = MoneyFormat.percent(btcPct, signed = false, decimals = 1),
            usdAllocationLabel = MoneyFormat.percent(Decimals.ONE_HUNDRED - btcPct, signed = false, decimals = 1),
            tradeCount = snapshot.tradeCount,
            recentActivity = account.trades.take(3).map {
                ActivityLine(
                    title = if (it.side == TradeSide.BUY) "Bought BTC" else "Sold BTC",
                    amount = MoneyFormat.btc(it.btcQuantity, signed = false),
                    detail = "at " + MoneyFormat.usd(it.price),
                    isBuy = it.side == TradeSide.BUY,
                )
            },
            dataNote = "Sample data · BTC marked at a fixed simulated price of ${MoneyFormat.usd(quote.price)}",
        )
    }

    companion object {
        const val SAMPLE = "sample"
        const val FRESH = "fresh"
    }
}

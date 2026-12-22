package com.workwithafridi.momoney.data.mock

import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.Wallet
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.PaperTradingEngine

/**
 * Deterministic demo scenarios for previews, tests and the in-app demo tools.
 * All values are simulated and derived through the real trading engine, so they stay coherent.
 */
object DemoFixtures {
    /** 2026-12-22T09:30:00Z — fixed reference time for deterministic fixtures. */
    const val REFERENCE_TIME_MILLIS = 1_797_931_800_000L
    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR

    fun freshAccount(): AccountState = AccountState(wallet = Wallet.initial(), trades = emptyList())

    fun sampleQuote(timestampMillis: Long = REFERENCE_TIME_MILLIS): Quote =
        Quote(Decimals.of("94250.00"), timestampMillis, MarketDataSource.SIMULATED)

    fun liveConnection(nowMillis: Long = REFERENCE_TIME_MILLIS) = ConnectionStatus(
        state = ConnectionState.LIVE,
        source = MarketDataSource.SIMULATED,
        lastMessageAtMillis = nowMillis,
        reconnectAttempts = 0,
        endpoint = MockMarketRepository.SIMULATED_ENDPOINT,
    )

    fun freshFreshness(): PriceFreshness = PriceFreshness.Fresh(ageMillis = 400)

    private data class Step(val daysAgo: Double, val side: TradeSide, val amount: String, val unit: AmountUnit, val price: String)

    private val populatedSteps = listOf(
        Step(9.2, TradeSide.BUY, "2500.00", AmountUnit.USD, "89412.55"),
        Step(7.6, TradeSide.BUY, "1500.00", AmountUnit.USD, "91230.10"),
        Step(5.1, TradeSide.SELL, "0.01000000", AmountUnit.BTC, "93880.42"),
        Step(3.4, TradeSide.BUY, "2000.00", AmountUnit.USD, "90175.00"),
        Step(1.05, TradeSide.SELL, "0.00800000", AmountUnit.BTC, "95102.77"),
        Step(0.12, TradeSide.BUY, "750.00", AmountUnit.USD, "94010.30"),
    )

    /** A coherent account with history, produced by replaying orders through [PaperTradingEngine]. */
    fun populatedAccount(nowMillis: Long = REFERENCE_TIME_MILLIS): AccountState {
        var state = freshAccount()
        populatedSteps.forEachIndexed { index, step ->
            val at = nowMillis - (step.daysAgo * DAY).toLong()
            val quote = Quote(Decimals.of(step.price), at - 180, MarketDataSource.SIMULATED)
            val order = MarketOrder("fixture-$index", step.side, Decimals.of(step.amount), step.unit)
            val outcome = PaperTradingEngine.apply(state, order, quote, tradeId = fixtureId(index), executedAtMillis = at)
            state = (outcome as PaperTradingEngine.Outcome.Applied).state
        }
        return state
    }

    private fun fixtureId(index: Int) = "MM-DEMO-" + (100_241 + index * 37).toString()
}

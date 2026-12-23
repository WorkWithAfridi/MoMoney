package com.workwithafridi.momoney.domain.trading

import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.TradeSide

/**
 * Applies a market order to an account state. Pure and deterministic: callers are responsible
 * for running it inside their atomic boundary (a mutex in memory, a DB transaction later).
 */
object PaperTradingEngine {

    sealed interface Outcome {
        data class Applied(val state: AccountState, val trade: Trade) : Outcome
        data class Rejected(val reason: RejectionReason) : Outcome
    }

    fun apply(
        state: AccountState,
        order: MarketOrder,
        quote: Quote,
        tradeId: String,
        executedAtMillis: Long,
        sequence: Long = 0,
    ): Outcome {
        val estimate = TradeCalculator.estimate(order.side, order.amount, order.unit, quote.price, state.wallet)
        val validation = estimate.validation
        if (validation is OrderValidation.Invalid) return Outcome.Rejected(validation.reason)
        if (validation is OrderValidation.Empty) return Outcome.Rejected(RejectionReason.INVALID_AMOUNT)

        val wallet = state.wallet.copy(
            usd = estimate.usdAfter,
            btc = estimate.btcAfter,
            revision = state.wallet.revision + 1,
        )
        val trade = Trade(
            id = tradeId,
            side = order.side,
            btcQuantity = estimate.btcQuantity,
            price = quote.price,
            notionalUsd = estimate.notionalUsd,
            executedAtMillis = executedAtMillis,
            quoteTimestampMillis = quote.timestampMillis,
            usdBalanceAfter = wallet.usd,
            btcBalanceAfter = wallet.btc,
            source = quote.source,
            intentId = order.intentId,
            sequence = sequence,
            requestedAmount = order.amount,
            requestedUnit = order.unit,
            usdBalanceBefore = state.wallet.usd,
            btcBalanceBefore = state.wallet.btc,
            exchangeTimeMillis = quote.exchangeTimeMillis,
            marketTradeId = quote.marketTradeId,
        )
        // Defence in depth: validation already guarantees this; never commit a negative balance.
        if (wallet.btc.signum() < 0) return Outcome.Rejected(RejectionReason.INSUFFICIENT_BTC)
        if (wallet.usd.signum() < 0) return Outcome.Rejected(RejectionReason.INSUFFICIENT_USD)
        return Outcome.Applied(state.copy(wallet = wallet, trades = listOf(trade) + state.trades), trade)
    }
}

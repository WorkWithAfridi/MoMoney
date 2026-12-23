package com.workwithafridi.momoney.domain.model

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals

/** Virtual balances. [revision] increments on every mutation; [epoch] increments on reset. */
data class Wallet(
    val usd: BigDecimal,
    val btc: BigDecimal,
    val revision: Long,
    val epoch: Int,
) {
    companion object {
        val INITIAL_USD: BigDecimal = Decimals.of(10_000)
        fun initial(epoch: Int = 0, revision: Long = 0): Wallet =
            Wallet(INITIAL_USD, Decimals.ZERO, revision = revision, epoch = epoch)
    }
}

enum class TradeSide { BUY, SELL }

/** Which unit the user typed the order amount in. */
enum class AmountUnit { USD, BTC }

/**
 * A filled simulated market order, as recorded in the local ledger. Immutable once written;
 * only an explicit account reset removes it.
 */
data class Trade(
    val id: String,
    val side: TradeSide,
    val btcQuantity: BigDecimal,
    val price: BigDecimal,
    val notionalUsd: BigDecimal,
    val executedAtMillis: Long,
    val quoteTimestampMillis: Long,
    val usdBalanceAfter: BigDecimal,
    val btcBalanceAfter: BigDecimal,
    val source: MarketDataSource,
    /** The order intent that produced this trade (idempotency key). */
    val intentId: String = id,
    /** Strictly increasing ledger position; orders trades that share a millisecond. */
    val sequence: Long = 0,
    val requestedAmount: BigDecimal? = null,
    val requestedUnit: AmountUnit? = null,
    val usdBalanceBefore: BigDecimal? = null,
    val btcBalanceBefore: BigDecimal? = null,
    val exchangeTimeMillis: Long? = null,
    val marketTradeId: Long? = null,
)

/** Complete account state: the single source of truth for balances and history. */
data class AccountState(
    val wallet: Wallet,
    /** Newest first. */
    val trades: List<Trade>,
    val initialDepositUsd: BigDecimal = Wallet.INITIAL_USD,
    /** False only for the placeholder shown before persistent storage has been read. */
    val isLoaded: Boolean = true,
)

/**
 * A persisted valuation checkpoint: the wallet stays the source of truth; this is derived data
 * kept so the portfolio can show a timestamped last-known value when no live price exists.
 */
data class ValuationCheckpoint(
    val walletRevision: Long,
    val epoch: Int,
    val price: BigDecimal?,
    val btcValue: BigDecimal?,
    val totalValue: BigDecimal?,
    val valuedAtMillis: Long,
)

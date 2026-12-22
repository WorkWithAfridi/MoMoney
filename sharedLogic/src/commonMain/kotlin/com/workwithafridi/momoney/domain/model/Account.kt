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
        fun initial(epoch: Int = 0): Wallet = Wallet(INITIAL_USD, Decimals.ZERO, revision = 0, epoch = epoch)
    }
}

enum class TradeSide { BUY, SELL }

/** Which unit the user typed the order amount in. */
enum class AmountUnit { USD, BTC }

/** A filled simulated market order, as recorded in the local ledger. */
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
)

/** Complete account state: the single source of truth for balances and history. */
data class AccountState(
    val wallet: Wallet,
    /** Newest first. */
    val trades: List<Trade>,
    val initialDepositUsd: BigDecimal = Wallet.INITIAL_USD,
)

package com.workwithafridi.momoney.data.trading.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * All monetary values are canonical decimal TEXT (`toCanonicalString()`), never REAL, so they
 * round-trip exactly.
 */

/** Single-row wallet: the source of truth for balances. */
@Entity(tableName = "wallet")
data class WalletEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val usd: String,
    val btc: String,
    val revision: Long,
    val epoch: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

/** Immutable ledger row. Only an explicit account reset deletes rows. */
@Entity(
    tableName = "trades",
    indices = [Index(value = ["intentId"], unique = true), Index(value = ["sequence"], unique = true)],
)
data class TradeEntity(
    @PrimaryKey val id: String,
    val intentId: String,
    val sequence: Long,
    val epoch: Int,
    val side: String,
    val requestedAmount: String,
    val requestedUnit: String,
    val btcQuantity: String,
    val price: String,
    val notionalUsd: String,
    val usdBefore: String,
    val usdAfter: String,
    val btcBefore: String,
    val btcAfter: String,
    val executedAtMillis: Long,
    val quoteReceivedAtMillis: Long,
    val exchangeTimeMillis: Long?,
    val marketTradeId: Long?,
    val source: String,
)

/**
 * Every committed order intent, kept across resets: makes execution idempotent even after a
 * reset or process death, and provides a globally increasing ledger sequence.
 */
@Entity(tableName = "order_intents")
data class OrderIntentEntity(
    @PrimaryKey val intentId: String,
    val tradeId: String,
    val sequence: Long,
    val epoch: Int,
    val committedAtMillis: Long,
)

/** Single-row persisted valuation checkpoint (derived data; the wallet stays authoritative). */
@Entity(tableName = "portfolio_snapshot")
data class PortfolioSnapshotEntity(
    @PrimaryKey val id: Int = WalletEntity.SINGLETON_ID,
    val walletRevision: Long,
    val epoch: Int,
    val price: String?,
    val btcValue: String?,
    val totalValue: String?,
    val valuedAtMillis: Long,
)

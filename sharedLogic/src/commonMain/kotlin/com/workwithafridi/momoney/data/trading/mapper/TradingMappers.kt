package com.workwithafridi.momoney.data.trading.mapper

import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.toCanonicalString
import com.workwithafridi.momoney.data.trading.local.PortfolioSnapshotEntity
import com.workwithafridi.momoney.data.trading.local.TradeEntity
import com.workwithafridi.momoney.data.trading.local.WalletEntity
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.ValuationCheckpoint
import com.workwithafridi.momoney.domain.model.Wallet

fun WalletEntity.toDomain(): Wallet = Wallet(Decimals.of(usd), Decimals.of(btc), revision, epoch)

fun Wallet.toEntity(createdAtMillis: Long, updatedAtMillis: Long): WalletEntity = WalletEntity(
    usd = usd.toCanonicalString(),
    btc = btc.toCanonicalString(),
    revision = revision,
    epoch = epoch,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
)

fun Trade.toEntity(epoch: Int): TradeEntity = TradeEntity(
    id = id,
    intentId = intentId,
    sequence = sequence,
    epoch = epoch,
    side = side.name,
    requestedAmount = (requestedAmount ?: btcQuantity).toCanonicalString(),
    requestedUnit = (requestedUnit ?: AmountUnit.BTC).name,
    btcQuantity = btcQuantity.toCanonicalString(),
    price = price.toCanonicalString(),
    notionalUsd = notionalUsd.toCanonicalString(),
    usdBefore = requireNotNull(usdBalanceBefore).toCanonicalString(),
    usdAfter = usdBalanceAfter.toCanonicalString(),
    btcBefore = requireNotNull(btcBalanceBefore).toCanonicalString(),
    btcAfter = btcBalanceAfter.toCanonicalString(),
    executedAtMillis = executedAtMillis,
    quoteReceivedAtMillis = quoteTimestampMillis,
    exchangeTimeMillis = exchangeTimeMillis,
    marketTradeId = marketTradeId,
    source = source.name,
)

fun TradeEntity.toDomain(): Trade = Trade(
    id = id,
    side = TradeSide.valueOf(side),
    btcQuantity = Decimals.of(btcQuantity),
    price = Decimals.of(price),
    notionalUsd = Decimals.of(notionalUsd),
    executedAtMillis = executedAtMillis,
    quoteTimestampMillis = quoteReceivedAtMillis,
    usdBalanceAfter = Decimals.of(usdAfter),
    btcBalanceAfter = Decimals.of(btcAfter),
    source = MarketDataSource.entries.firstOrNull { it.name == source } ?: MarketDataSource.BINANCE,
    intentId = intentId,
    sequence = sequence,
    requestedAmount = Decimals.of(requestedAmount),
    requestedUnit = AmountUnit.valueOf(requestedUnit),
    usdBalanceBefore = Decimals.of(usdBefore),
    btcBalanceBefore = Decimals.of(btcBefore),
    exchangeTimeMillis = exchangeTimeMillis,
    marketTradeId = marketTradeId,
)

fun PortfolioSnapshotEntity.toDomain(): ValuationCheckpoint = ValuationCheckpoint(
    walletRevision = walletRevision,
    epoch = epoch,
    price = price?.let(Decimals::of),
    btcValue = btcValue?.let(Decimals::of),
    totalValue = totalValue?.let(Decimals::of),
    valuedAtMillis = valuedAtMillis,
)

/** Values [wallet] at [price] (null = no price: only a pure-cash wallet has a known total). */
fun snapshotOf(wallet: Wallet, price: com.ionspin.kotlin.bignum.decimal.BigDecimal?, valuedAtMillis: Long): PortfolioSnapshotEntity {
    val btcValue = price?.let { wallet.btc * it } ?: Decimals.ZERO.takeIf { wallet.btc.signum() == 0 }
    return PortfolioSnapshotEntity(
        walletRevision = wallet.revision,
        epoch = wallet.epoch,
        price = price?.toCanonicalString(),
        btcValue = btcValue?.toCanonicalString(),
        totalValue = btcValue?.let { (wallet.usd + it).toCanonicalString() },
        valuedAtMillis = valuedAtMillis,
    )
}

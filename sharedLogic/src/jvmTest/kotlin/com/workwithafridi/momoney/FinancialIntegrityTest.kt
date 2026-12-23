package com.workwithafridi.momoney

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.database.MoMoneyDatabase
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.data.trading.repository.RoomTradingRepository
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.PortfolioCalculator
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Whole-ledger invariants of the persisted trading engine, beyond single-order rules. */
class FinancialIntegrityTest {
    private val temp = TempDatabase()
    private val time = MutableTime(1_797_931_800_000L)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dbs = mutableListOf<MoMoneyDatabase>()

    private fun open() = RoomTradingRepository(temp.open().also { dbs += it }, scope, time)

    private suspend fun RoomTradingRepository.loaded(predicate: (AccountState) -> Boolean = { true }) =
        withTimeout(5_000) { account.first { it.isLoaded && predicate(it) } }

    private fun quote(price: BigDecimal) = Quote(price, time.now, MarketDataSource.BINANCE)

    @AfterTest
    fun tearDown() {
        scope.cancel()
        dbs.forEach { it.close() }
        temp.dir.deleteRecursively()
    }

    @Test
    fun randomTradingSessionKeepsTheLedgerAndAccountingConsistent() = runBlocking<Unit> {
        val repo = open()
        repo.loaded()
        val random = Random(42)
        var price = dec("50000")
        var filled = 0
        repeat(80) { i ->
            time.now += 1_000
            // Prices with cents and sub-cent noise, as Binance quotes them.
            price = Decimals.roundHalfUp(price * dec((0.97 + random.nextDouble() * 0.06).toString()), 2)
            val wallet = repo.loaded { it.trades.size == filled }.wallet
            val order = if (random.nextBoolean() || wallet.btc.signum() == 0) {
                val usd = Decimals.floorTo(wallet.usd * dec(random.nextDouble().toString()), 2)
                MarketOrder("o$i", TradeSide.BUY, usd, AmountUnit.USD)
            } else {
                val btc = if (random.nextInt(5) == 0) wallet.btc else Decimals.floorTo(wallet.btc * dec(random.nextDouble().toString()), 8)
                MarketOrder("o$i", TradeSide.SELL, btc, AmountUnit.BTC)
            }
            when (val result = repo.executeMarketOrder(order, quote(price))) {
                is TradeResult.Filled -> {
                    filled++
                    assertEquals(price, result.trade.price, "fills at exactly the captured quote")
                }
                is TradeResult.Rejected -> assertTrue(
                    result.reason in setOf(RejectionReason.BELOW_MINIMUM, RejectionReason.INVALID_AMOUNT),
                    "only size rejections are expected here, got ${result.reason}",
                )
            }
        }
        assertTrue(filled > 40, "the session must exercise the engine (filled $filled)")

        // Reopen from disk: everything below is checked against persisted rows.
        dbs.first().close()
        dbs.clear()
        val account = open().loaded { it.trades.size == filled }
        val chronological = account.trades.sortedBy { it.sequence }

        var usd = dec("10000")
        var btc = Decimals.ZERO
        chronological.forEachIndexed { index, t ->
            assertEquals(usd, t.usdBalanceBefore, "trade $index starts where the previous one ended")
            assertEquals(btc, t.btcBalanceBefore)
            assertEquals(t.btcQuantity * t.price, t.notionalUsd, "notional is exact")
            assertTrue(t.btcQuantity.scale <= 8 || Decimals.floorTo(t.btcQuantity, 8) == t.btcQuantity, "BTC has at most 8 decimals")
            if (t.side == TradeSide.BUY) { usd -= t.notionalUsd; btc += t.btcQuantity } else { usd += t.notionalUsd; btc -= t.btcQuantity }
            assertTrue(usd.signum() >= 0 && btc.signum() >= 0, "never negative")
            assertEquals(usd, t.usdBalanceAfter)
            assertEquals(btc, t.btcBalanceAfter)
            if (index > 0) assertTrue(t.sequence > chronological[index - 1].sequence)
        }
        assertEquals(usd, account.wallet.usd, "wallet equals the replayed ledger")
        assertEquals(btc, account.wallet.btc)

        // Average-cost accounting identity: total P/L = realized + unrealized, at any mark price.
        val mark = dec("61234.56")
        val snapshot = PortfolioCalculator.calculate(account, quote(mark), PriceFreshness.Fresh(0))
        val total = snapshot.totalPnl!!
        val parts = snapshot.realizedPnl + (snapshot.unrealizedPnl ?: Decimals.ZERO)
        assertTrue((total - parts).abs() < dec("0.000000000001"), "P/L identity off by ${total - parts}")
    }

    @Test
    fun concurrentFullBalanceSellsFillExactlyOnce() = runBlocking<Unit> {
        val repo = open()
        repo.loaded()
        repo.executeMarketOrder(MarketOrder("buy", TradeSide.BUY, dec("5000"), AmountUnit.USD), quote(dec("50000")))
        val btc = repo.loaded { it.trades.size == 1 }.wallet.btc
        val results = (1..12).map { i ->
            async(Dispatchers.Default) {
                repo.executeMarketOrder(MarketOrder("sell$i", TradeSide.SELL, btc, AmountUnit.BTC), quote(dec("50000")))
            }
        }.awaitAll()
        assertEquals(1, results.count { it is TradeResult.Filled })
        assertTrue(results.filterIsInstance<TradeResult.Rejected>().all { it.reason == RejectionReason.INSUFFICIENT_BTC })
        val after = repo.loaded { it.trades.size == 2 }.wallet
        assertDecimalEquals("0", after.btc)
        assertDecimalEquals("10000", after.usd)
    }
}

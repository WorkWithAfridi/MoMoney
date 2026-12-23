package com.workwithafridi.momoney

import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.data.trading.repository.RoomTradingRepository
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeCalculator
import com.workwithafridi.momoney.domain.trading.TradeResult
import com.workwithafridi.momoney.domain.usecase.ExecuteTradeUseCase
import com.workwithafridi.momoney.data.mock.MockMarketRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RoomTradingRepositoryTest {
    private val temp = TempDatabase()
    private val time = MutableTime(1_797_931_800_000L)
    private val scopes = mutableListOf<CoroutineScope>()
    private val dbs = mutableListOf<com.workwithafridi.momoney.core.database.MoMoneyDatabase>()

    private fun quote(price: String, tradeId: Long = 7) =
        Quote(dec(price), time.now, MarketDataSource.BINANCE, exchangeTimeMillis = time.now - 3, marketTradeId = tradeId)

    private fun repo(tradeIdFor: ((Long) -> String)? = null): RoomTradingRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default).also { scopes += it }
        val db = temp.open().also { dbs += it }
        return if (tradeIdFor == null) RoomTradingRepository(db, scope, time) else RoomTradingRepository(db, scope, time, tradeIdFor)
    }

    private suspend fun RoomTradingRepository.loaded(predicate: (AccountState) -> Boolean = { true }): AccountState =
        withTimeout(5_000) { account.first { it.isLoaded && predicate(it) } }

    private fun buy(id: String, usd: String, epoch: Int? = null) = MarketOrder(id, TradeSide.BUY, dec(usd), AmountUnit.USD, epoch)
    private fun sell(id: String, btc: String) = MarketOrder(id, TradeSide.SELL, dec(btc), AmountUnit.BTC)

    @AfterTest
    fun tearDown() {
        scopes.forEach { it.cancel() }
        dbs.forEach { it.close() }
        temp.dir.deleteRecursively()
    }

    @Test
    fun walletIsInitialisedExactlyOnce() = runBlocking<Unit> {
        val repo = repo()
        val initial = repo.loaded()
        assertDecimalEquals("10000", initial.wallet.usd)
        assertDecimalEquals("0", initial.wallet.btc)
        assertEquals(0, initial.wallet.epoch)

        assertIs<TradeResult.Filled>(repo.executeMarketOrder(buy("a", "100"), quote("50000")))
        repo.ensureWallet() // e.g. a later startup: must not reset the account
        val after = repo.loaded { it.trades.size == 1 }
        assertDecimalEquals("9900", after.wallet.usd)
    }

    @Test
    fun buyAndSellCommitExactLedgerRowsAtTheCapturedPrice() = runBlocking<Unit> {
        val repo = repo()
        repo.loaded()
        val q = quote("30000.03", tradeId = 123)
        val buy = assertIs<TradeResult.Filled>(repo.executeMarketOrder(buy("b1", "100"), q))
        // 100 / 30000.03 = 0.003333330… → floor to 8 dp; debit is the exact notional
        // 0.00333333 × 30000.03 = 99.9999999999 (not rounded to cents).
        assertDecimalEquals("0.00333333", buy.trade.btcQuantity)
        assertDecimalEquals("99.9999999999", buy.trade.notionalUsd)
        assertDecimalEquals("30000.03", buy.trade.price)
        assertEquals(123L, buy.trade.marketTradeId)
        assertEquals(q.exchangeTimeMillis, buy.trade.exchangeTimeMillis)
        assertDecimalEquals("10000", buy.trade.usdBalanceBefore)
        assertDecimalEquals("9900.0000000001", buy.trade.usdBalanceAfter)

        val sell = assertIs<TradeResult.Filled>(repo.executeMarketOrder(sell("s1", "0.00133333"), quote("31000")))
        assertDecimalEquals("41.33323", sell.trade.notionalUsd)

        val account = repo.loaded { it.trades.size == 2 }
        assertDecimalEquals("9941.3332300001", account.wallet.usd)
        assertDecimalEquals("0.002", account.wallet.btc)
        assertEquals(listOf("s1", "b1"), account.trades.map { it.intentId }, "newest first")
        assertEquals(listOf(2L, 1L), account.trades.map { it.sequence })
        assertEquals(2L, account.wallet.revision)
        // Conservation: cash + spent − proceeds is exactly the initial deposit.
        val spent = account.trades.filter { it.side == TradeSide.BUY }.fold(Decimals.ZERO) { a, t -> a + t.notionalUsd }
        val received = account.trades.filter { it.side == TradeSide.SELL }.fold(Decimals.ZERO) { a, t -> a + t.notionalUsd }
        assertDecimalEquals("10000", account.wallet.usd + spent - received)

        val snapshot = withTimeout(5_000) { repo.lastValuation.first { it?.walletRevision == 2L } }!!
        assertDecimalEquals("31000", snapshot.price)
        assertDecimalEquals((account.wallet.usd + account.wallet.btc * dec("31000")).toStringExpanded(), snapshot.totalValue)
    }

    @Test
    fun insufficientBalancesAreRejectedWithoutChanges() = runBlocking<Unit> {
        val repo = repo()
        val before = repo.loaded()
        assertEquals(TradeResult.Rejected(RejectionReason.INSUFFICIENT_USD), repo.executeMarketOrder(buy("x", "10000.01"), quote("50000")))
        assertEquals(TradeResult.Rejected(RejectionReason.INSUFFICIENT_BTC), repo.executeMarketOrder(sell("y", "0.001"), quote("50000")))
        assertEquals(before.wallet, repo.loaded().wallet)
        assertEquals(null, repo.tradeForIntent("x"))
    }

    @Test
    fun maxBuyAndDustLiquidation() = runBlocking<Unit> {
        val repo = repo()
        val wallet = repo.loaded().wallet
        val price = dec("94250.17")
        val max = TradeCalculator.amountForFraction(TradeSide.BUY, dec("1"), AmountUnit.USD, price, wallet)!!
        assertIs<TradeResult.Filled>(repo.executeMarketOrder(buy("max", max.toStringExpanded()), quote("94250.17")))
        val afterMax = repo.loaded { it.trades.size == 1 }.wallet
        assertTrue(afterMax.usd.signum() >= 0 && afterMax.usd < dec("1"), "max buy leaves only sub-dollar change: ${afterMax.usd}")

        // Sell all but a sub-$1 sliver, then liquidate that dust (below the $1 minimum).
        val keep = dec("0.00000500") // ≈ $0.47
        assertIs<TradeResult.Filled>(repo.executeMarketOrder(sell("most", (afterMax.btc - keep).toStringExpanded()), quote("94250.17")))
        assertEquals(TradeResult.Rejected(RejectionReason.BELOW_MINIMUM), repo.executeMarketOrder(sell("part", "0.000002"), quote("94250.17")))
        assertIs<TradeResult.Filled>(repo.executeMarketOrder(sell("dust", keep.toStringExpanded()), quote("94250.17")))
        val final = repo.loaded { it.trades.size == 3 }.wallet
        assertDecimalEquals("0", final.btc)
    }

    @Test
    fun duplicateIntentsNeverExecuteTwiceEvenAfterReset() = runBlocking<Unit> {
        val repo = repo()
        repo.loaded()
        assertIs<TradeResult.Filled>(repo.executeMarketOrder(buy("same", "100"), quote("50000")))
        assertEquals(TradeResult.Rejected(RejectionReason.DUPLICATE_ORDER), repo.executeMarketOrder(buy("same", "100"), quote("50000")))
        repo.resetAccount()
        assertEquals(TradeResult.Rejected(RejectionReason.DUPLICATE_ORDER), repo.executeMarketOrder(buy("same", "100"), quote("50000")))
        assertEquals(0, repo.loaded { it.wallet.epoch == 1 }.trades.size)
    }

    @Test
    fun concurrentOrdersSerialiseAndNeverOverdraw() = runBlocking<Unit> {
        val repo = repo()
        repo.loaded()
        val results = (1..25).map { i ->
            async(Dispatchers.Default) { repo.executeMarketOrder(buy("c$i", "1000"), quote("50000")) }
        }.awaitAll()
        assertEquals(10, results.count { it is TradeResult.Filled })
        assertEquals(15, results.count { it == TradeResult.Rejected(RejectionReason.INSUFFICIENT_USD) })
        val account = repo.loaded { it.trades.size == 10 }
        assertDecimalEquals("0", account.wallet.usd)
        assertDecimalEquals("0.2", account.wallet.btc)
        assertEquals((1L..10L).toList(), account.trades.map { it.sequence }.sorted())
    }

    @Test
    fun failedWriteRollsBackTheWholeTransaction() = runBlocking<Unit> {
        // Every trade gets the same ID, so the second insert violates the primary key after the
        // wallet row has already been updated inside the transaction.
        val repo = repo(tradeIdFor = { "FIXED" })
        repo.loaded()
        assertIs<TradeResult.Filled>(repo.executeMarketOrder(buy("one", "100"), quote("50000")))
        val committed = repo.loaded { it.trades.size == 1 }

        val market = FixedMarket(quote("50000"))
        val execute = ExecuteTradeUseCase(market, repo, time, PriceFreshnessPolicy())
        assertEquals(TradeResult.Rejected(RejectionReason.STORAGE_FAILURE), execute(buy("two", "100")))
        val after = repo.loaded()
        assertEquals(committed.wallet, after.wallet, "wallet change rolled back")
        assertEquals(1, after.trades.size)
        assertEquals(null, repo.tradeForIntent("two"), "no intent recorded for the failed order")
    }

    @Test
    fun resetIsAtomicAndRejectsOrdersComposedBeforeIt() = runBlocking<Unit> {
        val repo = repo()
        repo.loaded()
        repo.executeMarketOrder(buy("a", "2500"), quote("50000"))
        val epochBefore = repo.loaded { it.trades.size == 1 }.wallet.epoch
        repo.resetAccount()
        val reset = repo.loaded { it.wallet.epoch == epochBefore + 1 }
        assertDecimalEquals("10000", reset.wallet.usd)
        assertDecimalEquals("0", reset.wallet.btc)
        assertTrue(reset.trades.isEmpty())
        assertEquals(2L, reset.wallet.revision)
        val snapshot = withTimeout(5_000) { repo.lastValuation.first { it?.epoch == reset.wallet.epoch } }!!
        assertDecimalEquals("10000", snapshot.totalValue)

        assertEquals(
            TradeResult.Rejected(RejectionReason.ACCOUNT_CHANGED),
            repo.executeMarketOrder(buy("stale", "100", epoch = epochBefore), quote("50000")),
        )
        assertIs<TradeResult.Filled>(repo.executeMarketOrder(buy("fresh", "100", epoch = reset.wallet.epoch), quote("50000")))
    }

    @Test
    fun valuationCheckpointsNeverGoBackwards() = runBlocking<Unit> {
        val repo = repo()
        repo.loaded()
        time.now += 10_000
        repo.recordValuation(quote("60000"))
        repo.recordValuation(quote("1").copy(timestampMillis = time.now - 5_000))
        val snapshot = withTimeout(5_000) { repo.lastValuation.first { it?.price != null } }!!
        assertDecimalEquals("60000", snapshot.price)
    }

    @Test
    fun walletAndHistorySurviveReopeningTheDatabase() = runBlocking<Unit> {
        val first = repo()
        first.loaded()
        first.executeMarketOrder(buy("p1", "1234.56"), quote("47000"))
        first.executeMarketOrder(sell("p2", "0.01"), quote("48000"))
        val before = first.loaded { it.trades.size == 2 }
        scopes.forEach { it.cancel() }
        dbs.forEach { it.close() }

        val reopened = repo()
        val after = reopened.loaded { it.trades.size == 2 }
        assertEquals(before.wallet, after.wallet)
        assertEquals(before.trades, after.trades)
        assertNotNull(reopened.tradeForIntent("p1"))
        assertEquals(TradeResult.Rejected(RejectionReason.DUPLICATE_ORDER), reopened.executeMarketOrder(buy("p1", "1"), quote("47000")))
    }

    /** Minimal live market for the use case: one fresh quote on connection generation 0. */
    private class FixedMarket(quote: Quote) : com.workwithafridi.momoney.domain.repository.MarketRepository {
        override val latestQuote: StateFlow<Quote?> = MutableStateFlow(quote)
        override val connection: StateFlow<ConnectionStatus> =
            MutableStateFlow(ConnectionStatus(ConnectionState.LIVE, MarketDataSource.BINANCE, quote.timestampMillis, 0, "test"))
        override fun candles(interval: com.workwithafridi.momoney.domain.model.CandleInterval) = kotlinx.coroutines.flow.emptyFlow<com.workwithafridi.momoney.domain.model.CandleSeriesState>()
        override fun dailyStats() = kotlinx.coroutines.flow.flowOf(null)
        override fun refreshCandles(interval: com.workwithafridi.momoney.domain.model.CandleInterval) = Unit
        override suspend fun reconnect() = Unit
    }
}

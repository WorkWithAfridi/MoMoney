package com.workwithafridi.momoney

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.database.MoMoneyDatabase
import com.workwithafridi.momoney.core.database.buildMoMoneyDatabase
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.trading.repository.RoomTradingRepository
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.trading.MarketOrder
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The production Room trading repository on a real Android device with the bundled driver. */
class RoomTradingRepositoryDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "device-test-${System.nanoTime()}.db")
    private val time = TimeProvider { 1_797_931_800_000L }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val opened = mutableListOf<MoMoneyDatabase>()

    private fun open(): RoomTradingRepository {
        val db = Room.databaseBuilder<MoMoneyDatabase>(context, file.absolutePath).buildMoMoneyDatabase()
        opened += db
        return RoomTradingRepository(db, scope, time)
    }

    private suspend fun RoomTradingRepository.loaded(predicate: (AccountState) -> Boolean = { true }) =
        withTimeout(5_000) { account.first { it.isLoaded && predicate(it) } }

    private fun quote() = Quote(BigDecimal.parseString("50000"), time.nowMillis(), MarketDataSource.BINANCE)
    private fun buy(id: String, usd: String) = MarketOrder(id, TradeSide.BUY, BigDecimal.parseString(usd), AmountUnit.USD)

    @After
    fun tearDown() {
        scope.cancel()
        opened.forEach { it.close() }
        context.deleteDatabase(file.absolutePath)
        file.delete()
    }

    @Test
    fun tradesSurviveClosingAndReopeningTheDatabase() = runBlocking {
        val first = open()
        first.loaded()
        assertTrue(first.executeMarketOrder(buy("a", "2500"), quote()) is TradeResult.Filled)
        opened.removeAt(0).close()

        val reopened = open().loaded { it.trades.size == 1 }
        assertEquals("7500", reopened.wallet.usd.toStringExpanded())
        assertEquals("0.05", reopened.wallet.btc.toStringExpanded())
        assertEquals("a", reopened.trades.single().intentId)
    }

    @Test
    fun concurrentDuplicatesCommitOnce() = runBlocking {
        val repo = open()
        repo.loaded()
        val results = (1..10).map { scope.async { repo.executeMarketOrder(buy("same", "100"), quote()) } }.awaitAll()
        assertEquals(1, results.count { it is TradeResult.Filled })
        assertEquals(9, results.count { (it as? TradeResult.Rejected)?.reason == RejectionReason.DUPLICATE_ORDER })
        assertEquals(1, repo.loaded { it.trades.size == 1 }.trades.size)
    }
}

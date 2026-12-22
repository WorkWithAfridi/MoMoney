package com.workwithafridi.momoney

import com.workwithafridi.momoney.data.mock.DemoFixtures
import com.workwithafridi.momoney.data.mock.MockTradingRepository
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.Valuation
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.PortfolioCalculator
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TradingRepositoryTest {
    private val time = MutableTime(DemoFixtures.REFERENCE_TIME_MILLIS)
    private val quote = Quote(dec("50000"), time.now, MarketDataSource.SIMULATED)

    private fun repo() = MockTradingRepository(time, processingDelayMillis = 0)

    @Test
    fun buyThenSellUpdatesWalletAndLedgerCoherently() = runTest {
        val repo = repo()
        val buy = repo.executeMarketOrder(MarketOrder("a", TradeSide.BUY, dec("2500"), AmountUnit.USD), quote)
        assertIs<TradeResult.Filled>(buy)
        assertDecimalEquals("0.05", buy.trade.btcQuantity)
        assertDecimalEquals("7500", repo.account.value.wallet.usd)

        val sell = repo.executeMarketOrder(
            MarketOrder("b", TradeSide.SELL, dec("0.02"), AmountUnit.BTC),
            quote.copy(price = dec("60000")),
        )
        assertIs<TradeResult.Filled>(sell)
        val account = repo.account.value
        assertDecimalEquals("8700", account.wallet.usd)
        assertDecimalEquals("0.03", account.wallet.btc)
        assertEquals(listOf("b", "a").size, account.trades.size)
        assertEquals(TradeSide.SELL, account.trades.first().side)
        assertEquals(2L, account.wallet.revision)
    }

    @Test
    fun duplicateIntentIsRejected() = runTest {
        val repo = repo()
        val order = MarketOrder("same", TradeSide.BUY, dec("100"), AmountUnit.USD)
        assertIs<TradeResult.Filled>(repo.executeMarketOrder(order, quote))
        assertEquals(TradeResult.Rejected(RejectionReason.DUPLICATE_ORDER), repo.executeMarketOrder(order, quote))
        assertEquals(1, repo.account.value.trades.size)
    }

    @Test
    fun insufficientFundsLeavesStateUntouched() = runTest {
        val repo = repo()
        val before = repo.account.value
        val result = repo.executeMarketOrder(MarketOrder("x", TradeSide.BUY, dec("20000"), AmountUnit.USD), quote)
        assertEquals(TradeResult.Rejected(RejectionReason.INSUFFICIENT_USD), result)
        assertEquals(before, repo.account.value)
    }

    @Test
    fun resetRestoresInitialFundsAndBumpsEpoch() = runTest {
        val repo = repo()
        repo.executeMarketOrder(MarketOrder("a", TradeSide.BUY, dec("100"), AmountUnit.USD), quote)
        repo.resetAccount()
        val account = repo.account.value
        assertDecimalEquals("10000", account.wallet.usd)
        assertDecimalEquals("0", account.wallet.btc)
        assertTrue(account.trades.isEmpty())
        assertEquals(1, account.wallet.epoch)
    }

    @Test
    fun portfolioValuationAndAverageCost() {
        val account = DemoFixtures.populatedAccount()
        val snapshot = PortfolioCalculator.calculate(account, DemoFixtures.sampleQuote(), PriceFreshness.Fresh(0))
        val expectedTotal = account.wallet.usd + account.wallet.btc * dec("94250")
        assertDecimalEquals(expectedTotal.toStringExpanded(), snapshot.totalValue)
        assertIs<Valuation.Live>(snapshot.valuation)
        assertEquals(6, snapshot.tradeCount)
        assertTrue(snapshot.averageCost != null)

        val unavailable = PortfolioCalculator.calculate(account, null, PriceFreshness.Unavailable)
        assertEquals(null, unavailable.totalValue)
        assertEquals(Valuation.Unavailable, unavailable.valuation)
    }
}

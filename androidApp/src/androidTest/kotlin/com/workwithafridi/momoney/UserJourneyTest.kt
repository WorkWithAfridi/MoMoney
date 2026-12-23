package com.workwithafridi.momoney

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.ThemePreference
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.TradeResult
import com.workwithafridi.momoney.support.JourneyRobot
import com.workwithafridi.momoney.support.TestGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * End-to-end user journeys through the real UI, view models, use cases, Room trading repository
 * and DataStore, with a deterministic market at $50,000 instead of live Binance prices.
 */
class UserJourneyTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private val robot = JourneyRobot(compose)
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var graph: TestGraph
    private var scenario: ActivityScenario<MainActivity>? = null

    private fun launch(signedIn: Boolean = true) {
        graph = TestGraph.install(context)
        if (signedIn) runBlocking {
            graph.session.completeOnboarding()
            graph.session.signInWithDemoAccount()
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        scenario?.close()
        TestGraph.uninstall()
    }

    private fun awaitTrades(count: Int) = runBlocking {
        withTimeout(5_000) { graph.trading.account.first { it.isLoaded && it.trades.size == count } }
    }

    @Test
    fun onboardingAndDemoSignInLandOnALiveMarket() {
        launch(signedIn = false)
        robot.tap("Skip")
        robot.tap("Continue with Demo Account")
        robot.waitForText("$50,000.00")
        robot.waitForText("Binance · Live")
        robot.button("Buy BTC").assertIsEnabled()
        robot.button("Sell BTC").assertIsNotEnabled() // nothing to sell in a new $10,000 / 0 BTC wallet
        assertTrue(graph.session.session.value.isSignedIn)
    }

    @Test
    fun buyAndSellUpdateWalletPortfolioAndActivity() {
        launch()
        robot.waitForText("$50,000.00")
        robot.buy("1000")
        robot.waitForText("Bought 0.02000000 BTC")
        robot.waitForText("MM-000001")
        robot.tap("Done")

        val afterBuy = awaitTrades(1)
        assertEquals("9000", afterBuy.wallet.usd.toStringExpanded())
        assertEquals("0.02", afterBuy.wallet.btc.toStringExpanded())
        assertEquals("50000", afterBuy.trades.single().price.toStringExpanded())

        robot.tab("Portfolio")
        robot.waitForText("$9,000.00")
        robot.waitForText("0.02000000 BTC")

        robot.tab("Market")
        robot.tap("Sell BTC")
        robot.tap("Max")
        robot.tap("Review sell")
        robot.tap("Confirm sell")
        robot.waitForText("Sold 0.02000000 BTC")
        robot.tap("Done")

        val afterSell = awaitTrades(2)
        assertEquals("10000", afterSell.wallet.usd.toStringExpanded())
        assertEquals("0", afterSell.wallet.btc.toStringExpanded())

        robot.tab("Activity")
        robot.waitForText("2 trades · 1 buys · 1 sells")
    }

    @Test
    fun invalidAmountsCannotBeReviewed() {
        launch()
        robot.waitForText("$50,000.00")
        robot.tap("Buy BTC")
        robot.type("10001")
        robot.waitForText("Not enough USD available.")
        robot.button("Review buy").assertIsNotEnabled()

        robot.backspace(times = 5) // back to empty
        robot.type("0.5")
        robot.waitForText("Minimum order is $1.00.")
        robot.button("Review buy").assertIsNotEnabled()
        assertTrue(graph.trading.account.value.trades.isEmpty())
    }

    @Test
    fun offlineAndStalePricesPauseTradingUntilTheFeedRecovers() {
        launch()
        robot.waitForText("$50,000.00")
        robot.button("Buy BTC").assertIsEnabled()

        graph.market.setState(ConnectionState.OFFLINE)
        robot.waitForText("You're offline")
        robot.button("Buy BTC").assertIsNotEnabled()

        graph.market.setState(ConnectionState.LIVE)
        robot.waitUntilGone("You're offline")
        compose.waitUntil(10_000) { runCatching { robot.button("Buy BTC").assertIsEnabled() }.isSuccess }

        graph.market.ticking.value = false // the socket stays "live" but no trades arrive
        robot.waitForText("Price is stale", timeoutMillis = 12_000)
        robot.button("Buy BTC").assertIsNotEnabled()

        graph.market.ticking.value = true
        robot.waitUntilGone("Price is stale")
        compose.waitUntil(10_000) { runCatching { robot.button("Buy BTC").assertIsEnabled() }.isSuccess }
    }

    @Test
    fun preferencesAreSavedThroughDataStore() {
        launch()
        robot.waitForText("$50,000.00")
        robot.tab("Profile")
        robot.tap("Appearance")
        robot.tap("Warm graphite", substring = true)
        robot.tap("15m")
        runBlocking {
            withTimeout(5_000) {
                graph.preferences.preferences.first { it.theme == ThemePreference.DARK && it.defaultInterval == CandleInterval.FIFTEEN_MINUTES }
            }
        }
        robot.waitForText("Preferences are saved on this device.")
    }

    @Test
    fun resetRestoresTheStartingWalletAndClearsHistory() {
        launch()
        robot.waitForText("$50,000.00")
        runBlocking {
            graph.trading.account.first { it.isLoaded }
            val quote = Quote(BigDecimal.parseString("50000"), System.currentTimeMillis(), MarketDataSource.BINANCE)
            val result = graph.trading.executeMarketOrder(MarketOrder("seed", TradeSide.BUY, BigDecimal.parseString("2500"), AmountUnit.USD), quote)
            assertTrue(result is TradeResult.Filled)
        }
        robot.tab("Profile")
        robot.tap("Reset paper account")
        robot.tap("Reset account")
        awaitTrades(0)
        assertEquals(1, graph.trading.account.value.wallet.epoch)

        robot.tab("Portfolio")
        robot.waitForText("$10,000.00")
        robot.tab("Activity")
        robot.waitForText("No trades yet")
    }
}

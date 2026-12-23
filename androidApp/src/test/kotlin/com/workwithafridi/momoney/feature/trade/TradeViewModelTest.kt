package com.workwithafridi.momoney.feature.trade

import androidx.lifecycle.SavedStateHandle
import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.designsystem.component.KeypadKey
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.mock.MockPreferencesRepository
import com.workwithafridi.momoney.data.mock.MockTradingRepository
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.usecase.ExecuteTradeUseCase
import com.workwithafridi.momoney.domain.usecase.ObserveMarketStatusUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * TradeViewModel against the real use cases and the in-memory trading repository, with a
 * controllable market. Virtual time drives both the coroutines and the freshness clock.
 */
class TradeViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val time = TimeProvider { dispatcher.scheduler.currentTime }
    private val market = FakeMarket()
    private val trading = MockTradingRepository(time, processingDelayMillis = 300)
    private val policy = PriceFreshnessPolicy()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): TradeViewModel {
        val status = ObserveMarketStatusUseCase(market, time, policy)
        val vm = TradeViewModel(trading, MockPreferencesRepository(), status, ExecuteTradeUseCase(market, trading, time, policy), savedState)
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    private fun TestScope.goLive(price: String = "50000") {
        market.tick(price, testScheduler.currentTime)
        runCurrent()
        advanceTimeBy(300) // past the presentation sample window
        runCurrent()
    }

    private fun TradeViewModel.type(amount: String) = amount.forEach { c ->
        onAction(TradeAction.Key(if (c == '.') KeypadKey.Decimal else KeypadKey.Digit(c)))
    }

    @Test
    fun buyFillsOnlyAfterRepositoryCommits() = runTest(dispatcher) {
        val vm = viewModel()
        goLive()
        vm.onAction(TradeAction.Open(TradeSide.BUY))
        vm.type("1000")
        runCurrent()
        assertTrue(vm.state.value.canSubmit)

        vm.onAction(TradeAction.Submit)
        runCurrent()
        assertEquals(TradeStep.Review, vm.state.value.step)

        market.tick("50000", testScheduler.currentTime) // keep the quote fresh at confirm time
        vm.onAction(TradeAction.Confirm)
        runCurrent()
        assertEquals(TradeStep.Processing, vm.state.value.step)
        assertTrue(trading.account.value.trades.isEmpty(), "no fill before the commit returns")

        advanceTimeBy(400)
        runCurrent()
        val success = assertIs<TradeStep.Success>(vm.state.value.step)
        assertTrue(success.receipt.isBuy)
        assertEquals(1, trading.account.value.trades.size)
        assertEquals("0.02", trading.account.value.wallet.btc.toStringExpanded())
    }

    @Test
    fun doubleConfirmExecutesOnce() = runTest(dispatcher) {
        val vm = viewModel()
        goLive()
        vm.onAction(TradeAction.Open(TradeSide.BUY))
        vm.type("100")
        runCurrent()
        vm.onAction(TradeAction.Submit)
        runCurrent()
        market.tick("50000", testScheduler.currentTime)
        vm.onAction(TradeAction.Confirm)
        vm.onAction(TradeAction.Confirm)
        runCurrent()
        vm.onAction(TradeAction.Confirm)
        advanceTimeBy(1_000)
        runCurrent()
        assertIs<TradeStep.Success>(vm.state.value.step)
        assertEquals(1, trading.account.value.trades.size)
    }

    @Test
    fun stalePriceBlocksSubmitAndRejectsConfirm() = runTest(dispatcher) {
        val vm = viewModel()
        goLive()
        vm.onAction(TradeAction.Open(TradeSide.BUY))
        vm.type("100")
        runCurrent()
        vm.onAction(TradeAction.Submit)
        runCurrent()
        assertEquals(TradeStep.Review, vm.state.value.step)

        advanceTimeBy(6_000) // no new trades: the quote ages past the 5s limit
        runCurrent()
        assertFalse(vm.state.value.canSubmit)
        vm.onAction(TradeAction.Confirm)
        advanceTimeBy(1_000)
        runCurrent()
        assertIs<TradeStep.Failure>(vm.state.value.step)
        assertTrue(trading.account.value.trades.isEmpty())
    }

    @Test
    fun resetBetweenReviewAndConfirmRejectsTheOrder() = runTest(dispatcher) {
        val vm = viewModel()
        goLive()
        vm.onAction(TradeAction.Open(TradeSide.BUY))
        vm.type("100")
        runCurrent()
        vm.onAction(TradeAction.Submit)
        runCurrent()

        trading.resetAccount()
        market.tick("50000", testScheduler.currentTime)
        vm.onAction(TradeAction.Confirm)
        advanceTimeBy(1_000)
        runCurrent()
        val failure = assertIs<TradeStep.Failure>(vm.state.value.step)
        assertTrue(failure.message.contains("reset"))
        assertTrue(trading.account.value.trades.isEmpty())
    }

    @Test
    fun insufficientFundsCannotBeSubmitted() = runTest(dispatcher) {
        val vm = viewModel()
        goLive()
        vm.onAction(TradeAction.Open(TradeSide.BUY))
        vm.type("10001")
        runCurrent()
        assertFalse(vm.state.value.canSubmit)
        assertTrue(vm.state.value.validationMessage != null)
    }

    @Test
    fun formSurvivesRecreationFromSavedState() = runTest(dispatcher) {
        val saved = SavedStateHandle()
        val first = viewModel(saved)
        goLive()
        first.onAction(TradeAction.Open(TradeSide.SELL))
        first.type("0.5")
        runCurrent()

        val second = viewModel(saved)
        advanceUntilIdleBounded()
        assertTrue(second.state.value.isOpen)
        assertEquals(TradeSide.SELL, second.state.value.side)
        assertEquals("0.5", second.state.value.input)
    }

    /** The heartbeat never goes idle, so advance a fixed window instead of advanceUntilIdle. */
    private fun TestScope.advanceUntilIdleBounded() {
        advanceTimeBy(500)
        runCurrent()
    }
}

private class FakeMarket : MarketRepository {
    private val generation = 1L
    override val latestQuote = MutableStateFlow<Quote?>(null)
    override val connection: StateFlow<ConnectionStatus> = MutableStateFlow(
        ConnectionStatus(ConnectionState.LIVE, MarketDataSource.BINANCE, null, 0, "test", generation = generation),
    )

    fun tick(price: String, now: Long) {
        latestQuote.value = Quote(BigDecimal.parseString(price), now, MarketDataSource.BINANCE, receivedAtElapsedMillis = now, connectionGeneration = generation)
    }

    override fun candles(interval: CandleInterval): Flow<CandleSeriesState> = flowOf(CandleSeriesState.Loading)
    override fun dailyStats(): Flow<MarketStats?> = flowOf(null)
    override fun refreshCandles(interval: CandleInterval) = Unit
    override suspend fun reconnect() = Unit
}

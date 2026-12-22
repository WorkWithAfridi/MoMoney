package com.workwithafridi.momoney.core.di

import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.mock.DemoFixtures
import com.workwithafridi.momoney.data.mock.MarketSimulationControls
import com.workwithafridi.momoney.data.mock.MockMarketRepository
import com.workwithafridi.momoney.data.mock.MockPreferencesRepository
import com.workwithafridi.momoney.data.mock.MockSessionRepository
import com.workwithafridi.momoney.data.mock.MockTradingRepository
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.repository.PreferencesRepository
import com.workwithafridi.momoney.domain.repository.SessionRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.usecase.ExecuteTradeUseCase
import com.workwithafridi.momoney.domain.usecase.ObserveMarketStatusUseCase
import com.workwithafridi.momoney.domain.usecase.ObservePortfolioUseCase
import com.workwithafridi.momoney.domain.usecase.ResetAccountUseCase
import kotlinx.coroutines.CoroutineScope

/**
 * Composition root. Phase 1 wires in-memory mock repositories; the next phase swaps these
 * constructors for Binance/Room/DataStore implementations without touching screens or ViewModels.
 */
class AppContainer(applicationScope: CoroutineScope) {
    val time: TimeProvider = TimeProvider.System
    val freshnessPolicy = PriceFreshnessPolicy()

    private val mockMarket = MockMarketRepository(applicationScope, time)
    private val mockTrading = MockTradingRepository(time)

    val marketRepository: MarketRepository = mockMarket
    val tradingRepository: TradingRepository = mockTrading
    val sessionRepository: SessionRepository = MockSessionRepository(time)
    val preferencesRepository: PreferencesRepository = MockPreferencesRepository()

    val observeMarketStatus = ObserveMarketStatusUseCase(marketRepository, time, freshnessPolicy)
    val observePortfolio = ObservePortfolioUseCase(tradingRepository, observeMarketStatus)
    val executeTrade = ExecuteTradeUseCase(marketRepository, tradingRepository, time, freshnessPolicy)
    val resetAccount = ResetAccountUseCase(tradingRepository)

    /** Demo-only tooling surfaced in Diagnostics. Absent (null) in production wiring. */
    val demoTools: DemoTools? = object : DemoTools {
        override val simulation: MarketSimulationControls = mockMarket
        override suspend fun loadSamplePortfolio() = mockTrading.loadScenario(DemoFixtures.populatedAccount(time.nowMillis()))
    }
}

interface DemoTools {
    val simulation: MarketSimulationControls
    suspend fun loadSamplePortfolio()
}

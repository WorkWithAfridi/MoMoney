package com.workwithafridi.momoney.core.di

import android.content.Context
import com.workwithafridi.momoney.BuildConfig
import com.workwithafridi.momoney.core.network.createHttpClient
import com.workwithafridi.momoney.core.platform.AndroidNetworkMonitor
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.market.local.InMemoryCandleCache
import com.workwithafridi.momoney.data.market.remote.BinanceRestApi
import com.workwithafridi.momoney.data.market.remote.KtorMarketStreamTransport
import com.workwithafridi.momoney.data.market.repository.BinanceMarketRepository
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
 * Composition root: the only place implementations are named. Production wiring uses real
 * Binance market data. The simulated feed exists only when a debug build is assembled with
 * `-Pmomoney.demoData=true` (BuildConfig.DEMO_DATA is hard-wired to false in release).
 */
class AppContainer(context: Context, applicationScope: CoroutineScope) {
    val time: TimeProvider = TimeProvider.System
    val freshnessPolicy = PriceFreshnessPolicy()
    val isDemoData: Boolean = BuildConfig.DEMO_DATA

    private val httpClient by lazy { createHttpClient() }
    private val binanceMarket: BinanceMarketRepository? = if (isDemoData) null else BinanceMarketRepository(
        scope = applicationScope,
        rest = BinanceRestApi(httpClient, time),
        transport = KtorMarketStreamTransport(httpClient),
        cache = InMemoryCandleCache(),
        time = time,
        network = AndroidNetworkMonitor(context.applicationContext),
    )
    private val mockMarket: MockMarketRepository? = if (isDemoData) MockMarketRepository(applicationScope, time) else null
    private val mockTrading = MockTradingRepository(time)

    val marketRepository: MarketRepository = binanceMarket ?: mockMarket!!
    val tradingRepository: TradingRepository = mockTrading
    val sessionRepository: SessionRepository = MockSessionRepository(time)
    val preferencesRepository: PreferencesRepository = MockPreferencesRepository()

    val observeMarketStatus = ObserveMarketStatusUseCase(marketRepository, time, freshnessPolicy)
    val observePortfolio = ObservePortfolioUseCase(tradingRepository, observeMarketStatus)
    val executeTrade = ExecuteTradeUseCase(marketRepository, tradingRepository, time, freshnessPolicy)
    val resetAccount = ResetAccountUseCase(tradingRepository)

    /** Demo-only tooling surfaced in Diagnostics. Null in production wiring. */
    val demoTools: DemoTools? = mockMarket?.let { market ->
        object : DemoTools {
            override val simulation: MarketSimulationControls = market
            override suspend fun loadSamplePortfolio() = mockTrading.loadScenario(DemoFixtures.populatedAccount(time.nowMillis()))
        }
    }

    /** Process lifecycle hook: market networking pauses in the background. */
    fun onForegroundChanged(isForeground: Boolean) {
        binanceMarket?.setForeground(isForeground)
    }
}

interface DemoTools {
    val simulation: MarketSimulationControls
    suspend fun loadSamplePortfolio()
}

package com.workwithafridi.momoney.core.di

import android.content.Context
import com.workwithafridi.momoney.BuildConfig
import com.workwithafridi.momoney.core.database.androidDataStorePath
import com.workwithafridi.momoney.core.database.androidDatabaseBuilder
import com.workwithafridi.momoney.core.database.buildMoMoneyDatabase
import com.workwithafridi.momoney.core.network.createHttpClient
import com.workwithafridi.momoney.core.platform.AndroidNetworkMonitor
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.market.local.RoomCandleCache
import com.workwithafridi.momoney.data.market.remote.BinanceRestApi
import com.workwithafridi.momoney.data.market.remote.KtorMarketStreamTransport
import com.workwithafridi.momoney.data.market.repository.BinanceMarketRepository
import com.workwithafridi.momoney.data.mock.DemoFixtures
import com.workwithafridi.momoney.data.mock.MarketSimulationControls
import com.workwithafridi.momoney.data.mock.MockMarketRepository
import com.workwithafridi.momoney.data.mock.MockPreferencesRepository
import com.workwithafridi.momoney.data.mock.MockSessionRepository
import com.workwithafridi.momoney.data.mock.MockTradingRepository
import com.workwithafridi.momoney.data.preferences.DataStorePreferencesRepository
import com.workwithafridi.momoney.data.preferences.createAppDataStore
import com.workwithafridi.momoney.data.session.DataStoreSessionRepository
import com.workwithafridi.momoney.data.trading.repository.RoomTradingRepository
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.repository.PreferencesRepository
import com.workwithafridi.momoney.domain.repository.SessionRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.usecase.ExecuteTradeUseCase
import com.workwithafridi.momoney.domain.usecase.ObserveMarketStatusUseCase
import com.workwithafridi.momoney.domain.usecase.ObservePortfolioUseCase
import com.workwithafridi.momoney.domain.usecase.RecordValuationCheckpointsUseCase
import com.workwithafridi.momoney.domain.usecase.ResetAccountUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Composition root: the only place implementations are named.
 *
 * Production wiring: Binance market data, Room wallet/ledger/candle cache and DataStore
 * session/preferences. The simulated feed (with in-memory trading and demo tools) exists only
 * when a debug build is assembled with `-Pmomoney.demoData=true`; BuildConfig.DEMO_DATA is
 * hard-wired to false in release builds.
 */
class AppContainer(context: Context, applicationScope: CoroutineScope) {
    val time: TimeProvider = TimeProvider.System
    val freshnessPolicy = PriceFreshnessPolicy()
    val isDemoData: Boolean = BuildConfig.DEMO_DATA

    private val httpClient by lazy { createHttpClient() }

    /** One database and one DataStore per process. */
    private val database = androidDatabaseBuilder(context).buildMoMoneyDatabase()
    private val dataStore = createAppDataStore(androidDataStorePath(context))

    val marketRepository: MarketRepository = if (isDemoData) {
        MockMarketRepository(applicationScope, time)
    } else {
        BinanceMarketRepository(
            scope = applicationScope,
            rest = BinanceRestApi(httpClient, time),
            transport = KtorMarketStreamTransport(httpClient),
            cache = RoomCandleCache(database.candleDao(), time),
            time = time,
            network = AndroidNetworkMonitor(context.applicationContext),
        )
    }
    private val binanceMarket: BinanceMarketRepository? = marketRepository as? BinanceMarketRepository
    private val mockMarket: MockMarketRepository? = marketRepository as? MockMarketRepository
    private val mockTrading: MockTradingRepository? = if (isDemoData) MockTradingRepository(time) else null

    val tradingRepository: TradingRepository = mockTrading ?: RoomTradingRepository(database, applicationScope, time)
    val sessionRepository: SessionRepository =
        if (isDemoData) MockSessionRepository(time) else DataStoreSessionRepository(dataStore, time, applicationScope)
    val preferencesRepository: PreferencesRepository =
        if (isDemoData) MockPreferencesRepository() else DataStorePreferencesRepository(dataStore, applicationScope)

    val observeMarketStatus = ObserveMarketStatusUseCase(marketRepository, time, freshnessPolicy)
    val observePortfolio = ObservePortfolioUseCase(tradingRepository, observeMarketStatus)
    val executeTrade = ExecuteTradeUseCase(marketRepository, tradingRepository, time, freshnessPolicy)
    val resetAccount = ResetAccountUseCase(tradingRepository)

    init {
        applicationScope.launch { RecordValuationCheckpointsUseCase(marketRepository, tradingRepository, time, freshnessPolicy)() }
    }

    /** True once every persisted source the first screen depends on has been read. */
    val isRestored: Boolean
        get() = sessionRepository.session.value.isLoaded &&
            preferencesRepository.preferences.value.isLoaded &&
            tradingRepository.account.value.isLoaded

    /** Demo-only tooling surfaced in Diagnostics. Null in production wiring. */
    val demoTools: DemoTools? = if (mockMarket != null && mockTrading != null) {
        object : DemoTools {
            override val simulation: MarketSimulationControls = mockMarket
            override suspend fun loadSamplePortfolio() = mockTrading.loadScenario(DemoFixtures.populatedAccount(time.nowMillis()))
        }
    } else null

    /** Process lifecycle hook: market networking pauses in the background. */
    fun onForegroundChanged(isForeground: Boolean) {
        binanceMarket?.setForeground(isForeground)
    }
}

interface DemoTools {
    val simulation: MarketSimulationControls
    suspend fun loadSamplePortfolio()
}

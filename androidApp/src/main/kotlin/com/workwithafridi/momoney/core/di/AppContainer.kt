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
 * [create] builds the production graph — Binance market data, Room wallet/ledger/candle cache
 * and DataStore session/preferences — or, only when a debug build is assembled with
 * `-Pmomoney.demoData=true`, the simulated feed with in-memory repositories and demo tools.
 * BuildConfig.DEMO_DATA is hard-wired to false in release builds. The primary constructor takes
 * the repositories so instrumented tests can supply a deterministic market.
 */
class AppContainer(
    val time: TimeProvider,
    val marketRepository: MarketRepository,
    val tradingRepository: TradingRepository,
    val sessionRepository: SessionRepository,
    val preferencesRepository: PreferencesRepository,
    applicationScope: CoroutineScope,
    val isDemoData: Boolean = false,
    /** Demo-only tooling surfaced in Diagnostics. Null in production wiring. */
    val demoTools: DemoTools? = null,
    private val foregroundListener: (Boolean) -> Unit = {},
) {
    val freshnessPolicy = PriceFreshnessPolicy()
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

    /** Process lifecycle hook: market networking pauses in the background. */
    fun onForegroundChanged(isForeground: Boolean) = foregroundListener(isForeground)

    companion object {
        fun create(context: Context, applicationScope: CoroutineScope): AppContainer =
            if (BuildConfig.DEMO_DATA) demo(applicationScope) else production(context.applicationContext, applicationScope)

        private fun production(context: Context, scope: CoroutineScope): AppContainer {
            val time = TimeProvider.System
            // One database, one DataStore and one HTTP client per process.
            val database = androidDatabaseBuilder(context).buildMoMoneyDatabase()
            val dataStore = createAppDataStore(androidDataStorePath(context))
            val httpClient = createHttpClient()
            val market = BinanceMarketRepository(
                scope = scope,
                rest = BinanceRestApi(httpClient, time),
                transport = KtorMarketStreamTransport(httpClient),
                cache = RoomCandleCache(database.candleDao(), time),
                time = time,
                network = AndroidNetworkMonitor(context),
            )
            return AppContainer(
                time = time,
                marketRepository = market,
                tradingRepository = RoomTradingRepository(database, scope, time),
                sessionRepository = DataStoreSessionRepository(dataStore, time, scope),
                preferencesRepository = DataStorePreferencesRepository(dataStore, scope),
                applicationScope = scope,
                foregroundListener = market::setForeground,
            )
        }

        private fun demo(scope: CoroutineScope): AppContainer {
            val time = TimeProvider.System
            val market = MockMarketRepository(scope, time)
            val trading = MockTradingRepository(time)
            return AppContainer(
                time = time,
                marketRepository = market,
                tradingRepository = trading,
                sessionRepository = MockSessionRepository(time),
                preferencesRepository = MockPreferencesRepository(),
                applicationScope = scope,
                isDemoData = true,
                demoTools = object : DemoTools {
                    override val simulation: MarketSimulationControls = market
                    override suspend fun loadSamplePortfolio() = trading.loadScenario(DemoFixtures.populatedAccount(time.nowMillis()))
                },
            )
        }
    }
}

interface DemoTools {
    val simulation: MarketSimulationControls
    suspend fun loadSamplePortfolio()
}

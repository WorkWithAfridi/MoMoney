package com.workwithafridi.momoney.support

import android.content.Context
import androidx.room.Room
import com.workwithafridi.momoney.core.database.MoMoneyDatabase
import com.workwithafridi.momoney.core.database.buildMoMoneyDatabase
import com.workwithafridi.momoney.core.di.AppContainer
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.preferences.DataStorePreferencesRepository
import com.workwithafridi.momoney.data.preferences.createAppDataStore
import com.workwithafridi.momoney.data.session.DataStoreSessionRepository
import com.workwithafridi.momoney.data.trading.repository.RoomTradingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.File

/**
 * A full production graph — Room trading repository, DataStore session and preferences, real use
 * cases — on a fresh in-memory database and a unique DataStore file, with [FakeMarketRepository]
 * in place of the network.
 */
class TestGraph private constructor(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val time = TimeProvider.System
    private val dataStoreFile = File(context.cacheDir, "test-${System.nanoTime()}.preferences_pb")
    val database: MoMoneyDatabase = Room.inMemoryDatabaseBuilder<MoMoneyDatabase>(context).buildMoMoneyDatabase()
    private val dataStore = createAppDataStore(dataStoreFile.absolutePath, scope)
    val market = FakeMarketRepository(scope, time)
    val trading = RoomTradingRepository(database, scope, time)
    val session = DataStoreSessionRepository(dataStore, time, scope)
    val preferences = DataStorePreferencesRepository(dataStore, scope)
    val container = AppContainer(time, market, trading, session, preferences, scope)

    private fun close() {
        scope.cancel()
        database.close()
        dataStoreFile.delete()
    }

    companion object {
        @Volatile
        var installed: TestGraph? = null
            private set

        fun install(context: Context): TestGraph = TestGraph(context).also { installed = it }

        fun uninstall() {
            installed?.close()
            installed = null
        }
    }
}

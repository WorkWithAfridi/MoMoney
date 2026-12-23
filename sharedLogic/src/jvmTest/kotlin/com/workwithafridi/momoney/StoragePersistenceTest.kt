package com.workwithafridi.momoney

import com.workwithafridi.momoney.data.market.local.RoomCandleCache
import com.workwithafridi.momoney.data.preferences.DataStorePreferencesRepository
import com.workwithafridi.momoney.data.preferences.createAppDataStore
import com.workwithafridi.momoney.data.session.DataStoreSessionRepository
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.ThemePreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoragePersistenceTest {
    private val time = MutableTime(1_797_931_800_000L)

    @Test
    fun sessionAndPreferencesSurviveRestartAndSignOutKeepsHistory() = runBlocking<Unit> {
        val dir = Files.createTempDirectory("momoney-ds").toFile()
        val path = File(dir, "prefs.preferences_pb").absolutePath
        try {
            val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val store1 = createAppDataStore(path, scope1)
            val session1 = DataStoreSessionRepository(store1, time, scope1)
            val prefs1 = DataStorePreferencesRepository(store1, scope1)
            withTimeout(5_000) { session1.session.first { it.isLoaded } }
            assertFalse(session1.session.value.onboardingCompleted)

            session1.signInWithDemoAccount()
            prefs1.setTheme(ThemePreference.DARK)
            prefs1.setDefaultInterval(CandleInterval.FIFTEEN_MINUTES)
            prefs1.setHapticsEnabled(false)
            prefs1.setConfirmTrades(false)
            withTimeout(5_000) { session1.session.first { it.isSignedIn } }
            scope1.coroutineContext.job.cancelAndJoin() // simulate process death

            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val store2 = createAppDataStore(path, scope2)
            val session2 = DataStoreSessionRepository(store2, time, scope2)
            val prefs2 = DataStorePreferencesRepository(store2, scope2)
            val restored = withTimeout(5_000) { session2.session.first { it.isLoaded } }
            assertTrue(restored.isSignedIn && restored.onboardingCompleted)
            assertEquals(time.now, restored.accountCreatedAtMillis)
            val p = withTimeout(5_000) { prefs2.preferences.first { it.isLoaded } }
            assertEquals(ThemePreference.DARK, p.theme)
            assertEquals(CandleInterval.FIFTEEN_MINUTES, p.defaultInterval)
            assertFalse(p.hapticsEnabled)
            assertFalse(p.confirmTrades)

            session2.signOut()
            val out = withTimeout(5_000) { session2.session.first { !it.isSignedIn } }
            assertTrue(out.onboardingCompleted, "sign-out keeps onboarding")
            assertEquals(time.now, out.accountCreatedAtMillis, "sign-out keeps the local account")
            scope2.coroutineContext.job.cancelAndJoin()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun candleCacheRoundTripsExactlyAndPrunes() = runBlocking<Unit> {
        val temp = TempDatabase()
        val db = temp.open()
        try {
            val cache = RoomCandleCache(db.candleDao(), time, retention = 3)
            val candles = (0 until 5).map { candle(it * 60_000L, "47148.03000001", "10.10517", closed = it < 4) }
            cache.save(CandleInterval.ONE_MINUTE, candles)
            val loaded = cache.load(CandleInterval.ONE_MINUTE, 10)
            assertEquals(listOf(120_000L, 180_000L, 240_000L), loaded.map { it.openTimeMillis })
            assertDecimalEquals("47148.03000001", loaded.last().close)
            assertFalse(loaded.last().isClosed)
            cache.save(CandleInterval.ONE_MINUTE, listOf(candles.last().copy(isClosed = true)))
            assertTrue(cache.load(CandleInterval.ONE_MINUTE, 10).last().isClosed)
            assertTrue(cache.load(CandleInterval.ONE_HOUR, 10).isEmpty())
        } finally {
            db.close()
            temp.dir.deleteRecursively()
        }
    }
}

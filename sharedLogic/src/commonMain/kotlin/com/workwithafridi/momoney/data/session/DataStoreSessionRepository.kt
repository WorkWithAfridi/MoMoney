package com.workwithafridi.momoney.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.domain.model.SessionState
import com.workwithafridi.momoney.domain.repository.SessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Persistent local demo session: no credentials and no backend. Signing out clears only the
 * session flag; the wallet and ledger live in the database and are untouched.
 */
class DataStoreSessionRepository(
    private val store: DataStore<Preferences>,
    private val time: TimeProvider,
    scope: CoroutineScope,
) : SessionRepository {

    override val session: StateFlow<SessionState> = store.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            SessionState(
                isLoaded = true,
                onboardingCompleted = p[ONBOARDED] ?: false,
                isSignedIn = p[SIGNED_IN] ?: false,
                displayName = DEMO_DISPLAY_NAME,
                accountCreatedAtMillis = p[CREATED_AT],
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, SessionState(false, false, false, DEMO_DISPLAY_NAME, null))

    override suspend fun completeOnboarding() { store.edit { it[ONBOARDED] = true } }

    override suspend fun signInWithDemoAccount() {
        store.edit {
            it[ONBOARDED] = true
            it[SIGNED_IN] = true
            if (it[CREATED_AT] == null) it[CREATED_AT] = time.nowMillis()
        }
    }

    override suspend fun signOut() { store.edit { it[SIGNED_IN] = false } }

    companion object {
        const val DEMO_DISPLAY_NAME = "Demo Trader"
        private val ONBOARDED = booleanPreferencesKey("session.onboardingCompleted")
        private val SIGNED_IN = booleanPreferencesKey("session.signedIn")
        private val CREATED_AT = longPreferencesKey("session.createdAt")
    }
}

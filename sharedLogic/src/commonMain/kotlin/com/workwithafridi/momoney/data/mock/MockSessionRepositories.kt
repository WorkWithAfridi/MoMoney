package com.workwithafridi.momoney.data.mock

import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.SessionState
import com.workwithafridi.momoney.domain.model.ThemePreference
import com.workwithafridi.momoney.domain.model.UserPreferences
import com.workwithafridi.momoney.domain.repository.PreferencesRepository
import com.workwithafridi.momoney.domain.repository.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** In-memory local demo session. No credentials, no backend. */
class MockSessionRepository(
    private val time: TimeProvider,
    initial: SessionState = SessionState(
        isLoaded = true,
        onboardingCompleted = false,
        isSignedIn = false,
        displayName = DEMO_DISPLAY_NAME,
        accountCreatedAtMillis = null,
    ),
) : SessionRepository {
    private val _session = MutableStateFlow(initial)
    override val session: StateFlow<SessionState> = _session.asStateFlow()

    override suspend fun completeOnboarding() = _session.update { it.copy(onboardingCompleted = true) }

    override suspend fun signInWithDemoAccount() = _session.update {
        it.copy(
            isSignedIn = true,
            onboardingCompleted = true,
            accountCreatedAtMillis = it.accountCreatedAtMillis ?: time.nowMillis(),
        )
    }

    /** Signing out keeps wallet data, mirroring the production behaviour. */
    override suspend fun signOut() = _session.update { it.copy(isSignedIn = false) }

    companion object {
        const val DEMO_DISPLAY_NAME = "Demo Trader"
    }
}

class MockPreferencesRepository(initial: UserPreferences = UserPreferences()) : PreferencesRepository {
    private val _preferences = MutableStateFlow(initial)
    override val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    override suspend fun setTheme(theme: ThemePreference) = _preferences.update { it.copy(theme = theme) }
    override suspend fun setDefaultInterval(interval: CandleInterval) = _preferences.update { it.copy(defaultInterval = interval) }
    override suspend fun setHapticsEnabled(enabled: Boolean) = _preferences.update { it.copy(hapticsEnabled = enabled) }
    override suspend fun setConfirmTrades(enabled: Boolean) = _preferences.update { it.copy(confirmTrades = enabled) }
}

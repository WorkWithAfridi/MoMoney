package com.workwithafridi.momoney.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.ThemePreference
import com.workwithafridi.momoney.domain.model.UserPreferences
import com.workwithafridi.momoney.domain.repository.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Persistent user preferences. Unknown stored values fall back to defaults. */
class DataStorePreferencesRepository(
    private val store: DataStore<Preferences>,
    scope: CoroutineScope,
) : PreferencesRepository {

    override val preferences: StateFlow<UserPreferences> = store.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            val defaults = UserPreferences()
            UserPreferences(
                theme = p[THEME]?.let { v -> ThemePreference.entries.firstOrNull { it.name == v } } ?: defaults.theme,
                defaultInterval = p[INTERVAL]?.let(CandleInterval::fromLabel) ?: defaults.defaultInterval,
                hapticsEnabled = p[HAPTICS] ?: defaults.hapticsEnabled,
                confirmTrades = p[CONFIRM] ?: defaults.confirmTrades,
                isLoaded = true,
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, UserPreferences(isLoaded = false))

    override suspend fun setTheme(theme: ThemePreference) { store.edit { it[THEME] = theme.name } }
    override suspend fun setDefaultInterval(interval: CandleInterval) { store.edit { it[INTERVAL] = interval.label } }
    override suspend fun setHapticsEnabled(enabled: Boolean) { store.edit { it[HAPTICS] = enabled } }
    override suspend fun setConfirmTrades(enabled: Boolean) { store.edit { it[CONFIRM] = enabled } }

    private companion object {
        val THEME = stringPreferencesKey("pref.theme")
        val INTERVAL = stringPreferencesKey("pref.defaultInterval")
        val HAPTICS = booleanPreferencesKey("pref.haptics")
        val CONFIRM = booleanPreferencesKey("pref.confirmTrades")
    }
}

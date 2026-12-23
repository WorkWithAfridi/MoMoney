package com.workwithafridi.momoney

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.workwithafridi.momoney.core.designsystem.theme.MoMoneyTheme
import com.workwithafridi.momoney.core.designsystem.theme.isDark
import com.workwithafridi.momoney.core.di.LocalAppContainer
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.core.navigation.MoMoneyApp
import com.workwithafridi.momoney.core.ui.LocalHapticsEnabled
import com.workwithafridi.momoney.domain.model.UserPreferences
import com.workwithafridi.momoney.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val container = (application as MoMoneyApplication).container
        // Keep the system splash until session, preferences and wallet are read from disk, so
        // the first frame never shows a default theme or placeholder balance.
        splash.setKeepOnScreenCondition { !container.isRestored }

        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                val rootViewModel = appViewModel { c, _ -> RootViewModel(c.preferencesRepository) }
                val preferences by rootViewModel.preferences.collectAsStateWithLifecycle()
                val darkTheme = preferences.theme.isDark()

                DisposableEffect(darkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                        navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    )
                    onDispose {}
                }

                CompositionLocalProvider(LocalHapticsEnabled provides preferences.hapticsEnabled) {
                    MoMoneyTheme(darkTheme = darkTheme) {
                        MoMoneyApp()
                    }
                }
            }
        }
    }
}

/** App-level state: appearance and haptics preferences. */
class RootViewModel(preferencesRepository: PreferencesRepository) : ViewModel() {
    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, preferencesRepository.preferences.value)
}

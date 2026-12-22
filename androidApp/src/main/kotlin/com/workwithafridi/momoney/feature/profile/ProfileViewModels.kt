package com.workwithafridi.momoney.feature.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workwithafridi.momoney.core.di.DemoTools
import com.workwithafridi.momoney.core.format.MoneyFormat
import com.workwithafridi.momoney.core.ui.ConnectionUi
import com.workwithafridi.momoney.core.ui.DateFormats
import com.workwithafridi.momoney.core.ui.toConnectionUi
import com.workwithafridi.momoney.data.mock.DemoMarketScenario
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.model.ThemePreference
import com.workwithafridi.momoney.domain.model.UserPreferences
import com.workwithafridi.momoney.domain.repository.MarketRepository
import com.workwithafridi.momoney.domain.repository.PreferencesRepository
import com.workwithafridi.momoney.domain.repository.SessionRepository
import com.workwithafridi.momoney.domain.trading.PriceFreshnessPolicy
import com.workwithafridi.momoney.domain.usecase.ObserveMarketStatusUseCase
import com.workwithafridi.momoney.domain.usecase.ObservePortfolioUseCase
import com.workwithafridi.momoney.domain.usecase.ResetAccountUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ---------- Profile ----------

@Immutable
data class ProfileUiState(
    val displayName: String = "",
    val initials: String = "",
    val memberSince: String = "",
    val portfolioValue: String = "—",
    val tradeCount: Int = 0,
    val themeLabel: String = "",
    val connection: ConnectionUi? = null,
    val dialog: ProfileDialog? = null,
)

enum class ProfileDialog { SignOut, Reset }

sealed interface ProfileAction {
    data class ShowDialog(val dialog: ProfileDialog?) : ProfileAction
    data object ConfirmSignOut : ProfileAction
    data object ConfirmReset : ProfileAction
}

sealed interface ProfileEvent {
    data object SignedOut : ProfileEvent
    data object AccountReset : ProfileEvent
}

class ProfileViewModel(
    private val session: SessionRepository,
    preferences: PreferencesRepository,
    observePortfolio: ObservePortfolioUseCase,
    observeMarketStatus: ObserveMarketStatusUseCase,
    private val resetAccount: ResetAccountUseCase,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val _events = Channel<ProfileEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private val dialog = savedState.getStateFlow<String?>(KEY_DIALOG, null)

    val state: StateFlow<ProfileUiState> = combine(
        session.session,
        preferences.preferences,
        observePortfolio(),
        observeMarketStatus(),
        dialog,
    ) { s, prefs, portfolio, status, d ->
        ProfileUiState(
            displayName = s.displayName,
            initials = s.displayName.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString(""),
            memberSince = s.accountCreatedAtMillis?.let { "Local demo account since ${DateFormats.monthYear(it)}" } ?: "Local demo account",
            portfolioValue = portfolio.totalValue?.let { MoneyFormat.usd(it) } ?: "—",
            tradeCount = portfolio.tradeCount,
            themeLabel = prefs.theme.label(),
            connection = status.toConnectionUi(),
            dialog = d?.let(ProfileDialog::valueOf),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun onAction(action: ProfileAction) {
        when (action) {
            is ProfileAction.ShowDialog -> savedState[KEY_DIALOG] = action.dialog?.name
            ProfileAction.ConfirmSignOut -> viewModelScope.launch {
                savedState[KEY_DIALOG] = null
                session.signOut()
                _events.send(ProfileEvent.SignedOut)
            }
            ProfileAction.ConfirmReset -> viewModelScope.launch {
                savedState[KEY_DIALOG] = null
                resetAccount()
                _events.send(ProfileEvent.AccountReset)
            }
        }
    }

    companion object {
        private const val KEY_DIALOG = "profile.dialog"
    }
}

fun ThemePreference.label(): String = when (this) {
    ThemePreference.SYSTEM -> "System default"
    ThemePreference.LIGHT -> "Light"
    ThemePreference.DARK -> "Dark"
}

// ---------- Settings ----------

sealed interface SettingsAction {
    data class SetTheme(val theme: ThemePreference) : SettingsAction
    data class SetInterval(val interval: CandleInterval) : SettingsAction
    data class SetHaptics(val enabled: Boolean) : SettingsAction
    data class SetConfirmTrades(val enabled: Boolean) : SettingsAction
}

class SettingsViewModel(private val preferences: PreferencesRepository) : ViewModel() {
    val state: StateFlow<UserPreferences> = preferences.preferences

    fun onAction(action: SettingsAction) {
        viewModelScope.launch {
            when (action) {
                is SettingsAction.SetTheme -> preferences.setTheme(action.theme)
                is SettingsAction.SetInterval -> preferences.setDefaultInterval(action.interval)
                is SettingsAction.SetHaptics -> preferences.setHapticsEnabled(action.enabled)
                is SettingsAction.SetConfirmTrades -> preferences.setConfirmTrades(action.enabled)
            }
        }
    }
}

// ---------- Diagnostics ----------

@Immutable
data class DiagnosticsUiState(
    val connection: ConnectionUi? = null,
    val rows: List<Pair<String, String>> = emptyList(),
    val freshnessOk: Boolean = false,
    val canReconnect: Boolean = false,
    val isReconnecting: Boolean = false,
    val hasDemoTools: Boolean = false,
    val scenario: DemoMarketScenario = DemoMarketScenario.LIVE,
)

sealed interface DiagnosticsAction {
    data object Reconnect : DiagnosticsAction
    data class SetScenario(val scenario: DemoMarketScenario) : DiagnosticsAction
    data object LoadSamplePortfolio : DiagnosticsAction
}

class DiagnosticsViewModel(
    private val market: MarketRepository,
    observeMarketStatus: ObserveMarketStatusUseCase,
    private val freshnessPolicy: PriceFreshnessPolicy,
    private val demoTools: DemoTools?,
) : ViewModel() {
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val state: StateFlow<DiagnosticsUiState> = combine(
        observeMarketStatus(),
        demoTools?.simulation?.scenario ?: flowOf(DemoMarketScenario.LIVE),
    ) { status, scenario ->
        val c = status.connection
        val age = when (val f = status.freshness) {
            is PriceFreshness.Fresh -> DateFormats.age(f.ageMillis)
            is PriceFreshness.Stale -> DateFormats.age(f.ageMillis)
            PriceFreshness.Unavailable -> "No price received"
        }
        DiagnosticsUiState(
            connection = status.toConnectionUi(),
            rows = listOf(
                "Data source" to c.source.displayName,
                "Endpoint" to c.endpoint,
                "Stream state" to c.state.name.lowercase().replaceFirstChar { it.uppercase() },
                "Last message" to (c.lastMessageAtMillis?.let { DateFormats.timeWithSeconds(it) } ?: "—"),
                "Last tick age" to age,
                "Freshness limit" to "${freshnessPolicy.maxAgeMillis / 1000}s for trading",
                "Reconnect attempts" to c.reconnectAttempts.toString(),
                "Last price" to (status.quote?.let { MoneyFormat.usd(it.price) } ?: "—"),
            ) + listOfNotNull(c.detail?.let { "Detail" to it }),
            freshnessOk = status.freshness is PriceFreshness.Fresh,
            canReconnect = c.state != ConnectionState.RECONNECTING && c.state != ConnectionState.CONNECTING,
            isReconnecting = c.state == ConnectionState.RECONNECTING,
            hasDemoTools = demoTools != null,
            scenario = scenario,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiagnosticsUiState(hasDemoTools = demoTools != null))

    fun onAction(action: DiagnosticsAction) {
        when (action) {
            DiagnosticsAction.Reconnect -> viewModelScope.launch { market.reconnect() }
            is DiagnosticsAction.SetScenario -> demoTools?.simulation?.setScenario(action.scenario)
            DiagnosticsAction.LoadSamplePortfolio -> viewModelScope.launch {
                demoTools?.loadSamplePortfolio()
                _messages.send("Sample portfolio loaded")
            }
        }
    }
}

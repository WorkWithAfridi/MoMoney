package com.workwithafridi.momoney.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workwithafridi.momoney.BuildConfig
import com.workwithafridi.momoney.core.designsystem.component.BrandMark
import com.workwithafridi.momoney.core.designsystem.component.ConnectionIndicator
import com.workwithafridi.momoney.core.designsystem.component.KeyValueRow
import com.workwithafridi.momoney.core.designsystem.component.MoCard
import com.workwithafridi.momoney.core.designsystem.component.MoDetailAppBar
import com.workwithafridi.momoney.core.designsystem.component.MoPrimaryButton
import com.workwithafridi.momoney.core.designsystem.component.MoSecondaryButton
import com.workwithafridi.momoney.core.designsystem.component.MoTag
import com.workwithafridi.momoney.core.designsystem.component.RadioOptionRow
import com.workwithafridi.momoney.core.designsystem.component.SegmentedSelector
import com.workwithafridi.momoney.core.designsystem.component.SettingsGroup
import com.workwithafridi.momoney.core.designsystem.component.SettingsSwitchRow
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.LocalAppContainer
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.core.ui.LocalSnackbarHostState
import com.workwithafridi.momoney.data.mock.DemoMarketScenario
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.ThemePreference

@Composable
private fun DetailScaffold(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(containerColor = MoTheme.colors.background, topBar = { MoDetailAppBar(title, onBack) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen)
                    .padding(top = Spacing.sm, bottom = Spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) { content() }
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { c, _ -> SettingsViewModel(c.preferencesRepository) }
    val prefs by viewModel.state.collectAsStateWithLifecycle()
    DetailScaffold("Settings", onBack) {
        SettingsGroup("Appearance") {
            Column(Modifier.selectableGroup()) {
                ThemePreference.entries.forEach { theme ->
                    RadioOptionRow(
                        title = theme.label(),
                        subtitle = when (theme) {
                            ThemePreference.SYSTEM -> "Match your device setting"
                            ThemePreference.LIGHT -> "Warm stone canvas with white cards"
                            ThemePreference.DARK -> "Warm graphite, easy on the eyes at night"
                        },
                        selected = prefs.theme == theme,
                        onSelect = { viewModel.onAction(SettingsAction.SetTheme(theme)) },
                    )
                }
            }
        }
        SettingsGroup("Chart") {
            Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
                Text("Default timeframe", style = MoTheme.type.bodyLarge, color = MoTheme.colors.textPrimary)
                Text("Used when the Market screen opens", style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
                Spacer(Modifier.height(Spacing.md))
                SegmentedSelector(
                    options = CandleInterval.entries,
                    selected = prefs.defaultInterval,
                    onSelect = { viewModel.onAction(SettingsAction.SetInterval(it)) },
                    label = { it.label },
                    fillWidth = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SettingsGroup("Trading") {
            SettingsSwitchRow(
                "Confirm before trading",
                checked = prefs.confirmTrades,
                onCheckedChange = { viewModel.onAction(SettingsAction.SetConfirmTrades(it)) },
                icon = Icons.Rounded.TaskAlt,
                subtitle = "Show a review step before each order",
            )
            SettingsSwitchRow(
                "Haptic feedback",
                checked = prefs.hapticsEnabled,
                onCheckedChange = { viewModel.onAction(SettingsAction.SetHaptics(it)) },
                icon = Icons.Rounded.Vibration,
                subtitle = "Subtle vibrations for keypad and order results",
            )
        }
        Text(
            if (LocalAppContainer.current.isDemoData) "Demo build: preferences are kept in memory for this session."
            else "Preferences are saved on this device.",
            style = MoTheme.type.bodySmall,
            color = MoTheme.colors.textTertiary,
        )
    }
}

@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { c, _ -> DiagnosticsViewModel(c.marketRepository, c.observeMarketStatus, c.freshnessPolicy, c.demoTools) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHostState.current
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    DetailScaffold("Connection diagnostics", onBack) {
        MoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Market stream", style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                state.connection?.let { ConnectionIndicator(it.label, it.tone, it.pulsing) }
            }
            Spacer(Modifier.height(Spacing.xs))
            state.rows.forEach { (k, v) -> KeyValueRow(k, v) }
            Spacer(Modifier.height(Spacing.md))
            MoPrimaryButton(
                "Reconnect now",
                onClick = { viewModel.onAction(DiagnosticsAction.Reconnect) },
                enabled = state.canReconnect,
                loading = state.isReconnecting,
                leadingIcon = Icons.Rounded.Refresh,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            "Trades are only accepted when the latest price is under 5 seconds old and the stream is live. When the feed drops, MoMoney keeps showing the last known values with their timestamp.",
            style = MoTheme.type.bodySmall,
            color = MoTheme.colors.textSecondary,
        )
        if (state.hasDemoTools) {
            SettingsGroup("Demo controls") {
                Row(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Simulate network conditions to review every market state. These controls exist only in the demo build.",
                        style = MoTheme.type.bodySmall,
                        color = MoTheme.colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Column(Modifier.selectableGroup()) {
                    DemoMarketScenario.entries.forEach { scenario ->
                        RadioOptionRow(
                            title = scenario.title,
                            subtitle = scenario.description,
                            selected = state.scenario == scenario,
                            onSelect = { viewModel.onAction(DiagnosticsAction.SetScenario(scenario)) },
                        )
                    }
                }
                Column(Modifier.padding(Spacing.lg)) {
                    MoSecondaryButton(
                        "Load sample portfolio",
                        onClick = { viewModel.onAction(DiagnosticsAction.LoadSamplePortfolio) },
                        leadingIcon = Icons.Rounded.Science,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        "Replaces the current demo wallet with a deterministic history of six trades.",
                        style = MoTheme.type.bodySmall,
                        color = MoTheme.colors.textTertiary,
                    )
                }
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val isDemoData = LocalAppContainer.current.isDemoData
    val marketDisclaimer = if (isDemoData) {
        "In this demo build, prices and charts come from an on-device simulation and are clearly labelled as such; " +
            "they do not reflect the real market."
    } else {
        "Prices come from Binance's public BTCUSDT market data (shown as BTC/USD, treating USDT as US dollars). " +
            "Orders fill locally at the latest live trade price, with no fees or slippage, so results can differ " +
            "from a real exchange."
    }
    DetailScaffold("About MoMoney", onBack) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(Spacing.lg))
            BrandMark(size = 56.dp)
            Spacer(Modifier.height(Spacing.md))
            Text("MoMoney", style = MoTheme.type.headlineSmall, color = MoTheme.colors.textPrimary)
            Text("Real markets. Virtual money.", style = MoTheme.type.bodyMedium, color = MoTheme.colors.textSecondary)
            Spacer(Modifier.height(Spacing.sm))
            MoTag("Version ${BuildConfig.VERSION_NAME}", MoTheme.colors.textSecondary, MoTheme.colors.surfaceElevated)
        }
        MoCard {
            KeyValueRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            KeyValueRow("Market data", if (isDemoData) "Simulated on-device feed (demo build)" else "Binance public market data")
            KeyValueRow("Pair", "BTCUSDT shown as BTC/USD (USDT ≈ USD)")
            KeyValueRow("Fees & slippage", "None simulated")
            KeyValueRow("Storage", "On this device only")
        }
        SettingsGroup("Simulation disclaimer") {
            Text(
                "MoMoney is a paper trading simulator built for learning and demonstration. All balances, orders and " +
                    "profits are virtual and have no monetary value. No real cryptocurrency is bought or sold, and no " +
                    "orders are sent to any exchange.\n\n" + marketDisclaimer + " Nothing in this app is investment, " +
                    "financial or trading advice.",
                style = MoTheme.type.bodyMedium,
                color = MoTheme.colors.textSecondary,
                modifier = Modifier.padding(Spacing.lg),
            )
        }
        SettingsGroup("Typefaces & licenses") {
            Column(Modifier.padding(Spacing.lg)) {
                KeyValueRow("Manrope", "SIL Open Font License 1.1")
                KeyValueRow("Inter", "SIL Open Font License 1.1")
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    "Manrope © 2018 The Manrope Project Authors. Inter © 2020 The Inter Project Authors. Both are bundled " +
                        "in subset form under the SIL Open Font License 1.1; full license texts ship with the app " +
                        "(assets/licenses) and in THIRD_PARTY_NOTICES.md.",
                    style = MoTheme.type.bodySmall,
                    color = MoTheme.colors.textSecondary,
                )
            }
        }
        Text(
            "Built with Kotlin Multiplatform, Jetpack Compose and SwiftUI.",
            style = MoTheme.type.bodySmall,
            color = MoTheme.colors.textTertiary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}


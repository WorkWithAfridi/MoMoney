package com.workwithafridi.momoney.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workwithafridi.momoney.core.designsystem.component.ConfirmationDialog
import com.workwithafridi.momoney.core.designsystem.component.MoCard
import com.workwithafridi.momoney.core.designsystem.component.MoTag
import com.workwithafridi.momoney.core.designsystem.component.MoTopAppBar
import com.workwithafridi.momoney.core.designsystem.component.SettingsGroup
import com.workwithafridi.momoney.core.designsystem.component.SettingsRow
import com.workwithafridi.momoney.core.designsystem.component.StatItem
import com.workwithafridi.momoney.core.designsystem.theme.MoMoneyTheme
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.motion.entrance
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.core.ui.LocalSnackbarHostState

@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val viewModel = appViewModel { c, saved ->
        ProfileViewModel(c.sessionRepository, c.preferencesRepository, c.observePortfolio, c.observeMarketStatus, c.resetAccount, saved)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHostState.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ProfileEvent.SignedOut -> onSignedOut()
                ProfileEvent.AccountReset -> snackbar.showSnackbar("Paper account reset to \$10,000.00")
            }
        }
    }
    ProfileContent(state, viewModel::onAction, onOpenSettings, onOpenDiagnostics, onOpenAbout)
}

@Composable
fun ProfileContent(
    state: ProfileUiState,
    onAction: (ProfileAction) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    Scaffold(
        containerColor = MoTheme.colors.background,
        topBar = { MoTopAppBar(title = { Text("Profile", style = MoTheme.type.titleLarge) }) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                MoCard(Modifier.padding(top = Spacing.xs).entrance(0)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MoTheme.colors.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(state.initials, style = MoTheme.type.titleLarge, color = MoTheme.colors.onPrimary)
                        }
                        Spacer(Modifier.width(Spacing.lg))
                        Column(Modifier.weight(1f)) {
                            Text(state.displayName, style = MoTheme.type.titleMedium, color = MoTheme.colors.textPrimary)
                            Text(state.memberSince, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
                            Spacer(Modifier.height(Spacing.xs))
                            MoTag("Local demo session", MoTheme.colors.textSecondary, MoTheme.colors.surfaceElevated)
                        }
                    }
                    Spacer(Modifier.height(Spacing.lg))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        ProfileStat("Portfolio value", state.portfolioValue, Modifier.weight(1f))
                        ProfileStat("Trades", state.tradeCount.toString(), Modifier.weight(1f))
                    }
                }
                SettingsGroup("Preferences") {
                    SettingsRow("Settings", icon = Icons.Rounded.Tune, subtitle = "Theme, chart interval, haptics, confirmations", onClick = onOpenSettings)
                    SettingsRow("Appearance", icon = Icons.Rounded.Palette, value = state.themeLabel, onClick = onOpenSettings)
                }
                SettingsGroup("Market") {
                    SettingsRow(
                        "Connection diagnostics",
                        icon = Icons.Rounded.NetworkCheck,
                        value = state.connection?.label,
                        onClick = onOpenDiagnostics,
                    )
                }
                SettingsGroup("Account") {
                    SettingsRow(
                        "Reset paper account",
                        icon = Icons.Rounded.RestartAlt,
                        subtitle = "Restore \$10,000 and clear trade history",
                        titleColor = MoTheme.colors.negative,
                        iconTint = MoTheme.colors.negative,
                        showChevron = false,
                        onClick = { onAction(ProfileAction.ShowDialog(ProfileDialog.Reset)) },
                    )
                    SettingsRow(
                        "Sign out",
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        subtitle = "Your wallet stays on this device",
                        showChevron = false,
                        onClick = { onAction(ProfileAction.ShowDialog(ProfileDialog.SignOut)) },
                    )
                }
                SettingsGroup("About") {
                    SettingsRow("About MoMoney", icon = Icons.Rounded.Info, subtitle = "Version, data sources and disclaimer", onClick = onOpenAbout)
                }
                Text(
                    "MoMoney is a simulator. Balances are virtual and have no monetary value.",
                    style = MoTheme.type.bodySmall,
                    color = MoTheme.colors.textTertiary,
                    modifier = Modifier.padding(bottom = Spacing.xl),
                )
            }
        }
    }

    when (state.dialog) {
        ProfileDialog.SignOut -> ConfirmationDialog(
            title = "Sign out?",
            message = "You'll return to the sign-in screen. Your virtual wallet and trade history stay on this device.",
            confirmLabel = "Sign out",
            icon = Icons.AutoMirrored.Rounded.Logout,
            onConfirm = { onAction(ProfileAction.ConfirmSignOut) },
            onDismiss = { onAction(ProfileAction.ShowDialog(null)) },
        )
        ProfileDialog.Reset -> ConfirmationDialog(
            title = "Reset paper account?",
            message = "This restores your balance to \$10,000.00 USD and 0 BTC, and permanently deletes ${if (state.tradeCount == 1) "your only trade" else "all ${state.tradeCount} trades"} from your history.",
            confirmLabel = "Reset account",
            destructive = true,
            icon = Icons.Rounded.RestartAlt,
            onConfirm = { onAction(ProfileAction.ConfirmReset) },
            onDismiss = { onAction(ProfileAction.ShowDialog(null)) },
        )
        null -> Unit
    }
}

/** Tonal inset tile inside the profile module (bento within a card). */
@Composable
private fun ProfileStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(Radius.md)
            .background(MoTheme.colors.surfaceElevated)
            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
    ) { StatItem(label, value) }
}

@Preview(showBackground = true, backgroundColor = 0xFF101110, heightDp = 1000)
@Composable
private fun ProfilePreview() = MoMoneyTheme(darkTheme = true) {
    ProfileContent(
        ProfileUiState(displayName = "Demo Trader", initials = "DT", memberSince = "Local demo account since December 2026", portfolioValue = "\$10,412.87", tradeCount = 6, themeLabel = "Dark"),
        {}, {}, {}, {},
    )
}

package com.workwithafridi.momoney.feature.market

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.width
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workwithafridi.momoney.core.designsystem.chart.ChartMode
import com.workwithafridi.momoney.core.designsystem.component.AmountText
import com.workwithafridi.momoney.core.designsystem.component.ConnectionIndicator
import com.workwithafridi.momoney.core.designsystem.component.MoDetailAppBar
import com.workwithafridi.momoney.core.designsystem.component.PriceChangeIndicator
import com.workwithafridi.momoney.core.designsystem.component.MoCard
import com.workwithafridi.momoney.core.designsystem.component.SimulatedBadge
import com.workwithafridi.momoney.core.designsystem.component.StatusBanner
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/** Full-screen chart with pinch-zoom, pan, crosshair and volume. Works in portrait and landscape. */
@Composable
fun ExpandedChartScreen(onBack: () -> Unit) {
    val viewModel = rememberMarketViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shortHeight = LocalConfiguration.current.screenHeightDp < 480
    Scaffold(
        containerColor = MoTheme.colors.background,
        topBar = {
            MoDetailAppBar(
                title = "BTC/USD",
                onBack = onBack,
                actions = { ConnectionIndicator(state.connection.label, state.connection.tone, state.connection.pulsing, Modifier.padding(end = Spacing.sm)) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.screen)
                .navigationBarsPadding(),
        ) {
            // Landscape phones: one header row and no hint, so the candles get the height.
            if (!shortHeight) {
                AmountText(state.price ?: "—", style = MoTheme.numbers.large, flashTrend = state.priceTrend, roll = true)
                Spacer(Modifier.height(Spacing.xs))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (shortHeight) {
                    AmountText(state.price ?: "—", style = MoTheme.numbers.medium, flashTrend = state.priceTrend, roll = true)
                    Spacer(Modifier.width(Spacing.md))
                }
                state.change?.let { PriceChangeIndicator(it, state.changePercent, state.changeTrend) }
                Spacer(Modifier.weight(1f).widthIn(min = Spacing.sm))
                if (state.isSimulated) SimulatedBadge()
            }
            AnimatedVisibility(
                visible = state.alert != null,
                enter = fadeIn(Motion.short()) + expandVertically(Motion.short()),
                exit = fadeOut(Motion.micro()) + shrinkVertically(Motion.short()),
            ) {
                state.alert?.let {
                    StatusBanner(
                        it.title, it.message, it.tone,
                        actionLabel = if (it.canReconnect) "Reconnect" else null,
                        onAction = { viewModel.onAction(MarketAction.Reconnect) },
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
            }
            Spacer(Modifier.height(if (shortHeight) Spacing.sm else Spacing.md))
            MoCard(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.md, bottom = Spacing.sm),
            ) {
                ChartArea(
                    chart = state.chart,
                    onRetry = { viewModel.onAction(MarketAction.RetryChart) },
                    mode = ChartMode.Expanded,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                Spacer(Modifier.height(Spacing.sm))
                TimeframeSelector(
                    selected = state.interval,
                    onSelect = { viewModel.onAction(MarketAction.SelectInterval(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    fillWidth = true,
                )
            }
            if (shortHeight) Spacer(Modifier.height(Spacing.sm)) else Text(
                "Pinch to zoom · Drag to pan · Long-press to inspect",
                style = MoTheme.type.labelSmall,
                color = MoTheme.colors.textTertiary,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = Spacing.sm),
            )
        }
    }
}

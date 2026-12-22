package com.workwithafridi.momoney.feature.market

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workwithafridi.momoney.core.designsystem.chart.ChartMode
import com.workwithafridi.momoney.core.designsystem.component.AmountText
import com.workwithafridi.momoney.core.designsystem.component.ConnectionIndicator
import com.workwithafridi.momoney.core.designsystem.component.MoDetailAppBar
import com.workwithafridi.momoney.core.designsystem.component.PriceChangeIndicator
import com.workwithafridi.momoney.core.designsystem.component.StatusBanner
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/** Full-screen chart with pinch-zoom, pan, crosshair and volume. Works in portrait and landscape. */
@Composable
fun ExpandedChartScreen(onBack: () -> Unit) {
    val viewModel = rememberMarketViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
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
                .padding(horizontal = Spacing.lg)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AmountText(state.price ?: "—", style = MoTheme.numbers.large, flashTrend = state.priceTrend)
                Spacer(Modifier.width(Spacing.md))
                if (state.change != null) PriceChangeIndicator(state.change!!, state.changePercent, state.changeTrend)
            }
            Spacer(Modifier.height(Spacing.sm))
            TimeframeSelector(state.interval, { viewModel.onAction(MarketAction.SelectInterval(it)) })
            state.alert?.let {
                Spacer(Modifier.height(Spacing.sm))
                StatusBanner(it.title, it.message, it.tone, actionLabel = if (it.canReconnect) "Reconnect" else null, onAction = { viewModel.onAction(MarketAction.Reconnect) })
            }
            Spacer(Modifier.height(Spacing.md))
            ChartArea(
                chart = state.chart,
                onRetry = { viewModel.onAction(MarketAction.RetryChart) },
                mode = ChartMode.Expanded,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            Text(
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

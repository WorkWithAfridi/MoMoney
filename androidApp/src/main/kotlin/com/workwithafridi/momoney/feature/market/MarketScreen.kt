package com.workwithafridi.momoney.feature.market

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import com.workwithafridi.momoney.core.designsystem.component.MoIconButton
import com.workwithafridi.momoney.core.designsystem.component.MoSecondaryButton
import com.workwithafridi.momoney.core.designsystem.component.SectionHeader
import com.workwithafridi.momoney.core.designsystem.motion.entrance
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CurrencyBitcoin
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workwithafridi.momoney.core.designsystem.component.BalanceTile
import com.workwithafridi.momoney.core.designsystem.component.ConnectionIndicator
import com.workwithafridi.momoney.core.designsystem.component.MoButtonTone
import com.workwithafridi.momoney.core.designsystem.component.MoCard
import com.workwithafridi.momoney.core.designsystem.component.MoPrimaryButton
import com.workwithafridi.momoney.core.designsystem.component.MoTopAppBar
import com.workwithafridi.momoney.core.designsystem.component.StatItem
import com.workwithafridi.momoney.core.designsystem.component.StatusBanner
import com.workwithafridi.momoney.core.designsystem.component.Wordmark
import com.workwithafridi.momoney.core.designsystem.theme.MoMoneyTheme
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.feature.trade.TradeAction
import com.workwithafridi.momoney.feature.trade.TradeSheetHost
import com.workwithafridi.momoney.feature.trade.rememberTradeViewModel

@Composable
fun rememberMarketViewModel(): MarketViewModel = appViewModel { c, saved ->
    MarketViewModel(c.marketRepository, c.tradingRepository, c.preferencesRepository, c.observeMarketStatus, saved)
}

@Composable
fun MarketScreen(
    onExpandChart: (CandleInterval) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onViewReceipt: (String) -> Unit,
    onOpenPortfolio: () -> Unit,
) {
    val viewModel = rememberMarketViewModel()
    val tradeViewModel = rememberTradeViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    MarketContent(
        state = state,
        onAction = viewModel::onAction,
        onTrade = { tradeViewModel.onAction(TradeAction.Open(it)) },
        onExpandChart = { onExpandChart(state.interval) },
        onOpenDiagnostics = onOpenDiagnostics,
        onOpenPortfolio = onOpenPortfolio,
    )
    TradeSheetHost(tradeViewModel, onViewReceipt)
}

@Composable
fun MarketContent(
    state: MarketUiState,
    onAction: (MarketAction) -> Unit,
    onTrade: (TradeSide) -> Unit,
    onExpandChart: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenPortfolio: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // Phone landscape: a pinned action bar plus navigation would leave little room for the
    // chart, so actions join the scrolling content instead.
    val shortHeight = LocalConfiguration.current.screenHeightDp < 480
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MoTheme.colors.background,
        topBar = {
            MoTopAppBar(
                title = { Wordmark() },
                actions = {
                    ConnectionIndicator(
                        state.connection.label,
                        state.connection.tone,
                        state.connection.pulsing,
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.padding(end = Spacing.sm),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = { if (!shortHeight) TradeActionBar(state, onTrade) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Spacer(Modifier.height(Spacing.xxs))
                AnimatedVisibility(
                    visible = state.alert != null,
                    enter = fadeIn(Motion.short()) + expandVertically(Motion.short()),
                    exit = fadeOut(Motion.micro()) + shrinkVertically(Motion.short()),
                ) {
                    state.alert?.let { alert ->
                        StatusBanner(
                            title = alert.title,
                            message = alert.message,
                            tone = alert.tone,
                            actionLabel = if (alert.canReconnect) "Reconnect" else null,
                            onAction = { onAction(MarketAction.Reconnect) },
                        )
                    }
                }
                PriceChartModule(state, onAction, onExpandChart, Modifier.entrance(0))
                if (shortHeight) TradeActionBar(state, onTrade, inline = true)
                SectionHeader("Your balances", action = "View portfolio", onAction = onOpenPortfolio)
                Row(
                    Modifier.height(IntrinsicSize.Min).entrance(1),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    BalanceTile(
                        label = "Available cash",
                        value = state.usdAvailable,
                        supporting = "Virtual USD",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        onClick = onOpenPortfolio,
                    )
                    BalanceTile(
                        label = "BTC holdings",
                        value = state.btcHolding.removeSuffix(" BTC"),
                        supporting = state.btcValue?.let { "≈ $it" } ?: "Value unavailable",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        icon = Icons.Rounded.CurrencyBitcoin,
                        accent = MoTheme.colors.bitcoin,
                        onClick = onOpenPortfolio,
                    )
                }
                if (state.stats.isNotEmpty()) StatsCard(state, Modifier.entrance(2))
                Spacer(Modifier.height(Spacing.md))
            }
        }
    }
}

/**
 * The single white module from the Studio concept: asset label, live price, 24h change, the
 * K-line chart and the timeframe row, read top to bottom as one unit.
 */
@Composable
private fun PriceChartModule(
    state: MarketUiState,
    onAction: (MarketAction) -> Unit,
    onExpandChart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MoCard(modifier = modifier, contentPadding = PaddingValues(Spacing.lg)) {
        MarketPriceHeader(state)
        Spacer(Modifier.height(Spacing.md))
        ChartArea(
            chart = state.chart,
            onRetry = { onAction(MarketAction.RetryChart) },
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
        )
        Spacer(Modifier.height(Spacing.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TimeframeSelector(
                selected = state.interval,
                onSelect = { onAction(MarketAction.SelectInterval(it)) },
                modifier = Modifier.weight(1f),
                fillWidth = true,
            )
            Spacer(Modifier.width(Spacing.sm))
            MoIconButton(
                icon = Icons.Rounded.OpenInFull,
                contentDescription = "Expand chart",
                onClick = onExpandChart,
                container = MoTheme.colors.surfaceHighlight,
                size = 40.dp,
            )
        }
    }
}

@Composable
private fun StatsCard(state: MarketUiState, modifier: Modifier = Modifier) {
    MoCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("24h statistics", style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary, modifier = Modifier.weight(1f))
            if (state.isSimulated) Text("Simulated", style = MoTheme.type.labelSmall, color = MoTheme.colors.textTertiary)
        }
        Spacer(Modifier.height(Spacing.xs))
        state.stats.chunked(2).forEach { row ->
            Row {
                row.forEach { StatItem(it.label, it.value, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Buy leads (ink pill), Sell follows (tonal pill), mirroring the Studio action hierarchy. */
@Composable
private fun TradeActionBar(state: MarketUiState, onTrade: (TradeSide) -> Unit, inline: Boolean = false) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (inline) Modifier else Modifier.background(MoTheme.colors.background).padding(vertical = Spacing.md)),
    ) {
        // Same max width and inset as the content cards so the pills line up with them.
        Row(
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = if (inline) 0.dp else Spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            MoPrimaryButton(
                text = "Buy BTC",
                onClick = { onTrade(TradeSide.BUY) },
                tone = MoButtonTone.Primary,
                enabled = state.canTrade,
                modifier = Modifier.weight(1f),
            )
            MoSecondaryButton(
                text = "Sell BTC",
                onClick = { onTrade(TradeSide.SELL) },
                enabled = state.canSell,
                modifier = Modifier.weight(1f),
            )
        }
        AnimatedVisibility(
            visible = !state.canTrade && !state.isLoading,
            modifier = Modifier.align(Alignment.CenterHorizontally),
            enter = fadeIn(Motion.short()) + expandVertically(Motion.short()),
            exit = fadeOut(Motion.micro()) + shrinkVertically(Motion.short()),
        ) {
            Text(
                "Trading paused until a live price is available",
                style = MoTheme.type.labelSmall,
                color = MoTheme.colors.textTertiary,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101110, heightDp = 900)
@Composable
private fun MarketLoadingPreview() = MoMoneyTheme(darkTheme = true) {
    MarketContent(MarketUiState(usdAvailable = "\$10,000.00", btcHolding = "0.00000000 BTC"), {}, {}, {}, {}, {})
}

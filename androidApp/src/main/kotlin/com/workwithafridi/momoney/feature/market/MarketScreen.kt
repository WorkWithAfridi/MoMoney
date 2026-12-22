package com.workwithafridi.momoney.feature.market

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
        bottomBar = { TradeActionBar(state, onTrade) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                Spacer(Modifier.height(Spacing.xs))
                MarketPriceHeader(state)
                AnimatedVisibility(state.alert != null) {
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
                ChartCard(state, onAction, onExpandChart)
                if (state.stats.isNotEmpty()) StatsCard(state)
                SectionLabel("Your balances")
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    BalanceTile(
                        label = "Available USD",
                        value = state.usdAvailable,
                        supporting = "Virtual cash",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        icon = Icons.Rounded.AccountBalanceWallet,
                    )
                    BalanceTile(
                        label = "BTC holdings",
                        value = state.btcHolding.removeSuffix(" BTC"),
                        supporting = state.btcValue?.let { "≈ $it" } ?: "Value unavailable",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        icon = Icons.Rounded.CurrencyBitcoin,
                        accent = androidx.compose.ui.graphics.Color(0xFFF7A93B),
                    )
                }
                com.workwithafridi.momoney.core.designsystem.component.MoTextButton("View portfolio", onOpenPortfolio)
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MoTheme.type.titleMedium, color = MoTheme.colors.textPrimary)
}

@Composable
private fun ChartCard(state: MarketUiState, onAction: (MarketAction) -> Unit, onExpandChart: () -> Unit) {
    MoCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TimeframeSelector(state.interval, { onAction(MarketAction.SelectInterval(it)) })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onExpandChart) {
                Icon(Icons.Rounded.OpenInFull, contentDescription = "Expand chart", tint = MoTheme.colors.textSecondary)
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        ChartArea(
            chart = state.chart,
            onRetry = { onAction(MarketAction.RetryChart) },
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp),
        )
        if (state.chart is ChartUiState.Ready) Text(
            "Drag across the chart to inspect candles",
            style = MoTheme.type.labelSmall,
            color = MoTheme.colors.textTertiary,
            modifier = Modifier.padding(top = Spacing.xs, start = Spacing.xs),
        )
    }
}

@Composable
private fun StatsCard(state: MarketUiState) {
    MoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Market statistics", style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary, modifier = Modifier.weight(1f))
            if (state.isSimulated) Text("Simulated", style = MoTheme.type.labelSmall, color = MoTheme.colors.textTertiary)
        }
        Spacer(Modifier.height(Spacing.sm))
        state.stats.chunked(2).forEach { row ->
            Row {
                row.forEach { StatItem(it.label, it.value, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TradeActionBar(state: MarketUiState, onTrade: (TradeSide) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen, vertical = Spacing.md),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 720.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                MoPrimaryButton(
                    text = "Sell",
                    onClick = { onTrade(TradeSide.SELL) },
                    tone = MoButtonTone.Negative,
                    enabled = state.canSell,
                    modifier = Modifier.weight(1f),
                )
                MoPrimaryButton(
                    text = "Buy",
                    onClick = { onTrade(TradeSide.BUY) },
                    tone = MoButtonTone.Positive,
                    enabled = state.canTrade,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (!state.canTrade && !state.isLoading) {
            Text(
                "Trading paused until a live price is available",
                style = MoTheme.type.labelSmall,
                color = MoTheme.colors.textTertiary,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = Spacing.xs),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0F14, heightDp = 900)
@Composable
private fun MarketLoadingPreview() = MoMoneyTheme(darkTheme = true) {
    MarketContent(MarketUiState(usdAvailable = "\$10,000.00", btcHolding = "0.00000000 BTC"), {}, {}, {}, {}, {})
}

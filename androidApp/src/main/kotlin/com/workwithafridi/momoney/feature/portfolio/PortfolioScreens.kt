package com.workwithafridi.momoney.feature.portfolio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workwithafridi.momoney.core.designsystem.chart.Sparkline
import com.workwithafridi.momoney.core.designsystem.component.AllocationBar
import com.workwithafridi.momoney.core.designsystem.component.AmountText
import com.workwithafridi.momoney.core.designsystem.component.AssetCard
import com.workwithafridi.momoney.core.designsystem.component.AssetIcon
import com.workwithafridi.momoney.core.designsystem.component.ConnectionIndicator
import com.workwithafridi.momoney.core.designsystem.component.EmptyState
import com.workwithafridi.momoney.core.designsystem.component.KeyValueRow
import com.workwithafridi.momoney.core.designsystem.component.MoButtonTone
import com.workwithafridi.momoney.core.designsystem.component.MoCard
import com.workwithafridi.momoney.core.designsystem.component.MoDetailAppBar
import com.workwithafridi.momoney.core.designsystem.component.MoPrimaryButton
import com.workwithafridi.momoney.core.designsystem.component.MoTopAppBar
import com.workwithafridi.momoney.core.designsystem.component.PriceChangeIndicator
import com.workwithafridi.momoney.core.designsystem.component.SectionHeader
import com.workwithafridi.momoney.core.designsystem.component.Skeleton
import com.workwithafridi.momoney.core.designsystem.component.TransactionListItem
import com.workwithafridi.momoney.core.designsystem.component.Trend
import com.workwithafridi.momoney.core.designsystem.component.color
import com.workwithafridi.momoney.core.designsystem.theme.MoMoneyTheme
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.feature.activity.TradeRowUi
import com.workwithafridi.momoney.feature.trade.TradeAction
import com.workwithafridi.momoney.feature.trade.TradeSheetHost
import com.workwithafridi.momoney.feature.trade.rememberTradeViewModel

@Composable
fun PortfolioScreen(
    onOpenAsset: () -> Unit,
    onOpenTrade: (String) -> Unit,
    onGoToMarket: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    val viewModel = appViewModel { c, _ -> PortfolioViewModel(c.observePortfolio, c.tradingRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    PortfolioContent(state, onOpenAsset, onOpenTrade, onGoToMarket, onOpenDiagnostics)
}

@Composable
fun PortfolioContent(
    state: PortfolioUiState,
    onOpenAsset: () -> Unit,
    onOpenTrade: (String) -> Unit,
    onGoToMarket: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MoTheme.colors.background,
        topBar = {
            MoTopAppBar(
                title = { Text("Portfolio", style = MoTheme.type.titleLarge) },
                actions = {
                    ConnectionIndicator(
                        state.valuation.label.substringBefore(" ·").let { if (state.valuation.isLive) "Live" else it },
                        state.valuation.tone,
                        state.valuation.isLive,
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.padding(end = Spacing.sm),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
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
                TotalValueHeader(state)
                MoCard {
                    Text("Allocation", style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
                    Spacer(Modifier.height(Spacing.md))
                    AllocationBar(state.btcAllocation, state.btcAllocationLabel, state.usdAllocationLabel)
                }
                SectionHeader("Wallets")
                AssetCard(
                    name = "Bitcoin",
                    symbol = "BTC",
                    quantity = state.btcBalance,
                    value = state.btcValue ?: "—",
                    isBitcoin = true,
                    change = state.btcUnrealized,
                    trend = state.btcUnrealizedTrend,
                    onClick = onOpenAsset,
                )
                AssetCard(
                    name = "US Dollar",
                    symbol = "USD · Cash available",
                    quantity = "Virtual cash",
                    value = state.usdBalance,
                )
                MoCard {
                    KeyValueRow("Starting balance", state.startingBalance)
                    KeyValueRow("Realized P/L", state.realizedPnl)
                    KeyValueRow("Trades", state.tradeCount.toString())
                }
                SectionHeader("Recent activity")
                if (state.recentTrades.isEmpty()) {
                    MoCard {
                        EmptyState(
                            icon = Icons.Rounded.CandlestickChart,
                            title = "Your portfolio is all cash",
                            message = "Buy some BTC with your virtual \$10,000 to see allocation and profit/loss come alive.",
                            actionLabel = "Go to Market",
                            onAction = onGoToMarket,
                        )
                    }
                } else {
                    MoCard(contentPadding = PaddingValues(vertical = Spacing.xs)) {
                        state.recentTrades.forEach { row -> TradeRow(row, onOpenTrade) }
                    }
                }
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }
}

@Composable
private fun TradeRow(row: TradeRowUi, onOpenTrade: (String) -> Unit) {
    TransactionListItem(row.isBuy, row.title, row.subtitle, row.primaryAmount, row.secondaryAmount, onClick = { onOpenTrade(row.id) })
}

@Composable
private fun TotalValueHeader(state: PortfolioUiState) {
    Column {
        Text("Total portfolio value", style = MoTheme.type.labelMedium, color = MoTheme.colors.textSecondary)
        Spacer(Modifier.height(Spacing.xs))
        when {
            state.isLoading -> Skeleton(width = 220.dp, height = 40.dp)
            state.totalValue == null -> {
                Text("—", style = MoTheme.numbers.hero, color = MoTheme.colors.textTertiary)
                Text(
                    "No market price available. Cash: ${state.usdBalance} · ${state.btcBalance}",
                    style = MoTheme.type.bodySmall,
                    color = MoTheme.colors.textSecondary,
                )
            }
            else -> AmountText(
                state.totalValue,
                style = MoTheme.numbers.hero,
                color = if (state.valuation.isLive) MoTheme.colors.textPrimary else MoTheme.colors.textSecondary,
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.totalPnl != null) {
                PriceChangeIndicator(state.totalPnl, state.totalPnlPercent, state.pnlTrend)
                Spacer(Modifier.width(Spacing.sm))
                Text("all time", style = MoTheme.type.labelMedium, color = MoTheme.colors.textTertiary)
            }
        }
        if (!state.valuation.isLive && !state.isLoading) {
            Spacer(Modifier.height(Spacing.xs))
            Text(state.valuation.label, style = MoTheme.type.bodySmall, color = MoTheme.colors.warning)
        }
    }
}

@Composable
fun AssetDetailScreen(onBack: () -> Unit, onOpenTrade: (String) -> Unit, onOpenActivity: () -> Unit) {
    val viewModel = appViewModel { c, _ ->
        AssetDetailViewModel(c.observePortfolio, c.observeMarketStatus, c.marketRepository, c.tradingRepository)
    }
    val tradeViewModel = rememberTradeViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MoTheme.colors.background,
        topBar = { MoDetailAppBar("Bitcoin", onBack) },
        bottomBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen, vertical = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                MoPrimaryButton("Sell", { tradeViewModel.onAction(TradeAction.Open(TradeSide.SELL)) }, Modifier.weight(1f), MoButtonTone.Negative, enabled = state.canSell)
                MoPrimaryButton("Buy", { tradeViewModel.onAction(TradeAction.Open(TradeSide.BUY)) }, Modifier.weight(1f), MoButtonTone.Positive, enabled = state.canTrade)
            }
        },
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Spacing.sm)) {
                    AssetIcon(isBitcoin = true, size = 48.dp)
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text("BTC price", style = MoTheme.type.labelMedium, color = MoTheme.colors.textSecondary)
                        AmountText(state.price ?: "—", style = MoTheme.numbers.large)
                    }
                    if (state.changePercent != null) {
                        PriceChangeIndicator(state.changePercent!!, null, state.changeTrend)
                    }
                }
                if (state.sparkline.size > 1) {
                    MoCard {
                        Text("Last 48 hours · simulated", style = MoTheme.type.labelMedium, color = MoTheme.colors.textTertiary)
                        Spacer(Modifier.height(Spacing.sm))
                        val up = state.sparkline.last() >= state.sparkline.first()
                        Sparkline(
                            state.sparkline,
                            color = if (up) Trend.Up.color() else Trend.Down.color(),
                            modifier = Modifier.fillMaxWidth().height(96.dp),
                        )
                    }
                }
                MoCard {
                    Text("Your holdings", style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
                    Spacer(Modifier.height(Spacing.sm))
                    AmountText(state.portfolio.btcBalance, style = MoTheme.numbers.medium)
                    Text(state.portfolio.btcValue?.let { "≈ $it" } ?: "Value unavailable", style = MoTheme.numbers.small, color = MoTheme.colors.textSecondary)
                    Spacer(Modifier.height(Spacing.sm))
                    KeyValueRow("Average buy price", state.averageCost ?: "—")
                    KeyValueRow("Cost basis", state.costBasis)
                    KeyValueRow(
                        "Unrealized P/L",
                        state.portfolio.btcUnrealized ?: "—",
                        valueColor = state.portfolio.btcUnrealizedTrend.color(),
                    )
                    KeyValueRow("Realized P/L", state.portfolio.realizedPnl)
                    KeyValueRow("Total bought", state.totalBought)
                    KeyValueRow("Total sold", state.totalSold)
                    KeyValueRow("Share of portfolio", state.portfolio.btcAllocationLabel)
                }
                SectionHeader("BTC trades", action = if (state.btcTrades.isNotEmpty()) "See all" else null, onAction = onOpenActivity)
                if (state.btcTrades.isEmpty()) {
                    Text("No BTC trades yet.", style = MoTheme.type.bodyMedium, color = MoTheme.colors.textSecondary)
                } else {
                    MoCard(contentPadding = PaddingValues(vertical = Spacing.xs)) {
                        state.btcTrades.forEach { TradeRow(it, onOpenTrade) }
                    }
                }
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }
    TradeSheetHost(tradeViewModel, onOpenTrade)
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0F14, heightDp = 1100)
@Composable
private fun PortfolioPreview() = MoMoneyTheme(darkTheme = true) {
    PortfolioContent(
        PortfolioUiState(
            isLoading = false,
            totalValue = "\$10,412.87",
            totalPnl = "+\$412.87",
            totalPnlPercent = "+4.13%",
            pnlTrend = Trend.Up,
            valuation = ValuationUi("Live valuation", com.workwithafridi.momoney.core.designsystem.component.StatusTone.Positive, true),
            usdBalance = "\$3,412.20",
            btcBalance = "0.07427800 BTC",
            btcValue = "\$7,000.67",
            btcUnrealized = "+\$312.10  +4.67%",
            btcUnrealizedTrend = Trend.Up,
            btcAllocation = 0.672f,
            btcAllocationLabel = "67.2%",
            usdAllocationLabel = "32.8%",
            startingBalance = "\$10,000.00",
            realizedPnl = "+\$100.77",
            tradeCount = 6,
        ),
        {}, {}, {}, {},
    )
}


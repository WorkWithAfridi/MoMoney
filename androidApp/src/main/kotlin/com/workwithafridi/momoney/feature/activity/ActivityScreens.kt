package com.workwithafridi.momoney.feature.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workwithafridi.momoney.core.designsystem.component.EmptyState
import com.workwithafridi.momoney.core.designsystem.component.IconBadge
import com.workwithafridi.momoney.core.designsystem.component.KeyValueRow
import com.workwithafridi.momoney.core.designsystem.component.MoCard
import com.workwithafridi.momoney.core.designsystem.component.MoDetailAppBar
import com.workwithafridi.momoney.core.designsystem.component.MoTag
import com.workwithafridi.momoney.core.designsystem.component.MoTopAppBar
import com.workwithafridi.momoney.core.designsystem.component.SegmentedSelector
import com.workwithafridi.momoney.core.designsystem.component.Skeleton
import com.workwithafridi.momoney.core.designsystem.component.TransactionListItem
import com.workwithafridi.momoney.core.designsystem.theme.MoMoneyTheme
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.appViewModel

@Composable
fun ActivityScreen(onOpenTrade: (String) -> Unit, onGoToMarket: () -> Unit) {
    val viewModel = appViewModel { c, saved -> ActivityViewModel(c.tradingRepository, saved) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ActivityContent(state, viewModel::onAction, onOpenTrade, onGoToMarket)
}

@Composable
fun ActivityContent(
    state: ActivityUiState,
    onAction: (ActivityAction) -> Unit,
    onOpenTrade: (String) -> Unit,
    onGoToMarket: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MoTheme.colors.background,
        topBar = { MoTopAppBar(title = { Text("Activity", style = MoTheme.type.titleLarge) }, scrollBehavior = scrollBehavior) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when {
                state.isLoading -> Column(Modifier.padding(Spacing.screen)) {
                    repeat(5) { Skeleton(height = 56.dp); Spacer(Modifier.height(Spacing.md)) }
                }
                !state.hasAnyTrades -> EmptyState(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = "No trades yet",
                    message = "Your buys and sells will appear here with full receipts. Make your first paper trade from the Market tab.",
                    actionLabel = "Go to Market",
                    onAction = onGoToMarket,
                    modifier = Modifier.padding(top = Spacing.huge),
                )
                else -> LazyColumn(
                    Modifier.widthIn(max = 720.dp).fillMaxSize(),
                    contentPadding = PaddingValues(bottom = Spacing.xl),
                ) {
                    item(key = "filters") {
                        Column(Modifier.padding(horizontal = Spacing.screen)) {
                            SegmentedSelector(
                                options = ActivityFilter.entries,
                                selected = state.filter,
                                onSelect = { onAction(ActivityAction.SetFilter(it)) },
                                label = { it.label },
                                fillWidth = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                state.summary,
                                style = MoTheme.type.bodySmall,
                                color = MoTheme.colors.textTertiary,
                                modifier = Modifier.padding(top = Spacing.sm),
                            )
                        }
                    }
                    if (state.groups.isEmpty()) {
                        item(key = "filteredEmpty") {
                            EmptyState(
                                icon = Icons.Rounded.FilterListOff,
                                title = "No ${state.filter.label.lowercase()} trades",
                                message = "Try a different filter to see the rest of your history.",
                                actionLabel = "Show all",
                                onAction = { onAction(ActivityAction.SetFilter(ActivityFilter.All)) },
                            )
                        }
                    }
                    state.groups.forEach { group ->
                        item(key = "h-${group.header}") {
                            Text(
                                group.header,
                                style = MoTheme.type.labelLarge,
                                color = MoTheme.colors.textSecondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MoTheme.colors.background)
                                    .padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.xl, bottom = Spacing.xs)
                                    .semantics { heading() },
                            )
                        }
                        items(group.trades, key = { it.id }) { row ->
                            TransactionListItem(
                                isBuy = row.isBuy,
                                title = row.title,
                                subtitle = row.subtitle,
                                primaryAmount = row.primaryAmount,
                                secondaryAmount = row.secondaryAmount,
                                onClick = { onOpenTrade(row.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TradeDetailScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { c, saved -> TradeDetailViewModel(c.tradingRepository, saved) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    TradeDetailContent(state, onBack)
}

@Composable
fun TradeDetailContent(state: TradeDetailUiState, onBack: () -> Unit) {
    Scaffold(
        containerColor = MoTheme.colors.background,
        topBar = { MoDetailAppBar("Trade receipt", onBack) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when {
                state.isLoading -> Unit
                state.notFound -> EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "Trade not found",
                    message = "This receipt is no longer available. It may have been removed when the account was reset.",
                    actionLabel = "Go back",
                    onAction = onBack,
                )
                else -> Column(
                    Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.screen),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(Spacing.lg))
                    IconBadge(
                        if (state.isBuy) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        tint = if (state.isBuy) MoTheme.colors.positive else MoTheme.colors.negative,
                        background = if (state.isBuy) MoTheme.colors.positiveMuted else MoTheme.colors.negativeMuted,
                        size = 56.dp,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    Text(state.headline, style = MoTheme.numbers.medium, color = MoTheme.colors.textPrimary)
                    Text(state.total, style = MoTheme.numbers.large, color = MoTheme.colors.textPrimary)
                    Spacer(Modifier.height(Spacing.sm))
                    MoTag(state.status, MoTheme.colors.positive, MoTheme.colors.positiveMuted)
                    Spacer(Modifier.height(Spacing.xl))
                    MoCard(Modifier.fillMaxWidth()) {
                        Text("Order details", style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
                        Spacer(Modifier.height(Spacing.xs))
                        state.orderRows.forEach { (k, v) -> KeyValueRow(k, v) }
                    }
                    Spacer(Modifier.height(Spacing.md))
                    MoCard(Modifier.fillMaxWidth()) {
                        Text("Balances after trade", style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
                        Spacer(Modifier.height(Spacing.xs))
                        state.balanceRows.forEach { (k, v) -> KeyValueRow(k, v) }
                    }
                    Spacer(Modifier.height(Spacing.md))
                    Text(state.sourceNote, style = MoTheme.type.bodySmall, color = MoTheme.colors.textTertiary)
                    Spacer(Modifier.height(Spacing.xxl))
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0F14)
@Composable
private fun ActivityEmptyPreview() = MoMoneyTheme(darkTheme = true) {
    ActivityContent(ActivityUiState(isLoading = false), {}, {}, {})
}

@Preview(showBackground = true)
@Composable
private fun ActivityListPreview() = MoMoneyTheme(darkTheme = false) {
    ActivityContent(
        ActivityUiState(
            isLoading = false,
            hasAnyTrades = true,
            summary = "2 trades · 1 buys · 1 sells",
            groups = listOf(
                ActivityGroup(
                    "Today",
                    listOf(
                        TradeRowUi("1", true, "Bought BTC", "09:12 · at \$94,010.30", "+0.00797784 BTC", "−\$749.99"),
                        TradeRowUi("2", false, "Sold BTC", "08:01 · at \$95,102.77", "−0.00800000 BTC", "+\$760.82"),
                    ),
                ),
            ),
        ),
        {}, {}, {},
    )
}

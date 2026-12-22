package com.workwithafridi.momoney.feature.trade

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workwithafridi.momoney.core.designsystem.component.ConnectionIndicator
import com.workwithafridi.momoney.core.designsystem.component.IconBadge
import com.workwithafridi.momoney.core.designsystem.component.KeyValueRow
import com.workwithafridi.momoney.core.designsystem.component.MoBottomSheet
import com.workwithafridi.momoney.core.designsystem.component.MoButtonTone
import com.workwithafridi.momoney.core.designsystem.component.MoCard
import com.workwithafridi.momoney.core.designsystem.component.MoDivider
import com.workwithafridi.momoney.core.designsystem.component.MoPrimaryButton
import com.workwithafridi.momoney.core.designsystem.component.MoSecondaryButton
import com.workwithafridi.momoney.core.designsystem.component.NumericKeypad
import com.workwithafridi.momoney.core.designsystem.component.PercentageSelector
import com.workwithafridi.momoney.core.designsystem.component.SegmentedSelector
import com.workwithafridi.momoney.core.designsystem.theme.MoMoneyTheme
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.designsystem.component.StatusTone
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.core.ui.ConnectionUi
import com.workwithafridi.momoney.core.ui.rememberAppHaptics
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.TradeSide

@Composable
fun rememberTradeViewModel(): TradeViewModel = appViewModel { c, saved ->
    TradeViewModel(c.tradingRepository, c.preferencesRepository, c.observeMarketStatus, c.executeTrade, saved)
}

/** Hosts the buy/sell modal sheet for a screen. The sheet is open while the ViewModel says so. */
@Composable
fun TradeSheetHost(viewModel: TradeViewModel, onViewReceipt: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberAppHaptics()
    LaunchedEffect(state.step) {
        when (state.step) {
            is TradeStep.Success -> haptics.confirm()
            is TradeStep.Failure -> haptics.reject()
            else -> Unit
        }
    }
    if (state.isOpen) {
        MoBottomSheet(onDismissRequest = { viewModel.onAction(TradeAction.Dismiss) }) {
            TradeSheetContent(
                state = state,
                onAction = { action ->
                    if (action is TradeAction.Key || action is TradeAction.Percent) haptics.tick()
                    viewModel.onAction(action)
                },
                onViewReceipt = { id ->
                    viewModel.onAction(TradeAction.Dismiss)
                    onViewReceipt(id)
                },
            )
        }
    }
}

@Composable
fun TradeSheetContent(state: TradeUiState, onAction: (TradeAction) -> Unit, onViewReceipt: (String) -> Unit) {
    AnimatedContent(
        targetState = state.step,
        contentKey = { it::class },
        transitionSpec = { fadeIn(Motion.medium()) togetherWith fadeOut(Motion.short()) },
        label = "tradeStep",
    ) { step ->
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
                .padding(bottom = Spacing.lg),
        ) {
            when (step) {
                TradeStep.Edit -> EditStep(state, onAction)
                TradeStep.Review -> ReviewStep(state, onAction)
                TradeStep.Processing -> ProcessingStep(state)
                is TradeStep.Success -> SuccessStep(step.receipt, onDone = { onAction(TradeAction.Dismiss) }, onViewReceipt = onViewReceipt)
                is TradeStep.Failure -> FailureStep(step, onAction)
            }
        }
    }
}

@Composable
private fun EditStep(state: TradeUiState, onAction: (TradeAction) -> Unit) {
    val isBuy = state.side == TradeSide.BUY
    Row(verticalAlignment = Alignment.CenterVertically) {
        SegmentedSelector(
            options = TradeSide.entries,
            selected = state.side,
            onSelect = { onAction(TradeAction.SwitchSide(it)) },
            label = { if (it == TradeSide.BUY) "Buy" else "Sell" },
            modifier = Modifier.weight(1f),
            fillWidth = true,
        )
        IconButton(onClick = { onAction(TradeAction.Dismiss) }) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MoTheme.colors.textSecondary)
        }
    }
    Spacer(Modifier.height(Spacing.sm))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("BTC/USD", style = MoTheme.type.labelMedium, color = MoTheme.colors.textSecondary)
        Spacer(Modifier.width(Spacing.sm))
        Text(state.price ?: "—", style = MoTheme.numbers.small, color = MoTheme.colors.textPrimary)
        Spacer(Modifier.weight(1f))
        state.connection?.let { ConnectionIndicator(it.label, it.tone, it.pulsing) }
    }

    // Amount display
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = if (LocalConfiguration.current.screenHeightDp < 720) Spacing.sm else Spacing.lg)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (isBuy) "You pay" else "You sell",
            style = MoTheme.type.labelMedium,
            color = MoTheme.colors.textTertiary,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            state.displayAmount,
            style = MoTheme.numbers.hero.copy(fontSize = if (state.displayAmount.length > 12 || LocalConfiguration.current.screenHeightDp < 680) 32.sp else 40.sp),
            color = if (state.input.isEmpty()) MoTheme.colors.textTertiary else MoTheme.colors.textPrimary,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.sm))
        Row(
            Modifier
                .clip(Radius.pill)
                .background(MoTheme.colors.surfaceElevated)
                .clickable(role = Role.Button, onClickLabel = "Switch input currency") { onAction(TradeAction.ToggleUnit) }
                .heightIn(min = 36.dp)
                .padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.SwapVert, contentDescription = null, tint = MoTheme.colors.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(Spacing.xs))
            Text(
                state.conversion ?: if (state.unit == AmountUnit.USD) "Enter in BTC" else "Enter in USD",
                style = MoTheme.numbers.small,
                color = MoTheme.colors.textSecondary,
            )
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(state.available, style = MoTheme.numbers.small, color = MoTheme.colors.textSecondary, modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(Spacing.xs))
    val message = state.marketBlockedMessage ?: state.validationMessage
    Text(
        message ?: " ",
        style = MoTheme.type.bodySmall,
        color = if (state.marketBlockedMessage != null) MoTheme.colors.warning else MoTheme.colors.negative,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    Spacer(Modifier.height(Spacing.sm))
    PercentageSelector(
        options = TradeViewModel.PERCENTAGES.map { it.first },
        selectedIndex = state.selectedPercent,
        onSelect = { onAction(TradeAction.Percent(it)) },
        enabled = state.price != null,
    )
    Spacer(Modifier.height(Spacing.sm))
    val screenHeight = LocalConfiguration.current.screenHeightDp
    NumericKeypad(
        onKey = { onAction(TradeAction.Key(it)) },
        onClear = { onAction(TradeAction.Clear) },
        keyHeight = when {
            screenHeight < 680 -> 40.dp
            screenHeight < 720 -> 44.dp
            else -> 54.dp
        },
    )
    Spacer(Modifier.height(if (screenHeight < 680) Spacing.sm else Spacing.md))
    MoPrimaryButton(
        text = when {
            state.confirmTrades -> if (isBuy) "Review buy" else "Review sell"
            else -> if (isBuy) "Buy BTC" else "Sell BTC"
        },
        onClick = { onAction(TradeAction.Submit) },
        enabled = state.canSubmit,
        tone = if (isBuy) MoButtonTone.Positive else MoButtonTone.Negative,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ReviewStep(state: TradeUiState, onAction: (TradeAction) -> Unit) {
    val isBuy = state.side == TradeSide.BUY
    Text(if (isBuy) "Confirm buy" else "Confirm sell", style = MoTheme.type.titleLarge, color = MoTheme.colors.textPrimary, modifier = Modifier.padding(top = Spacing.sm))
    Text("Review your simulated market order", style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
    Spacer(Modifier.height(Spacing.lg))
    MoCard(elevated = true) {
        state.reviewRows.forEachIndexed { i, (label, value) ->
            if (i == 4) MoDivider(Modifier.padding(vertical = Spacing.xs))
            KeyValueRow(label, value, emphasize = i == 3)
        }
    }
    Spacer(Modifier.height(Spacing.md))
    Text(
        "Market orders fill at the latest live price at the moment you confirm, which may differ slightly from this estimate. Virtual funds only.",
        style = MoTheme.type.bodySmall,
        color = MoTheme.colors.textTertiary,
    )
    state.marketBlockedMessage?.let {
        Spacer(Modifier.height(Spacing.sm))
        Text(it, style = MoTheme.type.bodySmall, color = MoTheme.colors.warning)
    }
    Spacer(Modifier.height(Spacing.xl))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        MoSecondaryButton("Edit", onClick = { onAction(TradeAction.BackToEdit) }, modifier = Modifier.weight(1f))
        MoPrimaryButton(
            text = if (isBuy) "Confirm buy" else "Confirm sell",
            onClick = { onAction(TradeAction.Confirm) },
            tone = if (isBuy) MoButtonTone.Positive else MoButtonTone.Negative,
            enabled = state.marketBlockedMessage == null,
            modifier = Modifier.weight(1.6f),
        )
    }
}

@Composable
private fun ProcessingStep(state: TradeUiState) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.huge)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = MoTheme.colors.primary, strokeWidth = 3.dp, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(Spacing.xl))
        Text("Executing order…", style = MoTheme.type.titleMedium, color = MoTheme.colors.textPrimary)
        Spacer(Modifier.height(Spacing.xs))
        Text(
            "Filling at the latest ${if (state.isSimulatedLabel()) "simulated " else ""}market price",
            style = MoTheme.type.bodySmall,
            color = MoTheme.colors.textSecondary,
        )
    }
}

private fun TradeUiState.isSimulatedLabel() = connection?.label?.startsWith("Demo") == true

@Composable
private fun SuccessStep(receipt: ReceiptUi, onDone: () -> Unit, onViewReceipt: (String) -> Unit) {
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = Spacing.lg)
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Assertive
                contentDescription = "Order filled. ${receipt.headline} for ${receipt.total}"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(Icons.Rounded.Check, tint = MoTheme.colors.onPrimary, background = MoTheme.colors.positive, size = 64.dp, modifier = Modifier.scale(scale.value))
        Spacer(Modifier.height(Spacing.lg))
        Text("Order filled", style = MoTheme.type.titleLarge, color = MoTheme.colors.textPrimary)
        Spacer(Modifier.height(Spacing.xs))
        Text(receipt.headline, style = MoTheme.numbers.medium, color = if (receipt.isBuy) MoTheme.colors.positive else MoTheme.colors.textPrimary)
        Text(receipt.total, style = MoTheme.numbers.body, color = MoTheme.colors.textSecondary)
    }
    Spacer(Modifier.height(Spacing.xl))
    MoCard(elevated = true) {
        receipt.rows.forEach { (label, value) -> KeyValueRow(label, value) }
    }
    Spacer(Modifier.height(Spacing.sm))
    Text("Simulated execution with virtual funds. No real order was placed.", style = MoTheme.type.bodySmall, color = MoTheme.colors.textTertiary)
    Spacer(Modifier.height(Spacing.xl))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        MoSecondaryButton("View receipt", onClick = { onViewReceipt(receipt.tradeId) }, modifier = Modifier.weight(1f))
        MoPrimaryButton("Done", onClick = onDone, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun FailureStep(step: TradeStep.Failure, onAction: (TradeAction) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xxl)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(Icons.Rounded.ErrorOutline, tint = MoTheme.colors.negative, background = MoTheme.colors.negativeMuted, size = 64.dp)
        Spacer(Modifier.height(Spacing.lg))
        Text(step.title, style = MoTheme.type.titleLarge, color = MoTheme.colors.textPrimary)
        Spacer(Modifier.height(Spacing.xs))
        Text(step.message, style = MoTheme.type.bodyMedium, color = MoTheme.colors.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Spacing.xs))
        Text("Your balances were not changed.", style = MoTheme.type.bodySmall, color = MoTheme.colors.textTertiary)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        MoSecondaryButton("Close", onClick = { onAction(TradeAction.Dismiss) }, modifier = Modifier.weight(1f))
        MoPrimaryButton("Edit order", onClick = { onAction(TradeAction.BackToEdit) }, modifier = Modifier.weight(1f))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151C25, heightDp = 820)
@Composable
private fun TradeSheetEditPreview() = MoMoneyTheme(darkTheme = true) {
    Box(Modifier.background(MoTheme.colors.surface)) {
        TradeSheetContent(
            state = TradeUiState(
                isOpen = true,
                input = "1000",
                displayAmount = "\$1,000",
                price = "\$94,250.00",
                connection = ConnectionUi("Demo feed · Live", StatusTone.Positive, true),
                available = "Available \$10,000.00",
                conversion = "≈ 0.01061007 BTC",
                canSubmit = true,
            ),
            onAction = {},
            onViewReceipt = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 760)
@Composable
private fun TradeSheetReceiptPreview() = MoMoneyTheme(darkTheme = false) {
    Box(Modifier.background(MoTheme.colors.surface)) {
        TradeSheetContent(
            state = TradeUiState(
                step = TradeStep.Success(
                    ReceiptUi(
                        tradeId = "MM-123456-001",
                        headline = "Bought 0.01061007 BTC",
                        total = "\$999.99",
                        isBuy = true,
                        rows = listOf("Execution price" to "\$94,250.00", "Order ID" to "MM-123456-001"),
                    ),
                ),
            ),
            onAction = {},
            onViewReceipt = {},
        )
    }
}

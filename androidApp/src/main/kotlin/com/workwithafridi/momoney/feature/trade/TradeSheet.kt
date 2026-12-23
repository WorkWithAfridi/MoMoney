package com.workwithafridi.momoney.feature.trade

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.workwithafridi.momoney.core.designsystem.theme.windowHeightDp
import com.workwithafridi.momoney.core.designsystem.component.IconBadge
import com.workwithafridi.momoney.core.designsystem.component.MoIconButton
import com.workwithafridi.momoney.core.designsystem.motion.RollingText
import com.workwithafridi.momoney.core.designsystem.motion.entrance
import com.workwithafridi.momoney.core.designsystem.theme.IconSize
import com.workwithafridi.momoney.core.designsystem.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val reduced = Motion.reduced
    AnimatedContent(
        targetState = state.step,
        contentKey = { it::class },
        transitionSpec = { stepTransform(initialState, targetState, reduced) },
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

/** Steps move forward to the left and back to the right; results rise in. Crossfade only under reduced motion. */
private fun stepTransform(from: TradeStep, to: TradeStep, reduced: Boolean): ContentTransform {
    if (reduced) return ContentTransform(fadeIn(tween(Motion.MICRO)), fadeOut(tween(Motion.MICRO)))
    val forward = to.order() > from.order()
    val enter = when (to) {
        is TradeStep.Success, is TradeStep.Failure ->
            fadeIn(Motion.medium()) + scaleIn(Motion.medium(), initialScale = 0.97f)
        TradeStep.Processing -> fadeIn(Motion.short())
        else -> fadeIn(Motion.medium()) + slideInHorizontally(Motion.medium()) { w -> if (forward) w / 6 else -w / 6 }
    }
    val exit = when (from) {
        TradeStep.Edit, TradeStep.Review ->
            fadeOut(Motion.micro()) + slideOutHorizontally(Motion.exit()) { w -> if (forward) -w / 10 else w / 10 }
        else -> fadeOut(Motion.micro())
    }
    return ContentTransform(enter, exit, sizeTransform = SizeTransform(clip = false) { _, _ -> tween(Motion.MEDIUM, easing = Motion.Standard) })
}

private fun TradeStep.order(): Int = when (this) {
    TradeStep.Edit -> 0
    TradeStep.Review -> 1
    TradeStep.Processing -> 2
    is TradeStep.Success, is TradeStep.Failure -> 3
}

@Composable
private fun EditStep(state: TradeUiState, onAction: (TradeAction) -> Unit) {
    val isBuy = state.side == TradeSide.BUY
    val reduced = Motion.reduced
    Row(verticalAlignment = Alignment.CenterVertically) {
        SegmentedSelector(
            options = TradeSide.entries,
            selected = state.side,
            onSelect = { onAction(TradeAction.SwitchSide(it)) },
            label = { if (it == TradeSide.BUY) "Buy" else "Sell" },
            modifier = Modifier.weight(1f),
            fillWidth = true,
        )
        Spacer(Modifier.width(Spacing.sm))
        MoIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Close",
            onClick = { onAction(TradeAction.Dismiss) },
            container = MoTheme.colors.surfaceElevated,
            tint = MoTheme.colors.textSecondary,
            size = 40.dp,
        )
    }
    Spacer(Modifier.height(Spacing.sm))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("BTC/USD", style = MoTheme.type.labelMedium, color = MoTheme.colors.textSecondary)
        Spacer(Modifier.width(Spacing.sm))
        RollingText(state.price ?: "—", style = MoTheme.numbers.small, color = MoTheme.colors.textPrimary)
        Spacer(Modifier.weight(1f))
        state.connection?.let { ConnectionIndicator(it.label, it.tone, it.pulsing) }
    }

    // Amount display. On short screens or with large fonts the caption is dropped visually
    // (kept for TalkBack) so the primary action stays above the fold.
    val heightDp = windowHeightDp()
    val fontScale = LocalDensity.current.fontScale
    val tight = heightDp < 680 || (heightDp < 760 && fontScale > 1.15f)
    val caption = if (isBuy) "You pay" else "You sell"
    Column(
        Modifier
            .fillMaxWidth()
            .padding(
                vertical = when {
                    tight -> Spacing.xs
                    heightDp < 720 -> Spacing.sm
                    else -> Spacing.lg
                },
            )
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                if (tight) contentDescription = caption
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!tight) {
            Text(caption, style = MoTheme.type.labelMedium, color = MoTheme.colors.textTertiary)
            Spacer(Modifier.height(Spacing.xs))
        }
        val amountColor by animateColorAsState(
            if (state.input.isEmpty()) MoTheme.colors.textTertiary else MoTheme.colors.textPrimary,
            Motion.micro(),
            label = "amountColor",
        )
        val amountSize by animateFloatAsState(
            if (state.displayAmount.length > 12 || windowHeightDp() < 680) 32f else 40f,
            Motion.short(),
            label = "amountSize",
        )
        // Typing lifts the new figure in from below; deleting drops it — a micro cue, never blocking input.
        AnimatedContent(
            targetState = state.displayAmount,
            transitionSpec = {
                if (reduced) ContentTransform(EnterTransition.None, ExitTransition.None)
                else {
                    val up = targetState.length >= initialState.length
                    ContentTransform(
                        fadeIn(tween(Motion.MICRO)) + slideInVertically(tween(Motion.MICRO + 30, easing = Motion.Emphasized)) { h -> if (up) h / 5 else -h / 5 },
                        fadeOut(tween(Motion.MICRO / 2)),
                        sizeTransform = SizeTransform(clip = false),
                    )
                }
            },
            label = "amount",
        ) { amount ->
            Text(
                amount,
                style = MoTheme.numbers.hero.copy(fontSize = amountSize.sp),
                color = amountColor,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(
            Modifier
                .clip(Radius.pill)
                .background(MoTheme.colors.surfaceElevated)
                .clickable(role = Role.Button, onClickLabel = "Switch input currency") { onAction(TradeAction.ToggleUnit) }
                .heightIn(min = 40.dp)
                .padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val swapTurn by animateFloatAsState(if (state.unit == AmountUnit.USD) 0f else 180f, Motion.short(), label = "swapTurn")
            Icon(
                Icons.Rounded.SwapVert,
                contentDescription = null,
                tint = MoTheme.colors.textPrimary,
                modifier = Modifier.size(IconSize.sm - 2.dp).graphicsLayer { rotationZ = swapTurn },
            )
            Spacer(Modifier.width(Spacing.xs))
            // The live estimate rolls only the digits that change as the price ticks or input grows.
            RollingText(
                state.conversion ?: if (state.unit == AmountUnit.USD) "Enter in BTC" else "Enter in USD",
                style = MoTheme.numbers.small,
                color = MoTheme.colors.textSecondary,
            )
        }
    }

    val message = state.marketBlockedMessage ?: state.validationMessage
    val messageColor = if (state.marketBlockedMessage != null) MoTheme.colors.warning else MoTheme.colors.negative
    if (!tight) {
        Text(state.available, style = MoTheme.numbers.small, color = MoTheme.colors.textSecondary)
        Spacer(Modifier.height(Spacing.xs))
    }
    // In the tight tier the message takes the "Available" line's place instead of adding a row.
    AnimatedContent(
        targetState = message,
        transitionSpec = { ContentTransform(fadeIn(Motion.short()), fadeOut(Motion.micro())) },
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        label = "validation",
    ) { text ->
        when {
            text != null -> Text(text, style = MoTheme.type.bodySmall, color = messageColor)
            tight -> Text(state.available, style = MoTheme.numbers.small, color = MoTheme.colors.textSecondary)
            else -> Text(" ", style = MoTheme.type.bodySmall)
        }
    }
    Spacer(Modifier.height(Spacing.sm))
    PercentageSelector(
        options = TradeViewModel.PERCENTAGES.map { it.first },
        selectedIndex = state.selectedPercent,
        onSelect = { onAction(TradeAction.Percent(it)) },
        enabled = state.price != null,
    )
    Spacer(Modifier.height(Spacing.sm))
    val screenHeight = windowHeightDp()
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
        tone = MoButtonTone.Primary,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ReviewStep(state: TradeUiState, onAction: (TradeAction) -> Unit) {
    val isBuy = state.side == TradeSide.BUY
    Text(if (isBuy) "Confirm buy" else "Confirm sell", style = MoTheme.type.titleLarge, color = MoTheme.colors.textPrimary, modifier = Modifier.padding(top = Spacing.sm))
    Text("Review your simulated market order", style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
    Spacer(Modifier.height(Spacing.lg))
    MoCard(elevated = true, modifier = Modifier.entrance(0)) {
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
            tone = MoButtonTone.Primary,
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
        CircularProgressIndicator(
            color = MoTheme.colors.primary,
            trackColor = MoTheme.colors.surfaceHighlight,
            strokeWidth = 4.dp,
            strokeCap = StrokeCap.Round,
            modifier = Modifier.size(52.dp),
        )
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
        SuccessMark()
        Spacer(Modifier.height(Spacing.lg))
        Text("Order filled", style = MoTheme.type.titleLarge, color = MoTheme.colors.textPrimary, modifier = Modifier.entrance(1))
        Spacer(Modifier.height(Spacing.xs))
        Text(
            receipt.headline,
            style = MoTheme.numbers.medium,
            color = if (receipt.isBuy) MoTheme.colors.positive else MoTheme.colors.textPrimary,
            modifier = Modifier.entrance(2),
        )
        Text(receipt.total, style = MoTheme.numbers.body, color = MoTheme.colors.textSecondary, modifier = Modifier.entrance(2))
    }
    Spacer(Modifier.height(Spacing.xl))
    MoCard(elevated = true, modifier = Modifier.entrance(3)) {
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

/**
 * Success mark: a soft green disc settles in, then the check draws itself. Purely decorative —
 * the receipt below is already rendered and actionable while it plays.
 */
@Composable
private fun SuccessMark(size: Dp = 68.dp) {
    val reduced = Motion.reduced
    val disc = remember { Animatable(if (reduced) 1f else 0.6f) }
    val stroke = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduced) return@LaunchedEffect
        launch { disc.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
        delay(Motion.MICRO.toLong())
        stroke.animateTo(1f, tween(Motion.MEDIUM, easing = Motion.Emphasized))
    }
    val fill = MoTheme.colors.positiveAccent
    val ink = Palette.Ink
    Canvas(Modifier.size(size).clearAndSetSemantics { }) {
        val s = disc.value
        drawCircle(fill.copy(alpha = 0.18f), radius = this.size.minDimension / 2f * s)
        drawCircle(fill, radius = this.size.minDimension / 2f * 0.72f * s)
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.36f, h * 0.51f)
            lineTo(w * 0.46f, h * 0.61f)
            lineTo(w * 0.65f, h * 0.41f)
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val partial = Path()
        measure.getSegment(0f, measure.length * stroke.value, partial, true)
        drawPath(partial, ink, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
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
        IconBadge(Icons.Rounded.ErrorOutline, tint = MoTheme.colors.negative, background = MoTheme.colors.negativeMuted, size = 64.dp, modifier = Modifier.entrance(0))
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

@Preview(showBackground = true, backgroundColor = 0xFF1C1E1C, heightDp = 820)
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

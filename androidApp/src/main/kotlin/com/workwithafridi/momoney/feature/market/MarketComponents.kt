package com.workwithafridi.momoney.feature.market

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import com.workwithafridi.momoney.core.designsystem.component.MoTag
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.chart.CandleChart
import com.workwithafridi.momoney.core.designsystem.chart.ChartCandle
import com.workwithafridi.momoney.core.designsystem.chart.ChartMode
import com.workwithafridi.momoney.core.designsystem.component.AmountText
import com.workwithafridi.momoney.core.designsystem.component.AssetIcon
import com.workwithafridi.momoney.core.designsystem.component.ErrorState
import com.workwithafridi.momoney.core.designsystem.component.PriceChangeIndicator
import com.workwithafridi.momoney.core.designsystem.component.SegmentedSelector
import com.workwithafridi.momoney.core.designsystem.component.SegmentedStyle
import com.workwithafridi.momoney.core.designsystem.component.SimulatedBadge
import com.workwithafridi.momoney.core.designsystem.component.Skeleton
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.ui.DateFormats
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.TradingPair
import java.util.Locale

/**
 * Price block of the market module: "Bitcoin · BTC/USD" label, live price as the focal figure
 * (rolling digits + brief trend tint on ticks) and the 24h change.
 */
@Composable
fun MarketPriceHeader(state: MarketUiState, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AssetIcon(isBitcoin = true, size = 24.dp)
            Spacer(Modifier.width(Spacing.sm))
            Text(
                "${TradingPair.ASSET_NAME} · ${TradingPair.DISPLAY_NAME}",
                style = MoTheme.type.labelMedium,
                color = MoTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.isSimulated) SimulatedBadge()
        }
        Spacer(Modifier.height(Spacing.md))
        AnimatedContent(
            targetState = state.price == null,
            transitionSpec = { fadeIn(Motion.medium()) togetherWith fadeOut(Motion.micro()) },
            label = "priceReveal",
        ) { missing ->
            if (missing) {
                Column {
                    if (state.isLoading) {
                        Skeleton(width = 220.dp, height = 40.dp, shape = Radius.sm)
                        Spacer(Modifier.height(Spacing.sm))
                        Skeleton(width = 140.dp, height = 22.dp, shape = Radius.pill)
                    } else {
                        Text("—", style = MoTheme.numbers.hero, color = MoTheme.colors.textTertiary)
                        Text("Price unavailable", style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
                    }
                }
            } else {
                Column {
                    AmountText(
                        state.price ?: "",
                        style = MoTheme.numbers.hero,
                        color = if (state.canTrade) MoTheme.colors.textPrimary else MoTheme.colors.textSecondary,
                        flashTrend = state.priceTrend,
                        roll = true,
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    if (state.change != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PriceChangeIndicator(state.change, state.changePercent, state.changeTrend, filled = false)
                            Spacer(Modifier.width(Spacing.sm))
                            Text("24h", style = MoTheme.type.labelMedium, color = MoTheme.colors.textTertiary)
                        }
                    }
                }
            }
        }
    }
}

/** Chart timeframes: plain labels with a soft pill gliding behind the selection. */
@Composable
fun TimeframeSelector(
    selected: CandleInterval,
    onSelect: (CandleInterval) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    SegmentedSelector(
        options = CandleInterval.entries,
        selected = selected,
        onSelect = onSelect,
        label = { it.label },
        modifier = modifier,
        fillWidth = fillWidth,
        style = SegmentedStyle.Subtle,
    )
}

/** Chart area handling loading, error and ready states with a soft crossfade. */
@Composable
fun ChartArea(
    chart: ChartUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    mode: ChartMode = ChartMode.Compact,
) {
    AnimatedContent(
        targetState = chart,
        contentKey = { it::class },
        transitionSpec = { (fadeIn(Motion.medium()) + scaleIn(Motion.medium(), initialScale = 0.99f)) togetherWith fadeOut(Motion.micro()) },
        modifier = modifier,
        label = "chart",
    ) { state ->
        when (state) {
            ChartUiState.Loading -> ChartSkeleton()
            is ChartUiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ErrorState("Chart unavailable", state.message, onRetry = onRetry, modifier = Modifier.widthIn(max = 360.dp))
            }
            is ChartUiState.Ready -> Box(Modifier.fillMaxSize()) {
                CandleChart(
                    data = state.data,
                    mode = mode,
                    modifier = Modifier.fillMaxSize(),
                    priceLabel = ::axisPrice,
                    timeLabel = { DateFormats.chartAxis(it, state.data.intervalMillis) },
                    crosshairLabel = ::ohlcLabel,
                )
                // Honest labelling: these candles are not freshly fetched.
                if (state.isCached) {
                    MoTag(
                        "Cached candles",
                        color = MoTheme.colors.warning,
                        background = MoTheme.colors.warningMuted,
                        icon = Icons.Rounded.CloudOff,
                        modifier = Modifier.align(Alignment.TopStart).padding(Spacing.sm),
                    )
                }
            }
        }
    }
}

/** Candle-shaped placeholder that echoes the chart it stands in for. */
@Composable
private fun ChartSkeleton() {
    Row(
        Modifier
            .fillMaxSize()
            .padding(top = Spacing.xxl, bottom = Spacing.xl, end = 58.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        val heights = listOf(0.32f, 0.46f, 0.38f, 0.52f, 0.62f, 0.48f, 0.58f, 0.72f, 0.56f, 0.68f, 0.82f, 0.66f, 0.54f, 0.64f)
        heights.forEach { h ->
            Skeleton(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(h),
                height = Dp.Unspecified,
                shape = Radius.xs,
            )
        }
    }
}

/** Axis labels: whole dollars keep the axis narrow. */
fun axisPrice(value: Float): String = String.format(Locale.US, "%,.0f", value)

fun ohlcLabel(c: ChartCandle): String = String.format(
    Locale.US,
    "O %,.2f   H %,.2f   L %,.2f   C %,.2f",
    c.open, c.high, c.low, c.close,
)

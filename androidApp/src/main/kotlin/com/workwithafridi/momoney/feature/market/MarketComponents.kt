package com.workwithafridi.momoney.feature.market

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.workwithafridi.momoney.core.designsystem.component.SimulatedBadge
import com.workwithafridi.momoney.core.designsystem.component.Skeleton
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.ui.DateFormats
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.TradingPair
import java.util.Locale

/** BTC/USD price header: pair, big price, 24h change, simulated marker. */
@Composable
fun MarketPriceHeader(state: MarketUiState, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AssetIcon(isBitcoin = true, size = 28.dp)
            Spacer(Modifier.width(Spacing.sm))
            Text(TradingPair.ASSET_NAME, style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
            Spacer(Modifier.width(Spacing.xs))
            Text(TradingPair.DISPLAY_NAME, style = MoTheme.type.bodySmall, color = MoTheme.colors.textTertiary)
            Spacer(Modifier.weight(1f))
            if (state.isSimulated) SimulatedBadge()
        }
        Spacer(Modifier.height(Spacing.md))
        if (state.price == null) {
            if (state.isLoading) {
                Skeleton(width = 220.dp, height = 40.dp)
                Spacer(Modifier.height(Spacing.sm))
                Skeleton(width = 140.dp, height = 20.dp)
            } else {
                Text("—", style = MoTheme.numbers.hero, color = MoTheme.colors.textTertiary)
                Text("Price unavailable", style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
            }
        } else {
            AmountText(
                state.price,
                style = MoTheme.numbers.hero,
                color = if (state.canTrade) MoTheme.colors.textPrimary else MoTheme.colors.textSecondary,
                flashTrend = state.priceTrend,
            )
            Spacer(Modifier.height(Spacing.xs))
            if (state.change != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PriceChangeIndicator(state.change, state.changePercent, state.changeTrend)
                    Spacer(Modifier.width(Spacing.sm))
                    Text("24h", style = MoTheme.type.labelMedium, color = MoTheme.colors.textTertiary)
                }
            }
        }
    }
}

@Composable
fun TimeframeSelector(selected: CandleInterval, onSelect: (CandleInterval) -> Unit, modifier: Modifier = Modifier) {
    SegmentedSelector(
        options = CandleInterval.entries,
        selected = selected,
        onSelect = onSelect,
        label = { it.label },
        modifier = modifier,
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
        transitionSpec = { fadeIn(Motion.medium()) togetherWith fadeOut(Motion.short()) },
        modifier = modifier,
        label = "chart",
    ) { state ->
        when (state) {
            ChartUiState.Loading -> ChartSkeleton()
            is ChartUiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ErrorState("Chart unavailable", state.message, onRetry = onRetry)
            }
            is ChartUiState.Ready -> CandleChart(
                data = state.data,
                mode = mode,
                modifier = Modifier.fillMaxSize(),
                priceLabel = ::axisPrice,
                timeLabel = { DateFormats.chartAxis(it, state.data.intervalMillis) },
                crosshairLabel = ::ohlcLabel,
            )
        }
    }
}

@Composable
private fun ChartSkeleton() {
    Row(
        Modifier
            .fillMaxSize()
            .padding(top = Spacing.xxl, bottom = Spacing.xl, end = 62.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        val heights = listOf(0.4f, 0.55f, 0.35f, 0.6f, 0.7f, 0.5f, 0.65f, 0.8f, 0.6f, 0.75f, 0.9f, 0.7f, 0.55f, 0.68f)
        heights.forEach { h ->
            Skeleton(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(h),
                height = Dp.Unspecified,
            )
        }
    }
}

/** Axis labels: whole dollars keep the axis narrow. */
fun axisPrice(value: Float): String = String.format(Locale.US, "%,.0f", value)

fun ohlcLabel(c: ChartCandle): String = String.format(
    Locale.US,
    "O %,.2f  H %,.2f  L %,.2f  C %,.2f",
    c.open, c.high, c.low, c.close,
)

package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CurrencyBitcoin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import kotlinx.coroutines.delay

enum class Trend { Up, Down, Flat }

@Composable
fun Trend.color(): Color = when (this) {
    Trend.Up -> MoTheme.colors.positive
    Trend.Down -> MoTheme.colors.negative
    Trend.Flat -> MoTheme.colors.textSecondary
}

/** Tabular financial value. Optionally flashes its trend color briefly when the value changes. */
@Composable
fun AmountText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MoTheme.numbers.body,
    color: Color = MoTheme.colors.textPrimary,
    flashTrend: Trend? = null,
) {
    var flashing by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (flashTrend != null && flashTrend != Trend.Flat) {
            flashing = true
            delay(450)
            flashing = false
        }
    }
    val target = if (flashing && flashTrend != null) flashTrend.color() else color
    val animated by animateColorAsState(target, animationSpec = tween(300), label = "amountFlash")
    Text(text, modifier = modifier, style = style, color = animated, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** "+$123.45 (+1.20%)" pill with direction icon. Direction is also conveyed in text for accessibility. */
@Composable
fun PriceChangeIndicator(
    change: String,
    percent: String?,
    trend: Trend,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
) {
    val color = trend.color()
    val bg = when (trend) {
        Trend.Up -> MoTheme.colors.positiveMuted
        Trend.Down -> MoTheme.colors.negativeMuted
        Trend.Flat -> MoTheme.colors.surfaceElevated
    }
    val direction = when (trend) { Trend.Up -> "up"; Trend.Down -> "down"; Trend.Flat -> "unchanged" }
    Row(
        modifier = modifier
            .clip(Radius.pill)
            .then(if (filled) Modifier.background(bg) else Modifier)
            .padding(horizontal = if (filled) Spacing.sm else 0.dp, vertical = Spacing.xs)
            .semantics(mergeDescendants = true) { contentDescription = "$direction $change ${percent ?: ""}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (trend != Trend.Flat) {
            Icon(
                if (trend == Trend.Up) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(Spacing.xs))
        }
        Text(
            if (percent != null) "$change  $percent" else change,
            style = MoTheme.numbers.small,
            color = color,
        )
    }
}

/** Overview balance tile, e.g. "Available USD". */
@Composable
fun BalanceTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector = Icons.Rounded.AccountBalanceWallet,
    accent: Color = MoTheme.colors.primary,
) {
    MoCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.sm))
            Text(label, style = MoTheme.type.labelMedium, color = MoTheme.colors.textSecondary, maxLines = 1)
        }
        Spacer(Modifier.height(Spacing.sm))
        AmountText(value, style = MoTheme.numbers.medium)
        if (supporting != null) {
            Spacer(Modifier.height(Spacing.xxs))
            Text(supporting, style = MoTheme.numbers.small, color = MoTheme.colors.textSecondary, maxLines = 1)
        }
    }
}

/** A wallet/asset row card: icon, name, quantity and value. */
@Composable
fun AssetCard(
    name: String,
    symbol: String,
    quantity: String,
    value: String,
    modifier: Modifier = Modifier,
    isBitcoin: Boolean = false,
    change: String? = null,
    trend: Trend = Trend.Flat,
    onClick: (() -> Unit)? = null,
) {
    MoCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AssetIcon(isBitcoin)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(name, style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
                Text(quantity, style = MoTheme.numbers.small, color = MoTheme.colors.textSecondary)
            }
            Column(horizontalAlignment = Alignment.End) {
                AmountText(value, style = MoTheme.numbers.body)
                if (change != null) Text(change, style = MoTheme.numbers.small, color = trend.color())
                else Text(symbol, style = MoTheme.type.labelSmall, color = MoTheme.colors.textTertiary)
            }
        }
    }
}

@Composable
fun AssetIcon(isBitcoin: Boolean, size: androidx.compose.ui.unit.Dp = 40.dp) {
    if (isBitcoin) {
        IconBadge(Icons.Rounded.CurrencyBitcoin, tint = MoTheme.colors.onBitcoin, background = MoTheme.colors.bitcoin, size = size)
    } else {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(MoTheme.colors.primaryMuted),
            contentAlignment = Alignment.Center,
        ) {
            Text("$", style = MoTheme.numbers.medium, color = MoTheme.colors.primary)
        }
    }
}

/** Two-segment allocation bar with legend. [btcFraction] in 0..1. */
@Composable
fun AllocationBar(
    btcFraction: Float,
    btcLabel: String,
    usdLabel: String,
    modifier: Modifier = Modifier,
) {
    val btcColor = MoTheme.colors.bitcoin
    val usdColor = MoTheme.colors.cash
    val track = MoTheme.colors.surfaceElevated
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = "Allocation: Bitcoin $btcLabel, US dollars $usdLabel" }) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(10.dp),
        ) {
            val gap = if (btcFraction in 0.001f..0.999f) 3.dp.toPx() else 0f
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = radius)
            val btcWidth = (size.width - gap) * btcFraction.coerceIn(0f, 1f)
            if (btcWidth > 0f) drawRoundRect(btcColor, size = Size(btcWidth, size.height), cornerRadius = radius)
            val usdWidth = size.width - btcWidth - gap
            if (usdWidth > 0f) drawRoundRect(usdColor, topLeft = Offset(btcWidth + gap, 0f), size = Size(usdWidth, size.height), cornerRadius = radius)
        }
        Spacer(Modifier.height(Spacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            LegendItem(btcColor, "Bitcoin", btcLabel)
            LegendItem(usdColor, "Cash (USD)", usdLabel)
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(Spacing.sm))
        Text(label, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
        Spacer(Modifier.width(Spacing.xs))
        Text(value, style = MoTheme.numbers.small, color = MoTheme.colors.textPrimary)
    }
}

/** Compact label + value stat used in the market statistics grid. */
@Composable
fun StatItem(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = MoTheme.colors.textPrimary) {
    Column(modifier.padding(vertical = Spacing.xs)) {
        Text(label, style = MoTheme.type.labelSmall, color = MoTheme.colors.textTertiary)
        Spacer(Modifier.height(Spacing.xxs))
        Text(value, style = MoTheme.numbers.small, color = valueColor, maxLines = 1)
    }
}

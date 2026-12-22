package com.workwithafridi.momoney.core.designsystem.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.designsystem.theme.TabularNumbers
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Presentation-only candle (floats are fine for geometry; accounting never uses these). */
@Immutable
data class ChartCandle(
    val openTime: Long,
    val open: Float,
    val high: Float,
    val low: Float,
    val close: Float,
    val volume: Float,
    val closed: Boolean,
) {
    val bullish: Boolean get() = close >= open
}

@Immutable
data class ChartData(val candles: List<ChartCandle>, val intervalMillis: Long)

enum class ChartMode {
    /** Embedded: horizontal drag scrubs the crosshair; vertical scroll passes through. */
    Compact,

    /** Full screen: pinch to zoom, drag to pan, long-press to inspect. */
    Expanded,
}

/**
 * Original Compose Canvas candlestick renderer with price/time axes, last-price marker,
 * crosshair with OHLC readout, optional volume, and pan/zoom in expanded mode.
 */
@Composable
fun CandleChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    mode: ChartMode = ChartMode.Compact,
    showVolume: Boolean = mode == ChartMode.Expanded,
    priceLabel: (Float) -> String,
    timeLabel: (Long) -> String,
    crosshairLabel: (ChartCandle) -> String,
) {
    val colors = MoTheme.colors
    val axisWidthPx = with(LocalDensity.current) { 62.dp.toPx() }
    val measurer = rememberTextMeasurer()
    val axisStyle = MoTheme.numbers.small.copy(fontSize = 11.sp, lineHeight = 14.sp, color = colors.textTertiary)
    val tagStyle = MoTheme.numbers.small.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = colors.surface)
    val candles = data.candles
    val defaultVisible = if (mode == ChartMode.Compact) 56f else 90f

    var visibleCount by remember(mode) { mutableFloatStateOf(defaultVisible) }
    var scrollOffset by remember(mode) { mutableFloatStateOf(0f) } // candles hidden on the right
    var crosshairX by remember { mutableStateOf<Float?>(null) }
    var plotWidthPx by remember { mutableFloatStateOf(1f) }

    val count = visibleCount.coerceIn(20f, max(20f, candles.size.toFloat()))
    val maxOffset = max(0f, candles.size - count)
    val offset = scrollOffset.coerceIn(0f, maxOffset)
    val endIndex = candles.size - offset // exclusive (fractional)
    val startIndex = max(0f, endIndex - count)
    val visible = if (candles.isEmpty()) emptyList()
    else candles.subList(floor(startIndex).toInt().coerceIn(0, candles.size), ceil(endIndex).toInt().coerceIn(0, candles.size))

    val selected: ChartCandle? = crosshairX?.let { x ->
        if (visible.isEmpty()) null
        else {
            val slot = plotWidthPx / count
            val idx = floor(startIndex + x / slot).toInt().coerceIn(0, candles.lastIndex)
            candles[idx]
        }
    }

    val gestures = when (mode) {
        ChartMode.Compact -> Modifier
            .pointerInput(candles.size) {
                detectTapGestures(onTap = { pos -> crosshairX = if (crosshairX == null) pos.x else null })
            }
            .pointerInput(candles.size) {
                detectHorizontalDragGestures(
                    onDragStart = { crosshairX = it.x },
                    onDragEnd = { crosshairX = null },
                    onDragCancel = { crosshairX = null },
                    onHorizontalDrag = { change, _ -> crosshairX = change.position.x.coerceIn(0f, plotWidthPx - 1f) },
                )
            }
        ChartMode.Expanded -> Modifier
            .pointerInput(candles.size) {
                detectTapGestures(onTap = { crosshairX = null })
            }
            .pointerInput(candles.size) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { crosshairX = it.x },
                    onDragEnd = { crosshairX = null },
                    onDragCancel = { crosshairX = null },
                    onDrag = { change, _ -> crosshairX = change.position.x.coerceIn(0f, plotWidthPx - 1f) },
                )
            }
            .pointerInput(candles.size) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (crosshairX != null) return@detectTransformGestures
                    val newCount = (visibleCount / zoom).coerceIn(20f, max(20f, candles.size.toFloat()))
                    visibleCount = newCount
                    val slot = plotWidthPx / newCount
                    scrollOffset = (scrollOffset + pan.x / slot).coerceIn(0f, max(0f, candles.size - newCount))
                }
            }
    }

    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { plotWidthPx = (it.width - axisWidthPx).coerceAtLeast(1f) }
                .then(gestures)
                .semantics {
                    val last = candles.lastOrNull()
                    contentDescription = if (last == null) "Price chart, no data"
                    else "Candlestick chart, ${candles.size} candles. Latest close ${priceLabel(last.close)}"
                },
        ) {
            if (visible.isEmpty()) return@Canvas
            val axisWidth = 62.dp.toPx()
            val timeAxisHeight = 18.dp.toPx()
            val plotW = size.width - axisWidth
            val chartBottom = size.height - timeAxisHeight
            val volumeHeight = if (showVolume) chartBottom * 0.16f else 0f
            val priceBottom = chartBottom - volumeHeight - if (showVolume) 6.dp.toPx() else 0f
            val priceTop = 8.dp.toPx()

            var low = visible.minOf { it.low }
            var high = visible.maxOf { it.high }
            if (high - low < 1e-3f) { high += 1f; low -= 1f }
            val pad = (high - low) * 0.08f
            low -= pad; high += pad
            fun y(price: Float) = priceTop + (high - price) / (high - low) * (priceBottom - priceTop)

            val slot = plotW / count
            val bodyW = max(1.5f, slot * 0.68f)
            val firstVisibleIndex = floor(startIndex).toInt()
            val shift = (startIndex - firstVisibleIndex) * slot

            // Grid + price axis labels on "nice" round steps (1, 2, 2.5, 5 × 10^n)
            val step = niceStep((high - low) / 4f)
            var tick = ceil(low / step) * step
            while (tick <= high) {
                val gy = y(tick)
                if (gy in priceTop..priceBottom) {
                    drawLine(colors.chartGrid, Offset(0f, gy), Offset(plotW, gy), strokeWidth = 1f)
                    drawAxisText(measurer, priceLabel(tick), axisStyle, Offset(plotW + 6.dp.toPx(), gy), centerVertically = true)
                }
                tick += step
            }

            // Time labels
            val labelEvery = max(1, (visible.size / 4.0).roundToInt())
            visible.forEachIndexed { i, c ->
                if ((firstVisibleIndex + i) % labelEvery == 0) {
                    val cx = i * slot - shift + slot / 2
                    if (cx in 16.dp.toPx()..(plotW - 16.dp.toPx())) {
                        val layout = measurer.measure(timeLabel(c.openTime), axisStyle)
                        drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, chartBottom + 3.dp.toPx()))
                    }
                }
            }

            // Volume
            if (showVolume) {
                val maxVol = visible.maxOf { it.volume }.coerceAtLeast(1e-6f)
                visible.forEachIndexed { i, c ->
                    val cx = i * slot - shift + slot / 2
                    val h = c.volume / maxVol * volumeHeight
                    val color = (if (c.bullish) colors.positiveAccent else colors.negativeAccent).copy(alpha = 0.28f)
                    drawRect(color, Offset(cx - bodyW / 2, chartBottom - h), Size(bodyW, h))
                }
            }

            // Candles
            clipRectSafe(plotW, chartBottom) {
                visible.forEachIndexed { i, c ->
                    val cx = i * slot - shift + slot / 2
                    val color = if (c.bullish) colors.positiveAccent else colors.negativeAccent
                    drawLine(color, Offset(cx, y(c.high)), Offset(cx, y(c.low)), strokeWidth = max(1f, 1.dp.toPx()))
                    val top = y(max(c.open, c.close))
                    val bottom = y(min(c.open, c.close))
                    drawRect(color, Offset(cx - bodyW / 2, top), Size(bodyW, max(1.dp.toPx(), bottom - top)))
                }
            }

            // Last price marker (always the latest candle, even if scrolled away)
            val last = candles.last()
            val lastColor = if (last.bullish) colors.positiveAccent else colors.negativeAccent
            val ly = y(last.close).coerceIn(priceTop, priceBottom)
            drawLine(lastColor.copy(alpha = 0.7f), Offset(0f, ly), Offset(plotW, ly), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            drawTag(measurer, priceLabel(last.close), tagStyle, lastColor, Offset(plotW + 2.dp.toPx(), ly))

            // Crosshair
            val cross = crosshairX
            if (cross != null && selected != null) {
                val idx = candles.indexOf(selected)
                val cx = (idx - startIndex) * slot + slot / 2
                drawLine(colors.textSecondary.copy(alpha = 0.6f), Offset(cx, 0f), Offset(cx, chartBottom), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
                val sy = y(selected.close)
                drawLine(colors.textSecondary.copy(alpha = 0.6f), Offset(0f, sy), Offset(plotW, sy), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
                drawTag(measurer, priceLabel(selected.close), tagStyle, colors.textSecondary, Offset(plotW + 2.dp.toPx(), sy))
            }
        }

        if (selected != null) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(Spacing.xs)
                    .clip(Radius.sm)
                    .background(colors.surfaceElevated.copy(alpha = 0.94f))
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            ) {
                Text(crosshairLabel(selected), style = MoTheme.numbers.small.copy(fontSize = 11.sp), color = colors.textPrimary)
                Spacer(Modifier.width(Spacing.xs))
            }
        }
    }
}

private inline fun DrawScope.clipRectSafe(width: Float, height: Float, block: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    drawContext.canvas.clipRect(0f, 0f, width, height)
    block()
    drawContext.canvas.restore()
}

private fun DrawScope.drawAxisText(measurer: TextMeasurer, text: String, style: TextStyle, at: Offset, centerVertically: Boolean) {
    val layout = measurer.measure(text, style)
    val top = if (centerVertically) at.y - layout.size.height / 2f else at.y
    drawText(layout, topLeft = Offset(at.x, top.coerceIn(0f, size.height - layout.size.height)))
}

private fun DrawScope.drawTag(measurer: TextMeasurer, text: String, style: TextStyle, color: Color, at: Offset) {
    val layout = measurer.measure(text, style)
    val padH = 4.dp.toPx()
    val padV = 2.dp.toPx()
    val h = layout.size.height + padV * 2
    val top = (at.y - h / 2).coerceIn(0f, size.height - h)
    drawRoundRect(
        color,
        topLeft = Offset(at.x, top),
        size = Size(layout.size.width + padH * 2, h),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
    )
    drawText(layout, topLeft = Offset(at.x + padH, top + padV))
}

private fun niceStep(raw: Float): Float {
    if (raw <= 0f) return 1f
    val exponent = floor(kotlin.math.log10(raw))
    val base = Math.pow(10.0, exponent.toDouble()).toFloat()
    val fraction = raw / base
    val nice = when {
        fraction <= 1f -> 1f
        fraction <= 2f -> 2f
        fraction <= 2.5f -> 2.5f
        fraction <= 5f -> 5f
        else -> 10f
    }
    return nice * base
}

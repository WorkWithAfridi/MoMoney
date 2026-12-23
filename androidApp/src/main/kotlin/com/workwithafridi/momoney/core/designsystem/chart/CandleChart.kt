package com.workwithafridi.momoney.core.designsystem.chart

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workwithafridi.momoney.core.designsystem.theme.Border
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Presentation-only OHLCV candle (floats are fine for geometry; accounting never uses these).
 * Shape mirrors an exchange kline (open time, OHLC, volume, closed flag), so REST history and
 * streamed candle updates map onto it directly.
 */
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

private const val MIN_VISIBLE = 12f

/**
 * Original Compose Canvas candlestick (K-line) renderer: rounded bodies and wicks, dashed grid,
 * right price axis, last-price pill, crosshair with OHLC readout, optional volume, pan/zoom in
 * expanded mode. All per-frame animation (reveal, range easing) is read in the draw phase.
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
    val axisWidthDp = 58.dp
    val axisWidthPx = with(LocalDensity.current) { axisWidthDp.toPx() }
    val measurer = rememberTextMeasurer()
    val axisStyle = MoTheme.numbers.small.copy(fontSize = 11.sp, lineHeight = 14.sp, color = colors.textTertiary)
    val tagStyle = MoTheme.numbers.small.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = com.workwithafridi.momoney.core.designsystem.theme.Palette.Ink) // ink reads on both accents (≥5:1)
    val crossTagStyle = tagStyle.copy(color = colors.onPrimary)
    val candles = data.candles
    val defaultVisible = if (mode == ChartMode.Compact) 40f else 80f
    val reduced = Motion.reduced

    var visibleCount by remember(mode) { mutableFloatStateOf(defaultVisible) }
    var scrollOffset by remember(mode) { mutableFloatStateOf(0f) } // candles hidden on the right
    var crosshairX by remember { mutableStateOf<Float?>(null) }
    var plotWidthPx by remember { mutableFloatStateOf(1f) }

    // One-shot reveal per series (interval); live ticks never replay it.
    val reveal = remember(data.intervalMillis) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(data.intervalMillis) { reveal.animateTo(1f, tween(Motion.LONG + Motion.SHORT, easing = Motion.Emphasized)) }

    val count = visibleCount.coerceIn(MIN_VISIBLE, max(MIN_VISIBLE, candles.size.toFloat()))
    val maxOffset = max(0f, candles.size - count)
    val offset = scrollOffset.coerceIn(0f, maxOffset)
    val endIndex = candles.size - offset // exclusive (fractional)
    val startIndex = max(0f, endIndex - count)
    val visible = if (candles.isEmpty()) emptyList()
    else candles.subList(floor(startIndex).toInt().coerceIn(0, candles.size), ceil(endIndex).toInt().coerceIn(0, candles.size))

    // Price range, eased so a new high/low on a tick glides instead of snapping the whole chart.
    var rawLow = visible.minOfOrNull { it.low } ?: 0f
    var rawHigh = visible.maxOfOrNull { it.high } ?: 1f
    if (rawHigh - rawLow < 1e-3f) { rawHigh += 1f; rawLow -= 1f }
    val pad = (rawHigh - rawLow) * 0.1f
    val rangeSpec = if (reduced || crosshairX != null) tween<Float>(0) else tween(Motion.SHORT, easing = Motion.Standard)
    val low by animateFloatAsState(rawLow - pad, rangeSpec, label = "chartLow")
    val high by animateFloatAsState(rawHigh + pad, rangeSpec, label = "chartHigh")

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
                detectTapGestures(onTap = { pos -> crosshairX = if (crosshairX == null) pos.x.coerceIn(0f, plotWidthPx - 1f) else null })
            }
            .pointerInput(candles.size) {
                detectHorizontalDragGestures(
                    onDragStart = { crosshairX = it.x.coerceIn(0f, plotWidthPx - 1f) },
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
                    onDragStart = { crosshairX = it.x.coerceIn(0f, plotWidthPx - 1f) },
                    onDragEnd = { crosshairX = null },
                    onDragCancel = { crosshairX = null },
                    onDrag = { change, _ -> crosshairX = change.position.x.coerceIn(0f, plotWidthPx - 1f) },
                )
            }
            .pointerInput(candles.size) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (crosshairX != null) return@detectTransformGestures
                    val newCount = (visibleCount / zoom).coerceIn(MIN_VISIBLE, max(MIN_VISIBLE, candles.size.toFloat()))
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
            val axisWidth = axisWidthDp.toPx()
            val timeAxisHeight = 20.dp.toPx()
            val plotW = size.width - axisWidth
            val chartBottom = size.height - timeAxisHeight
            val volumeHeight = if (showVolume) chartBottom * 0.16f else 0f
            val priceBottom = chartBottom - volumeHeight - if (showVolume) 8.dp.toPx() else 0f
            val priceTop = 10.dp.toPx()
            fun y(price: Float) = priceTop + (high - price) / (high - low) * (priceBottom - priceTop)

            val slot = plotW / count
            val bodyW = max(2f, slot * 0.62f)
            val bodyRadius = CornerRadius(min(bodyW * 0.3f, 2.5.dp.toPx()))
            val wickW = max(1f, min(1.5.dp.toPx(), bodyW * 0.3f))
            val firstVisibleIndex = floor(startIndex).toInt()
            val shift = (startIndex - firstVisibleIndex) * slot
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx()))

            // Dashed grid + right price axis on "nice" round steps (1, 2, 2.5, 5 × 10^n)
            val step = niceStep((high - low) / 4f)
            // Axis labels that would sit under the last-price pill are skipped (grid line stays).
            val tagY = candles.lastOrNull()?.let { y(it.close).coerceIn(priceTop, priceBottom) }
            val tagClearance = 24.dp.toPx() // half the pill plus half a label, with breathing room
            var tick = ceil(low / step) * step
            while (tick <= high) {
                val gy = y(tick)
                if (gy in priceTop..priceBottom) {
                    drawLine(colors.chartGrid, Offset(0f, gy), Offset(plotW, gy), strokeWidth = Border.hairline.toPx(), pathEffect = dash)
                    if (tagY == null || abs(gy - tagY) > tagClearance) {
                        drawAxisText(measurer, priceLabel(tick), axisStyle, Offset(plotW + 8.dp.toPx(), gy))
                    }
                }
                tick += step
            }

            // Time labels
            val labelEvery = max(1, (visible.size / 4.0).roundToInt())
            visible.forEachIndexed { i, c ->
                if ((firstVisibleIndex + i) % labelEvery == 0) {
                    val cx = i * slot - shift + slot / 2
                    if (cx in 18.dp.toPx()..(plotW - 18.dp.toPx())) {
                        val layout = measurer.measure(timeLabel(c.openTime), axisStyle)
                        drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, chartBottom + 5.dp.toPx()))
                    }
                }
            }

            val r = reveal.value
            val n = visible.size.coerceAtLeast(1)
            // Left-to-right wave: each candle grows from its body midpoint.
            fun progressOf(i: Int): Float = ((r * 1.5f) - (i.toFloat() / n) * 0.5f).coerceIn(0f, 1f)
            val dimOthers = selected != null

            // Volume
            if (showVolume) {
                val maxVol = visible.maxOf { it.volume }.coerceAtLeast(1e-6f)
                visible.forEachIndexed { i, c ->
                    val cx = i * slot - shift + slot / 2
                    val h = c.volume / maxVol * volumeHeight * progressOf(i)
                    val base = if (c.bullish) colors.positiveAccent else colors.negativeAccent
                    val alpha = if (dimOthers && c != selected) 0.12f else 0.28f
                    drawRoundRect(base.copy(alpha = alpha), Offset(cx - bodyW / 2, chartBottom - h), Size(bodyW, h), cornerRadius = bodyRadius)
                }
            }

            // Candles
            clipRectSafe(plotW, chartBottom) {
                visible.forEachIndexed { i, c ->
                    val p = progressOf(i)
                    if (p <= 0f) return@forEachIndexed
                    val cx = i * slot - shift + slot / 2
                    val base = if (c.bullish) colors.positiveAccent else colors.negativeAccent
                    val color = if (dimOthers && c != selected) base.copy(alpha = 0.35f) else base
                    val mid = y((c.open + c.close) / 2f)
                    fun grow(py: Float) = mid + (py - mid) * p
                    drawLine(color, Offset(cx, grow(y(c.high))), Offset(cx, grow(y(c.low))), strokeWidth = wickW, cap = StrokeCap.Round)
                    val top = grow(y(max(c.open, c.close)))
                    val bottom = grow(y(min(c.open, c.close)))
                    drawRoundRect(color, Offset(cx - bodyW / 2, top), Size(bodyW, max(1.5.dp.toPx(), bottom - top)), cornerRadius = bodyRadius)
                }
            }

            // Last price marker: dashed guide + pill tag (always the latest candle, even if scrolled away)
            val last = candles.last()
            val lastColor = if (last.bullish) colors.positiveAccent else colors.negativeAccent
            val ly = y(last.close).coerceIn(priceTop, priceBottom)
            drawLine(lastColor.copy(alpha = 0.6f * r), Offset(0f, ly), Offset(plotW, ly), strokeWidth = Border.hairline.toPx(), pathEffect = dash)
            drawPill(measurer, priceLabel(last.close), tagStyle, lastColor, Offset(plotW + 4.dp.toPx(), ly))

            // Crosshair
            val cross = crosshairX
            if (cross != null && selected != null) {
                val idx = candles.indexOf(selected)
                val cx = (idx - startIndex) * slot + slot / 2
                val guide = colors.textTertiary.copy(alpha = 0.7f)
                drawLine(guide, Offset(cx, 0f), Offset(cx, chartBottom), strokeWidth = Border.hairline.toPx())
                val sy = y(selected.close)
                drawLine(guide, Offset(0f, sy), Offset(plotW, sy), strokeWidth = Border.hairline.toPx(), pathEffect = dash)
                drawCircle(colors.surface, radius = 5.dp.toPx(), center = Offset(cx, sy))
                drawCircle(colors.textPrimary, radius = 3.dp.toPx(), center = Offset(cx, sy))
                drawPill(measurer, priceLabel(selected.close), crossTagStyle, colors.primary, Offset(plotW + 4.dp.toPx(), sy))
            }
        }

        // OHLC readout appears/disappears softly while inspecting.
        AnimatedVisibility(
            visible = selected != null,
            enter = fadeIn(Motion.micro()) + scaleIn(Motion.short(), initialScale = 0.96f),
            exit = fadeOut(Motion.micro()) + scaleOut(Motion.micro(), targetScale = 0.96f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(Spacing.xs),
        ) {
            val lastSelected = remember { mutableStateOf<ChartCandle?>(null) }
            if (selected != null) lastSelected.value = selected
            lastSelected.value?.let { candle ->
                Text(
                    crosshairLabel(candle),
                    style = MoTheme.numbers.small.copy(fontSize = 11.sp, lineHeight = 14.sp),
                    color = colors.textPrimary,
                    modifier = Modifier
                        .clip(Radius.pill)
                        .background(colors.surface.copy(alpha = 0.96f))
                        .border(Border.hairline, colors.divider, Radius.pill)
                        .padding(horizontal = Spacing.md, vertical = Spacing.xs + 2.dp),
                )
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

private fun DrawScope.drawAxisText(measurer: TextMeasurer, text: String, style: TextStyle, at: Offset) {
    val layout = measurer.measure(text, style)
    val top = at.y - layout.size.height / 2f
    drawText(layout, topLeft = Offset(at.x, top.coerceIn(0f, size.height - layout.size.height)))
}

/** Fully rounded price tag centered vertically on [at].y. */
private fun DrawScope.drawPill(measurer: TextMeasurer, text: String, style: TextStyle, color: Color, at: Offset) {
    val layout = measurer.measure(text, style)
    val padH = 7.dp.toPx()
    val padV = 3.dp.toPx()
    val h = layout.size.height + padV * 2
    val w = (layout.size.width + padH * 2).coerceAtMost(size.width - at.x)
    val top = (at.y - h / 2).coerceIn(0f, size.height - h)
    drawRoundRect(color, topLeft = Offset(at.x, top), size = Size(w, h), cornerRadius = CornerRadius(h / 2))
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

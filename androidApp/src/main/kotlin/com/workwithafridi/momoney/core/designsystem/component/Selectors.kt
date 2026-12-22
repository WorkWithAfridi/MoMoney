package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.motion.pressScale
import com.workwithafridi.momoney.core.designsystem.theme.MinTouchTarget
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

enum class SegmentedStyle {
    /** Tonal pill track with a white sliding thumb (filters, theme, buy/sell). */
    Track,

    /** No track; a soft tonal pill glides behind the selected label (chart timeframes). */
    Subtle,
}

/**
 * Pill segmented control. The selection indicator slides between options with a settle spring;
 * each option is a proper selectable with a ≥42dp target inside a 48dp row.
 */
@Composable
fun <T> SegmentedSelector(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
    enabled: Boolean = true,
    style: SegmentedStyle = SegmentedStyle.Track,
) {
    val colors = MoTheme.colors
    val bounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() } // index -> (x, width) px
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val indicatorX = remember { Animatable(0f) }
    val indicatorW = remember { Animatable(0f) }
    val reduced = Motion.reduced
    val target = bounds[selectedIndex]
    LaunchedEffect(target) {
        val (x, w) = target ?: return@LaunchedEffect
        if (indicatorW.value == 0f || reduced) {
            indicatorX.snapTo(x); indicatorW.snapTo(w)
        } else {
            coroutineScope {
                launch { indicatorX.animateTo(x, Motion.settle()) }
                launch { indicatorW.animateTo(w, Motion.settle()) }
            }
        }
    }
    val trackPadding = if (style == SegmentedStyle.Track) 4.dp else 0.dp
    val indicatorColor = if (style == SegmentedStyle.Track) colors.surface else colors.surfaceElevated

    Box(
        modifier = modifier
            .clip(Radius.pill)
            .then(if (style == SegmentedStyle.Track) Modifier.background(colors.surfaceElevated) else Modifier)
            .padding(trackPadding)
            .drawBehind {
                // Read animation values at draw time only: sliding never recomposes the options.
                val w = indicatorW.value
                if (w > 0f) drawRoundRect(
                    indicatorColor,
                    topLeft = Offset(indicatorX.value, 0f),
                    size = Size(w, size.height),
                    cornerRadius = CornerRadius(size.height / 2f),
                )
            },
    ) {
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = if (fillWidth) Arrangement.SpaceBetween else Arrangement.spacedBy(2.dp),
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = index == selectedIndex
                val fg by animateColorAsState(
                    when {
                        !enabled -> colors.textTertiary
                        isSelected -> colors.textPrimary
                        else -> colors.textSecondary
                    },
                    animationSpec = Motion.short(),
                    label = "segmentFg",
                )
                Box(
                    modifier = Modifier
                        .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                        .heightIn(min = MinTouchTarget - 6.dp)
                        .onPlaced { bounds[index] = it.positionInParent().x to it.size.width.toFloat() }
                        .clip(Radius.pill)
                        .selectable(selected = isSelected, enabled = enabled, role = Role.Tab, onClick = { onSelect(option) })
                        .padding(horizontal = Spacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(option),
                        style = MoTheme.type.labelMedium.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                        color = fg,
                    )
                }
            }
        }
    }
}

/** Percentage shortcuts (25%, 50%, 75%, Max). The chosen chip fills with ink and pops slightly. */
@Composable
fun PercentageSelector(
    options: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    enabled: Boolean = true,
) {
    val colors = MoTheme.colors
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        options.forEachIndexed { index, text ->
            val isSelected = index == selectedIndex
            val bg by animateColorAsState(if (isSelected) colors.primary else colors.surfaceElevated, Motion.short(), label = "pctBg")
            val fg by animateColorAsState(
                when {
                    !enabled -> colors.textTertiary
                    isSelected -> colors.onPrimary
                    else -> colors.textPrimary
                },
                Motion.short(),
                label = "pctFg",
            )
            val pop by animateFloatAsState(if (isSelected && !Motion.reduced) 1.04f else 1f, Motion.press(), label = "pctPop")
            val interaction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .pressScale(interaction, pressedScale = 0.95f)
                    .graphicsLayer { scaleX = pop; scaleY = pop }
                    .heightIn(min = 40.dp)
                    .clip(Radius.pill)
                    .background(bg)
                    .selectable(
                        selected = isSelected,
                        enabled = enabled,
                        role = Role.Button,
                        interactionSource = interaction,
                        indication = androidx.compose.material3.ripple(),
                        onClick = { onSelect(index) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(text, style = MoTheme.type.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = fg)
            }
        }
    }
}

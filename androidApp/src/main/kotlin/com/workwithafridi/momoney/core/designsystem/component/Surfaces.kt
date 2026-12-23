package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workwithafridi.momoney.core.designsystem.motion.pressScale
import com.workwithafridi.momoney.core.designsystem.theme.Border
import com.workwithafridi.momoney.core.designsystem.theme.IconSize
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/**
 * The Studio module: a borderless rounded surface sitting on the warm canvas. Depth comes from
 * tone alone. [elevated] uses the tonal fill (for a module nested inside a sheet or card);
 * [bordered] adds a hairline where two equal surfaces would otherwise merge.
 */
@Composable
fun MoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    elevated: Boolean = false,
    bordered: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(Spacing.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MoTheme.colors
    val shape = Radius.lg
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.pressScale(interaction, pressedScale = 0.985f) else Modifier)
            .clip(shape)
            .background(if (elevated) colors.surfaceElevated else colors.surface)
            .then(if (bordered) Modifier.border(Border.hairline, colors.divider, shape) else Modifier)
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
                else Modifier,
            )
            .padding(contentPadding),
        content = content,
    )
}

/** Section title in the display face with an optional trailing text action. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MoTheme.type.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp),
            color = MoTheme.colors.textPrimary,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (action != null && onAction != null) MoTextButton(action, onAction, color = MoTheme.colors.textSecondary)
    }
}

@Composable
fun MoDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = Border.hairline, color = MoTheme.colors.divider)
}

/** Circular tinted icon badge used in list items and headers. */
@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    background: Color,
    modifier: Modifier = Modifier,
    size: Dp = IconSize.badge,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.48f))
    }
}

/** Small sentence-case status/label pill, e.g. "Demo feed". */
@Composable
fun MoTag(text: String, color: Color, background: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier = modifier
            .clip(Radius.pill)
            .background(background)
            .padding(horizontal = Spacing.md - 2.dp, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(IconSize.xs))
            Spacer(Modifier.width(Spacing.xs))
        }
        Text(text, style = MoTheme.type.labelMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = color, maxLines = 1)
    }
}

/**
 * Label/value line used in receipts, stats and details. Label and value share one line when
 * both fit; otherwise the label stacks above the value so neither is squeezed into a sliver
 * (long values, narrow screens, large font scales).
 */
@Composable
fun KeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MoTheme.colors.textPrimary,
    emphasize: Boolean = false,
) {
    val base = if (emphasize) MoTheme.numbers.medium else MoTheme.numbers.body
    Layout(
        content = {
            Text(label, style = MoTheme.type.bodyMedium, color = MoTheme.colors.textSecondary)
            Text(
                value,
                // Money uses U+2212 for minus, so an ASCII hyphen means words or IDs ("on-device",
                // "MM-DEMO-1"); tabular spacing would open wide gaps around it there.
                style = if ('-' in value) base.copy(fontFeatureSettings = "lnum") else base,
                color = valueColor,
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm + 2.dp)
            .semantics(mergeDescendants = true) {},
    ) { measurables, constraints ->
        val labelMeasurable = measurables[0]
        val valueMeasurable = measurables[1]
        val width = constraints.maxWidth
        val gap = Spacing.md.roundToPx()
        val labelWidth = labelMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        val valueWidth = valueMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        val loose = Constraints(maxWidth = width)

        if (labelWidth + gap + valueWidth <= width) {
            val labelPlaceable = labelMeasurable.measure(loose)
            val valuePlaceable = valueMeasurable.measure(Constraints(maxWidth = width - labelPlaceable.width - gap))
            val height = maxOf(labelPlaceable.height, valuePlaceable.height)
            layout(width, height) {
                labelPlaceable.placeRelative(0, (height - labelPlaceable.height) / 2)
                valuePlaceable.placeRelative(width - valuePlaceable.width, (height - valuePlaceable.height) / 2)
            }
        } else {
            val labelPlaceable = labelMeasurable.measure(loose)
            val valuePlaceable = valueMeasurable.measure(loose)
            val stackGap = Spacing.xs.roundToPx()
            layout(width, labelPlaceable.height + stackGap + valuePlaceable.height) {
                labelPlaceable.placeRelative(0, 0)
                valuePlaceable.placeRelative(0, labelPlaceable.height + stackGap)
            }
        }
    }
}

@Composable
fun ScreenColumnSpacer() = Spacer(Modifier.size(Spacing.lg))

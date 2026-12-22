package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.IconSize
import com.workwithafridi.momoney.core.designsystem.theme.MinTouchTarget
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

enum class StatusTone { Positive, Warning, Negative, Neutral }

/** Text-safe tone color. */
@Composable
fun StatusTone.color(): Color = when (this) {
    StatusTone.Positive -> MoTheme.colors.positive
    StatusTone.Warning -> MoTheme.colors.warning
    StatusTone.Negative -> MoTheme.colors.negative
    StatusTone.Neutral -> MoTheme.colors.textSecondary
}

/** Graphic tone color for dots and indicators. */
@Composable
fun StatusTone.accentColor(): Color = when (this) {
    StatusTone.Positive -> MoTheme.colors.positiveAccent
    StatusTone.Warning -> MoTheme.colors.warningAccent
    StatusTone.Negative -> MoTheme.colors.negativeAccent
    StatusTone.Neutral -> MoTheme.colors.textTertiary
}

@Composable
fun StatusTone.mutedColor(): Color = when (this) {
    StatusTone.Positive -> MoTheme.colors.positiveMuted
    StatusTone.Warning -> MoTheme.colors.warningMuted
    StatusTone.Negative -> MoTheme.colors.negativeMuted
    StatusTone.Neutral -> MoTheme.colors.surfaceElevated
}

/**
 * Status dot. While live it emits a soft expanding halo (drawn, so no recomposition per frame);
 * static under reduced motion.
 */
@Composable
fun StatusDot(tone: StatusTone, pulsing: Boolean, modifier: Modifier = Modifier) {
    val color by animateColorAsState(tone.accentColor(), Motion.short(), label = "dotColor")
    val animate = pulsing && !Motion.reduced
    val halo = if (animate) {
        val transition = rememberInfiniteTransition(label = "dot")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = Motion.Standard), RepeatMode.Restart),
            label = "dotHalo",
        )
    } else null
    Canvas(modifier.size(12.dp)) {
        val r = 3.5.dp.toPx()
        halo?.let {
            val p = it.value
            drawCircle(color.copy(alpha = 0.35f * (1f - p)), radius = r + (size.minDimension / 2f - r) * p)
        }
        drawCircle(color, radius = r)
    }
}

/**
 * Market connection pill, e.g. "● Demo feed · Live". Color and label transition when the
 * connection state changes. Tappable to open diagnostics.
 */
@Composable
fun ConnectionIndicator(
    label: String,
    tone: StatusTone,
    pulsing: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val bg by animateColorAsState(tone.mutedColor(), Motion.short(), label = "connBg")
    val fg by animateColorAsState(tone.color(), Motion.short(), label = "connFg")
    Row(
        modifier = modifier
            .heightIn(min = MinTouchTarget)
            .clip(Radius.pill)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open connection diagnostics", onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.xs)
            .semantics(mergeDescendants = true) {
                contentDescription = "Market connection: $label"
                liveRegion = LiveRegionMode.Polite
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .clip(Radius.pill)
                .background(bg)
                .padding(start = Spacing.sm, end = Spacing.md, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(tone, pulsing)
            Spacer(Modifier.width(Spacing.xs + 2.dp))
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    (slideInVertically(Motion.short()) { it / 2 } + fadeIn(Motion.short()))
                        .togetherWith(slideOutVertically(Motion.exit()) { -it / 2 } + fadeOut(Motion.micro()))
                },
                label = "connLabel",
            ) { text ->
                Text(text, style = MoTheme.type.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
            }
        }
    }
}

/** Persistent marker that the app uses virtual money (and, in this build, simulated prices). */
@Composable
fun SimulatedBadge(text: String = "Simulated data", modifier: Modifier = Modifier) {
    MoTag(text, color = MoTheme.colors.warning, background = MoTheme.colors.warningMuted, modifier = modifier, icon = Icons.Rounded.Science)
}

/** Inline banner for stale / offline conditions. */
@Composable
fun StatusBanner(
    title: String,
    message: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    icon: ImageVector = if (tone == StatusTone.Negative) Icons.Rounded.CloudOff else Icons.Rounded.Schedule,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val bg by animateColorAsState(tone.mutedColor(), Motion.short(), label = "bannerBg")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(Radius.lg)
            .background(bg)
            .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.md, bottom = Spacing.md)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(Radius.pill)
                .background(MoTheme.colors.surface.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tone.color(), modifier = Modifier.size(IconSize.sm))
        }
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
            Text(message, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
        }
        if (actionLabel != null && onAction != null) MoTextButton(actionLabel, onAction, color = MoTheme.colors.textPrimary)
    }
}

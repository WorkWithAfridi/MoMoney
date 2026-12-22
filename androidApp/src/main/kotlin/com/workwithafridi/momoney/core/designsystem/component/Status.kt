package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.MinTouchTarget
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

enum class StatusTone { Positive, Warning, Negative, Neutral }

@Composable
fun StatusTone.color(): Color = when (this) {
    StatusTone.Positive -> MoTheme.colors.positive
    StatusTone.Warning -> MoTheme.colors.warning
    StatusTone.Negative -> MoTheme.colors.negative
    StatusTone.Neutral -> MoTheme.colors.textSecondary
}

@Composable
fun StatusTone.mutedColor(): Color = when (this) {
    StatusTone.Positive -> MoTheme.colors.positiveMuted
    StatusTone.Warning -> MoTheme.colors.warningMuted
    StatusTone.Negative -> MoTheme.colors.negativeMuted
    StatusTone.Neutral -> MoTheme.colors.surfaceElevated
}

/** Dot that gently pulses while live. */
@Composable
fun StatusDot(tone: StatusTone, pulsing: Boolean, modifier: Modifier = Modifier) {
    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "dot")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "dotAlpha",
        )
        a
    } else 1f
    Box(
        modifier
            .size(8.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(tone.color()),
    )
}

/** Market connection pill, e.g. "● Demo feed · Live". Tappable to open diagnostics. */
@Composable
fun ConnectionIndicator(
    label: String,
    tone: StatusTone,
    pulsing: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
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
                .background(tone.mutedColor())
                .padding(horizontal = Spacing.md, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(tone, pulsing)
            Spacer(Modifier.width(Spacing.sm))
            Text(label, style = MoTheme.type.labelMedium, color = tone.color(), maxLines = 1)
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(Radius.md)
            .background(tone.mutedColor())
            .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.md, bottom = Spacing.md)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tone.color(), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.md))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(title, style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
            Text(message, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
        }
        if (actionLabel != null && onAction != null) MoTextButton(actionLabel, onAction, color = tone.color())
    }
}

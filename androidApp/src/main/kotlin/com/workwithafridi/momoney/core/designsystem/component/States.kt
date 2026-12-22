package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.motion.entrance
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/**
 * Placeholder block with a slow, soft shimmer. The sweep is drawn (not recomposed) each frame,
 * and becomes a static tone under reduced motion.
 */
@Composable
fun Skeleton(
    modifier: Modifier = Modifier,
    width: Dp? = null,
    height: Dp = 16.dp,
    shape: Shape = Radius.xs,
) {
    val base = MoTheme.colors.surfaceElevated
    val highlight = MoTheme.colors.surfaceHighlight
    val sizeModifier = when {
        width != null -> Modifier.size(width, height)
        height == Dp.Unspecified -> Modifier
        else -> Modifier.fillMaxWidth().height(height)
    }
    val shimmer = if (Motion.reduced) null else {
        val transition = rememberInfiniteTransition(label = "skeleton")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
            label = "shimmer",
        )
    }
    Box(
        modifier
            .then(sizeModifier)
            .clip(shape)
            .background(base)
            .drawBehind {
                val p = shimmer?.value ?: return@drawBehind
                val band = size.width.coerceAtLeast(240f)
                val x = -band + p * (size.width + band * 2)
                drawRect(Brush.linearGradient(listOf(base, highlight, base), start = Offset(x, 0f), end = Offset(x + band, 0f)))
            }
            .semantics { contentDescription = "Loading" },
    )
}

/** Calm, monochrome empty state that eases in when it appears. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xxl, vertical = Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconBadge(icon, tint = MoTheme.colors.textPrimary, background = MoTheme.colors.surface, size = 72.dp, modifier = Modifier.entrance(0))
        Spacer(Modifier.height(Spacing.xl))
        Text(
            title,
            style = MoTheme.type.titleLarge,
            color = MoTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.entrance(1),
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            message,
            style = MoTheme.type.bodyMedium,
            color = MoTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .entrance(2),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Spacing.xl))
            MoPrimaryButton(actionLabel, onAction, modifier = Modifier.entrance(3))
        }
    }
}

@Composable
fun ErrorState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "Try again",
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconBadge(Icons.Rounded.ErrorOutline, tint = MoTheme.colors.negative, background = MoTheme.colors.negativeMuted, size = 48.dp)
        Spacer(Modifier.height(Spacing.md))
        Text(title, style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Spacing.xs))
        Text(message, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary, textAlign = TextAlign.Center)
        if (onRetry != null) {
            Spacer(Modifier.height(Spacing.lg))
            MoSecondaryButton(retryLabel, onRetry, leadingIcon = Icons.Rounded.Refresh)
        }
    }
}

package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.motion.pressScale
import com.workwithafridi.momoney.core.designsystem.theme.IconSize
import com.workwithafridi.momoney.core.designsystem.theme.MinTouchTarget
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/**
 * Button tones. Primary actions are monochrome (ink on light, paper on dark); color is reserved
 * for meaning: [Negative] for destructive confirmations only. [Positive] is kept as an alias of
 * [Primary] so trade CTAs stay calm and consistent.
 */
enum class MoButtonTone { Primary, Positive, Negative, Neutral }

private val ButtonHeight = 54.dp

@Composable
fun MoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: MoButtonTone = MoButtonTone.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val colors = MoTheme.colors
    val (container, content) = when (tone) {
        MoButtonTone.Primary, MoButtonTone.Positive -> colors.primary to colors.onPrimary
        MoButtonTone.Negative -> colors.negative to colors.onNegative
        MoButtonTone.Neutral -> colors.surfaceHighlight to colors.textPrimary
    }
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier
            .pressScale(interaction)
            .defaultMinSize(minHeight = ButtonHeight),
        shape = Radius.pill,
        interactionSource = interaction,
        contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.md),
        elevation = null,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = if (loading) container else colors.surfaceHighlight,
            disabledContentColor = if (loading) content else colors.textTertiary,
        ),
    ) {
        ButtonContent(text, leadingIcon, loading, content)
    }
}

/** Tonal pill: secondary actions next to a primary (e.g. "Sell" beside "Buy", "Cancel"). */
@Composable
fun MoSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentColor: Color = MoTheme.colors.textPrimary,
) {
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .pressScale(interaction)
            .defaultMinSize(minHeight = ButtonHeight),
        shape = Radius.pill,
        interactionSource = interaction,
        elevation = null,
        contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.md),
        colors = ButtonDefaults.buttonColors(
            containerColor = MoTheme.colors.surfaceHighlight,
            contentColor = contentColor,
            disabledContainerColor = MoTheme.colors.surfaceElevated,
            disabledContentColor = MoTheme.colors.textTertiary,
        ),
    ) {
        ButtonContent(text, leadingIcon, loading = false, contentColor)
    }
}

@Composable
fun MoTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MoTheme.colors.textPrimary) {
    TextButton(onClick = onClick, modifier = modifier.defaultMinSize(minHeight = MinTouchTarget), shape = Radius.pill) {
        Text(text, style = MoTheme.type.labelLarge, color = color)
    }
}

/**
 * Circular icon action (e.g. expand chart, back). [tonal] draws a soft filled circle, matching
 * the round utility buttons of the Studio language; the touch target is always ≥48dp.
 */
@Composable
fun MoIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tonal: Boolean = true,
    size: Dp = 44.dp,
    tint: Color = MoTheme.colors.textPrimary,
    container: Color = MoTheme.colors.surface,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(MinTouchTarget.coerceAtLeast(size))
            .pressScale(interaction, pressedScale = 0.92f)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(bounded = true), role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .then(if (tonal) Modifier.background(container) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(IconSize.sm + 2.dp))
        }
    }
}

@Composable
private fun ButtonContent(text: String, icon: ImageVector?, loading: Boolean, color: Color) {
    AnimatedContent(
        targetState = loading,
        transitionSpec = { fadeIn(Motion.short()) togetherWith fadeOut(Motion.micro()) },
        label = "buttonContent",
    ) { isLoading ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = color)
                Spacer(Modifier.width(Spacing.sm))
            } else if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize.sm + 2.dp))
                Spacer(Modifier.width(Spacing.sm))
            }
            Text(text, style = MoTheme.type.labelLarge)
        }
    }
}

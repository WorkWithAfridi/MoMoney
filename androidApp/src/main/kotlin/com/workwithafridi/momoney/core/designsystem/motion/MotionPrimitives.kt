package com.workwithafridi.momoney.core.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import kotlinx.coroutines.delay

/**
 * Subtle press feedback: scales the element down while [interactionSource] is pressed.
 * Reads state inside `graphicsLayer`, so pressing never recomposes the content.
 */
@Composable
fun Modifier.pressScale(interactionSource: InteractionSource, pressedScale: Float = 0.97f): Modifier {
    if (Motion.reduced) return this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, Motion.press(), label = "pressScale")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * One-shot entrance: fades in and rises a few dp, staggered by [index]. Plays once per
 * composition of the element (not on recomposition), so live ticks never restart it.
 */
@Composable
fun Modifier.entrance(index: Int = 0, offsetDp: Int = 12): Modifier {
    if (Motion.reduced) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index * Motion.STAGGER).toLong())
        progress.animateTo(1f, tween(Motion.MEDIUM, easing = Motion.Emphasized))
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * offsetDp.dp.toPx()
    }
}

/** Direction for [RollingText]: digits roll up for increases and down for decreases. */
enum class RollDirection { Up, Down, None }

/**
 * Animated financial value: only the characters that change roll vertically, so a ticking
 * price reads as motion in the last digits while the rest of the figure stays still.
 * Requires a tabular-figure [style] so widths never jump. Exposes the full value to TalkBack.
 */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = MoTheme.colors.textPrimary,
    direction: RollDirection = RollDirection.Up,
) {
    if (Motion.reduced || direction == RollDirection.None) {
        Text(text, modifier = modifier, style = style, color = color, maxLines = 1)
        return
    }
    Row(
        modifier.clearAndSetSemantics { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Index from the end so integer-part growth (e.g. 9,999 → 10,000) keeps decimals aligned.
        text.forEachIndexed { i, char ->
            val keyFromEnd = text.length - i
            androidx.compose.runtime.key(keyFromEnd) {
                AnimatedContent(
                    targetState = char,
                    transitionSpec = { rollTransform(direction) },
                    label = "roll",
                ) { c -> Text(c.toString(), style = style, color = color, maxLines = 1) }
            }
        }
    }
}

private fun rollTransform(direction: RollDirection): ContentTransform {
    val sign = if (direction == RollDirection.Down) -1 else 1
    return ContentTransform(
        targetContentEnter = slideInVertically(tween(Motion.SHORT, easing = Motion.Emphasized)) { it * sign / 2 } + fadeIn(tween(Motion.SHORT)),
        initialContentExit = slideOutVertically(tween(Motion.SHORT, easing = Motion.Exit)) { -it * sign / 2 } + fadeOut(tween(Motion.MICRO)),
        sizeTransform = SizeTransform(clip = true),
    )
}

/** Animated 0..1 fraction (allocation bars, progress). Starts from 0 on first show for a gentle fill. */
@Composable
fun animatedFraction(target: Float, label: String = "fraction"): Float {
    if (Motion.reduced) return target
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) { anim.animateTo(target, Motion.settle()) }
    return anim.value
}

package com.workwithafridi.momoney.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 4dp-based spacing scale. */
@Immutable
object Spacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
    val huge: Dp = 48.dp

    /** Horizontal padding of screen content. */
    val screen: Dp = 20.dp
}

@Immutable
object Radius {
    val xs = RoundedCornerShape(8.dp)
    val sm = RoundedCornerShape(12.dp)
    val md = RoundedCornerShape(16.dp)
    val lg = RoundedCornerShape(22.dp)
    val xl = RoundedCornerShape(28.dp)
    val pill = RoundedCornerShape(percent = 50)

    /** Raw corner values for Canvas drawing. */
    val cardDp: Dp = 22.dp
    val sheetDp: Dp = 30.dp
}

/** Hairline borders: used sparingly, mainly to separate white cards from the canvas in light theme. */
@Immutable
object Border {
    val hairline: Dp = 1.dp
    val emphasis: Dp = 1.5.dp
}

/** Icon sizes. */
@Immutable
object IconSize {
    val xs: Dp = 14.dp
    val sm: Dp = 18.dp
    val md: Dp = 22.dp
    val lg: Dp = 28.dp
    val badge: Dp = 40.dp
}

/** Depth comes from tone (white on warm canvas) with almost no shadow. */
@Immutable
object Elevation {
    val none: Dp = 0.dp
    val raised: Dp = 1.dp
    val overlay: Dp = 8.dp
}

/** Minimum interactive size (accessibility). */
val MinTouchTarget: Dp = 48.dp

/** Restrained motion: short durations, standard emphasized easing. */
object Motion {
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Standard = CubicBezierEasing(0.2f, 0f, 0.2f, 1f)
    const val SHORT = 150
    const val MEDIUM = 260
    const val LONG = 420

    fun <T> short(): FiniteAnimationSpec<T> = tween(SHORT, easing = Standard)
    fun <T> medium(): FiniteAnimationSpec<T> = tween(MEDIUM, easing = Emphasized)
    fun <T> long(): FiniteAnimationSpec<T> = tween(LONG, easing = Emphasized)
}

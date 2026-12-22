package com.workwithafridi.momoney.core.designsystem.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * MoMoney motion tokens. Motion communicates state (a value changed, a step advanced, a sheet
 * arrived), never decorates. Four tiers:
 *
 * | Tier | Duration | Use |
 * |---|---|---|
 * | [MICRO] | 120 ms | press feedback, toggles, color flashes |
 * | [SHORT] | 200 ms | component state changes, selectors, crossfades |
 * | [MEDIUM] | 300 ms | screen and sheet transitions, content reveals |
 * | [LONG] | 420 ms | the brief brand moment on launch, success marks |
 *
 * Every helper honors reduced motion ([LocalReducedMotion]); nothing waits on an animation to
 * initialize the app or execute a trade.
 */
object Motion {
    const val MICRO = 120
    const val SHORT = 200
    const val MEDIUM = 300
    const val LONG = 420

    /** Delay between items in a staggered entrance. */
    const val STAGGER = 40

    /** Standard: on-screen movement and state changes. */
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Emphasized decelerate: elements entering. */
    val Emphasized: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Emphasized accelerate: elements leaving. */
    val Exit: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    fun <T> micro(): FiniteAnimationSpec<T> = tween(MICRO, easing = Standard)
    fun <T> short(): FiniteAnimationSpec<T> = tween(SHORT, easing = Standard)
    fun <T> medium(): FiniteAnimationSpec<T> = tween(MEDIUM, easing = Emphasized)
    fun <T> long(): FiniteAnimationSpec<T> = tween(LONG, easing = Emphasized)
    fun <T> exit(): FiniteAnimationSpec<T> = tween(SHORT, easing = Exit)

    /** Tactile press/release spring (slightly bouncy, settles fast). */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)

    /** Indicators and fills that move to a new position (selectors, allocation bars). */
    fun <T> settle(): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    /** Returns [spec], or an instant snap when the user has asked for reduced motion. */
    @Composable
    @ReadOnlyComposable
    fun <T> orSnap(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (LocalReducedMotion.current) snap() else spec

    /** True when system animations are disabled ("Remove animations" / animator scale 0). */
    val reduced: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
}

/** Whether to minimize motion. Provided by [MoMoneyTheme]. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Reads the system animator duration scale once per composition of the theme. */
@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

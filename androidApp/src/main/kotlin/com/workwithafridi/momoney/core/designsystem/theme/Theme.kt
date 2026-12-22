package com.workwithafridi.momoney.core.designsystem.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import com.workwithafridi.momoney.domain.model.ThemePreference

private fun MoMoneyColors.toMaterial(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryMuted,
        onPrimaryContainer = primary,
        secondary = textSecondary,
        onSecondary = background,
        secondaryContainer = surfaceHighlight,
        onSecondaryContainer = textPrimary,
        tertiary = warning,
        background = background,
        onBackground = textPrimary,
        surface = background,
        onSurface = textPrimary,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceElevated,
        surfaceContainerHighest = surfaceHighlight,
        surfaceBright = surfaceElevated,
        inverseSurface = textPrimary,
        inverseOnSurface = background,
        inversePrimary = primary,
        error = negative,
        onError = onNegative,
        errorContainer = negativeMuted,
        onErrorContainer = negative,
        outline = outline,
        outlineVariant = divider,
        scrim = scrim,
    )
}

private val MoMoneyShapes = Shapes(
    extraSmall = Radius.xs,
    small = Radius.sm,
    medium = Radius.md,
    large = Radius.lg,
    extraLarge = Radius.xl,
)

private fun blend(a: MoMoneyColors, b: MoMoneyColors, t: Float): MoMoneyColors {
    fun c(x: Color, y: Color) = lerp(x, y, t)
    return MoMoneyColors(
        background = c(a.background, b.background),
        surface = c(a.surface, b.surface),
        surfaceElevated = c(a.surfaceElevated, b.surfaceElevated),
        surfaceHighlight = c(a.surfaceHighlight, b.surfaceHighlight),
        primary = c(a.primary, b.primary),
        onPrimary = c(a.onPrimary, b.onPrimary),
        primaryMuted = c(a.primaryMuted, b.primaryMuted),
        positive = c(a.positive, b.positive),
        positiveAccent = c(a.positiveAccent, b.positiveAccent),
        positiveMuted = c(a.positiveMuted, b.positiveMuted),
        negative = c(a.negative, b.negative),
        negativeAccent = c(a.negativeAccent, b.negativeAccent),
        onNegative = c(a.onNegative, b.onNegative),
        negativeMuted = c(a.negativeMuted, b.negativeMuted),
        warning = c(a.warning, b.warning),
        warningAccent = c(a.warningAccent, b.warningAccent),
        warningMuted = c(a.warningMuted, b.warningMuted),
        textPrimary = c(a.textPrimary, b.textPrimary),
        textSecondary = c(a.textSecondary, b.textSecondary),
        textTertiary = c(a.textTertiary, b.textTertiary),
        divider = c(a.divider, b.divider),
        outline = c(a.outline, b.outline),
        chartGrid = c(a.chartGrid, b.chartGrid),
        bitcoin = c(a.bitcoin, b.bitcoin),
        onBitcoin = c(a.onBitcoin, b.onBitcoin),
        cash = c(a.cash, b.cash),
        scrim = c(a.scrim, b.scrim),
        isDark = t >= 0.5f,
    )
}

@Composable
fun ThemePreference.isDark(): Boolean = when (this) {
    ThemePreference.SYSTEM -> isSystemInDarkTheme()
    ThemePreference.LIGHT -> false
    ThemePreference.DARK -> true
}

@Composable
fun MoMoneyTheme(
    darkTheme: Boolean = false,
    reducedMotion: Boolean = rememberSystemReducedMotion(),
    content: @Composable () -> Unit,
) {
    // Theme changes cross-fade the whole palette instead of flashing; reads stay cheap because
    // the endpoints are static and only in-between frames allocate a blended set.
    val progress by animateFloatAsState(
        targetValue = if (darkTheme) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(Motion.MEDIUM + 60, easing = Motion.Standard),
        label = "themeBlend",
    )
    val colors = when (progress) {
        0f -> LightMoMoneyColors
        1f -> DarkMoMoneyColors
        else -> blend(LightMoMoneyColors, DarkMoMoneyColors, progress)
    }
    CompositionLocalProvider(
        LocalMoMoneyColors provides colors,
        LocalNumericTypography provides MoMoneyNumericTypography,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colors.toMaterial(),
            typography = MoMoneyTypography,
            shapes = MoMoneyShapes,
            content = content,
        )
    }
}

/** Accessors: `MoTheme.colors.positive`, `MoTheme.numbers.hero`. */
object MoTheme {
    val colors: MoMoneyColors
        @Composable @ReadOnlyComposable get() = LocalMoMoneyColors.current
    val numbers: NumericTypography
        @Composable @ReadOnlyComposable get() = LocalNumericTypography.current
    val type
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography
}

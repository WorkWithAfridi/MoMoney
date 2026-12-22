package com.workwithafridi.momoney.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
    val colors = if (darkTheme) DarkMoMoneyColors else LightMoMoneyColors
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

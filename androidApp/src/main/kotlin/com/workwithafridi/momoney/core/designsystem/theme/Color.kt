package com.workwithafridi.momoney.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Semantic color tokens ("Midnight Terminal"). Screens use these, never raw hex values. */
@Immutable
data class MoMoneyColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryMuted: Color,
    val positive: Color,
    val positiveMuted: Color,
    val negative: Color,
    val onNegative: Color,
    val negativeMuted: Color,
    val warning: Color,
    val warningMuted: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val outline: Color,
    val chartGrid: Color,
    val scrim: Color,
    val isDark: Boolean,
)

object Palette {
    val Ink = Color(0xFF0B0F14)
    val Slate900 = Color(0xFF151C25)
    val Slate800 = Color(0xFF202B36)
    val Slate700 = Color(0xFF293542)
    val Slate600 = Color(0xFF3A4757)
    val Mint = Color(0xFF64E6B0)
    val MintDeep = Color(0xFF0E8F63)
    val Coral = Color(0xFFF0707D)
    val CoralDeep = Color(0xFFC93A4A)
    val Amber = Color(0xFFF6BF61)
    val AmberDeep = Color(0xFF9A6A12)
    val Frost = Color(0xFFE6EDF5)
    val Mist = Color(0xFFA6B2C1)
    val Fog = Color(0xFF6F7C8C)
    val Paper = Color(0xFFF5F7FA)
}

val DarkMoMoneyColors = MoMoneyColors(
    background = Palette.Ink,
    surface = Palette.Slate900,
    surfaceElevated = Palette.Slate800,
    surfaceHighlight = Color(0xFF2A3846),
    primary = Palette.Mint,
    onPrimary = Color(0xFF04231A),
    primaryMuted = Palette.Mint.copy(alpha = 0.14f),
    positive = Palette.Mint,
    positiveMuted = Palette.Mint.copy(alpha = 0.14f),
    negative = Palette.Coral,
    onNegative = Color(0xFF2B0609),
    negativeMuted = Palette.Coral.copy(alpha = 0.14f),
    warning = Palette.Amber,
    warningMuted = Palette.Amber.copy(alpha = 0.14f),
    textPrimary = Palette.Frost,
    textSecondary = Palette.Mist,
    textTertiary = Palette.Fog,
    divider = Palette.Slate700,
    outline = Palette.Slate600,
    chartGrid = Palette.Slate700.copy(alpha = 0.7f),
    scrim = Color(0xCC05080B),
    isDark = true,
)

val LightMoMoneyColors = MoMoneyColors(
    background = Palette.Paper,
    surface = Color.White,
    surfaceElevated = Color(0xFFEDF1F5),
    surfaceHighlight = Color(0xFFE3E9EF),
    primary = Palette.MintDeep,
    onPrimary = Color.White,
    primaryMuted = Palette.MintDeep.copy(alpha = 0.10f),
    positive = Color(0xFF0B8A5E),
    positiveMuted = Color(0xFF0B8A5E).copy(alpha = 0.10f),
    negative = Palette.CoralDeep,
    onNegative = Color.White,
    negativeMuted = Palette.CoralDeep.copy(alpha = 0.10f),
    warning = Palette.AmberDeep,
    warningMuted = Palette.Amber.copy(alpha = 0.22f),
    textPrimary = Color(0xFF0D141C),
    textSecondary = Color(0xFF4F5D6D),
    textTertiary = Color(0xFF7A8796),
    divider = Color(0xFFDDE3EA),
    outline = Color(0xFFC6CFD9),
    chartGrid = Color(0xFFE4E9EF),
    scrim = Color(0x990B0F14),
    isDark = false,
)

val LocalMoMoneyColors = staticCompositionLocalOf { DarkMoMoneyColors }

package com.workwithafridi.momoney.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic color tokens for "MoMoney Studio": warm neutral canvas, white modular surfaces,
 * monochrome primary actions and restrained green/red semantics. Screens use these, never raw hex.
 *
 * Text-safe vs. accent: [positive]/[negative]/[warning] meet WCAG AA (≥4.5:1) as text on
 * [background], [surface] and [surfaceElevated]. The brighter `*Accent` variants are for graphics
 * only (candles, dots, bars) where direction is also conveyed by shape, sign or label.
 */
@Immutable
data class MoMoneyColors(
    /** App canvas behind cards. */
    val background: Color,
    /** Cards, sheets, bars. */
    val surface: Color,
    /** Tonal fill inside a surface: tracks, inputs, keypad keys, secondary buttons. */
    val surfaceElevated: Color,
    /** Pressed/selected tonal fill, skeleton highlight. */
    val surfaceHighlight: Color,
    /** Monochrome primary action color (ink in light, paper in dark). */
    val primary: Color,
    val onPrimary: Color,
    /** Subtle tint of [primary] for selected chips and indicators. */
    val primaryMuted: Color,
    val positive: Color,
    val positiveAccent: Color,
    val positiveMuted: Color,
    val negative: Color,
    val negativeAccent: Color,
    val onNegative: Color,
    val negativeMuted: Color,
    val warning: Color,
    val warningAccent: Color,
    val warningMuted: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val outline: Color,
    val chartGrid: Color,
    /** Bitcoin asset color (icon badge, allocation). */
    val bitcoin: Color,
    val onBitcoin: Color,
    /** Cash asset color (allocation, icon). */
    val cash: Color,
    val scrim: Color,
    val isDark: Boolean,
)

/** Raw palette. Only [LightMoMoneyColors]/[DarkMoMoneyColors] and the launch theme reference these. */
object Palette {
    // Warm neutrals
    val Canvas = Color(0xFFF3F4F2)
    val Paper = Color(0xFFFFFFFF)
    val Stone100 = Color(0xFFEDEEEB)
    val Stone200 = Color(0xFFE3E5E1)
    val Stone300 = Color(0xFFD6D8D4)
    val Stone500 = Color(0xFF6B6F6A)
    val Stone600 = Color(0xFF5D615C)
    val Ink = Color(0xFF161616)

    val Night = Color(0xFF101110)
    val Night800 = Color(0xFF1C1E1C)
    val Night700 = Color(0xFF252825)
    val Night600 = Color(0xFF2F322F)
    val Night500 = Color(0xFF3B3E3B)
    val Mist = Color(0xFFA9ADA8)
    val Fog = Color(0xFF878B86)
    val Linen = Color(0xFFF2F4F1)

    // Semantics
    val Green = Color(0xFF55C878)
    val GreenText = Color(0xFF1A7F45)
    val GreenNight = Color(0xFF70D991)
    val Red = Color(0xFFE66C65)
    val RedText = Color(0xFFC23B34)
    val RedNight = Color(0xFFF08A82)
    val Amber = Color(0xFFF2B84B)
    val AmberText = Color(0xFF946200)
    val AmberNight = Color(0xFFE8B04F)

    // Assets
    val Bitcoin = Color(0xFFF5A524)
    val CashLight = Color(0xFF8FA39A)
    val CashDark = Color(0xFF7F948B)
}

val LightMoMoneyColors = MoMoneyColors(
    background = Palette.Canvas,
    surface = Palette.Paper,
    surfaceElevated = Palette.Stone100,
    surfaceHighlight = Palette.Stone200,
    primary = Palette.Ink,
    onPrimary = Palette.Paper,
    primaryMuted = Palette.Ink.copy(alpha = 0.06f),
    positive = Palette.GreenText,
    positiveAccent = Palette.Green,
    positiveMuted = Palette.Green.copy(alpha = 0.16f),
    negative = Palette.RedText,
    negativeAccent = Palette.Red,
    onNegative = Palette.Paper,
    negativeMuted = Palette.Red.copy(alpha = 0.14f),
    warning = Palette.AmberText,
    warningAccent = Palette.Amber,
    warningMuted = Palette.Amber.copy(alpha = 0.20f),
    textPrimary = Palette.Ink,
    textSecondary = Palette.Stone600,
    textTertiary = Palette.Stone500,
    divider = Color(0xFFE8E9E6),
    outline = Palette.Stone300,
    chartGrid = Color(0xFFE6E7E4),
    bitcoin = Palette.Bitcoin,
    onBitcoin = Palette.Paper,
    cash = Palette.CashLight,
    scrim = Color(0x66161616),
    isDark = false,
)

val DarkMoMoneyColors = MoMoneyColors(
    background = Palette.Night,
    surface = Palette.Night800,
    surfaceElevated = Palette.Night700,
    surfaceHighlight = Palette.Night600,
    primary = Palette.Linen,
    onPrimary = Palette.Night,
    primaryMuted = Palette.Linen.copy(alpha = 0.08f),
    positive = Palette.GreenNight,
    positiveAccent = Palette.GreenNight,
    positiveMuted = Palette.GreenNight.copy(alpha = 0.14f),
    negative = Palette.RedNight,
    negativeAccent = Palette.RedNight,
    onNegative = Palette.Night,
    negativeMuted = Palette.RedNight.copy(alpha = 0.14f),
    warning = Palette.AmberNight,
    warningAccent = Palette.AmberNight,
    warningMuted = Palette.AmberNight.copy(alpha = 0.14f),
    textPrimary = Palette.Linen,
    textSecondary = Palette.Mist,
    textTertiary = Palette.Fog,
    divider = Color(0xFF2A2D2A),
    outline = Palette.Night500,
    chartGrid = Color(0xFF2A2D2A),
    bitcoin = Palette.Bitcoin,
    onBitcoin = Palette.Night,
    cash = Palette.CashDark,
    scrim = Color(0x99000000),
    isDark = true,
)

val LocalMoMoneyColors = staticCompositionLocalOf { LightMoMoneyColors }

package com.workwithafridi.momoney.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.workwithafridi.momoney.R

/*
 * Bundled variable fonts (SIL Open Font License 1.1; see assets/licenses and THIRD_PARTY_NOTICES.md):
 *  - Manrope: display, headings and hero balances.
 *  - Inter: body, labels, buttons and financial figures.
 * Both are subset to Latin + currency/punctuation and keep their `wght` axis and OpenType features.
 */
private fun manrope(weight: Int) = Font(
    R.font.manrope_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private fun inter(weight: Int) = Font(
    R.font.inter_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val ManropeFamily = FontFamily(manrope(500), manrope(600), manrope(700), manrope(800))
val InterFamily = FontFamily(inter(400), inter(500), inter(600), inter(700))

/** OpenType tabular, lining figures so ticking prices don't shift horizontally. */
const val TabularNumbers = "tnum, lnum"

/** Trims font padding so text sits on a predictable grid (matters for large display sizes). */
private val Trimmed = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun display(size: Int, line: Int, tracking: Double, weight: FontWeight = FontWeight.Bold) = TextStyle(
    fontFamily = ManropeFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
    lineHeightStyle = Trimmed,
)

private fun text(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = InterFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
    lineHeightStyle = Trimmed,
)

val MoMoneyTypography = Typography(
    displayLarge = display(44, 50, -0.03),
    displayMedium = display(36, 42, -0.03),
    displaySmall = display(32, 38, -0.025),
    headlineLarge = display(28, 34, -0.02),
    headlineMedium = display(26, 32, -0.02),
    headlineSmall = display(22, 28, -0.015),
    titleLarge = display(20, 26, -0.01),
    titleMedium = text(16, 22, FontWeight.SemiBold, -0.005),
    titleSmall = text(14, 20, FontWeight.SemiBold),
    bodyLarge = text(16, 24, FontWeight.Normal),
    bodyMedium = text(14, 20, FontWeight.Normal),
    bodySmall = text(12, 17, FontWeight.Normal),
    labelLarge = text(15, 20, FontWeight.SemiBold),
    labelMedium = text(13, 18, FontWeight.Medium),
    labelSmall = text(11, 14, FontWeight.Medium, 0.02),
)

/** Numeric styles for financial values. All use tabular figures. */
@Immutable
data class NumericTypography(
    /** Primary balance / live price (Manrope). */
    val hero: TextStyle,
    /** Secondary headline figures (Manrope). */
    val large: TextStyle,
    val medium: TextStyle,
    val body: TextStyle,
    val small: TextStyle,
    val overline: TextStyle,
)

val MoMoneyNumericTypography = NumericTypography(
    hero = display(40, 46, -0.035).copy(fontFeatureSettings = TabularNumbers),
    large = display(28, 34, -0.025).copy(fontFeatureSettings = TabularNumbers),
    medium = text(17, 22, FontWeight.SemiBold, -0.005).copy(fontFeatureSettings = TabularNumbers),
    body = text(15, 20, FontWeight.Medium).copy(fontFeatureSettings = TabularNumbers),
    small = text(13, 18, FontWeight.Medium).copy(fontFeatureSettings = TabularNumbers),
    overline = text(11, 14, FontWeight.SemiBold, 0.08),
)

val LocalNumericTypography = staticCompositionLocalOf { MoMoneyNumericTypography }

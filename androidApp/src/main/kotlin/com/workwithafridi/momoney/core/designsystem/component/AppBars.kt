package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/**
 * The MoMoney mark: three candle bodies with wicks forming an abstract "M".
 * Drawn in code so it scales crisply and follows the theme.
 */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    color: Color = MoTheme.colors.textPrimary,
    accent: Color = MoTheme.colors.positiveAccent,
) {
    Canvas(modifier.size(size).semantics { contentDescription = "MoMoney" }) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.22f
        val gap = (w - barW * 3) / 2
        val radius = CornerRadius(barW * 0.32f)
        val wick = w * 0.05f
        // (top, bottom) of each candle body as fractions of height; outer bars tall, middle short and raised.
        val bodies = listOf(0.18f to 0.92f, 0.34f to 0.70f, 0.08f to 0.92f)
        val wicks = listOf(0.06f to 0.98f, 0.24f to 0.80f, 0.0f to 0.98f)
        bodies.forEachIndexed { i, (top, bottom) ->
            val x = i * (barW + gap)
            val (wt, wb) = wicks[i]
            // The rising middle candle carries the accent, matching the launcher icon.
            val c = if (i == 1) accent else color
            drawRect(c.copy(alpha = 0.55f), topLeft = Offset(x + barW / 2 - wick / 2, h * wt), size = Size(wick, h * (wb - wt)))
            drawRoundRect(c, topLeft = Offset(x, h * top), size = Size(barW, h * (bottom - top)), cornerRadius = radius)
        }
    }
}

@Composable
fun Wordmark(modifier: Modifier = Modifier, markSize: Dp = 24.dp) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BrandMark(size = markSize)
        Spacer(Modifier.width(Spacing.sm))
        Text(
            "MoMoney",
            style = MoTheme.type.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.03).em, fontSize = 21.sp),
            color = MoTheme.colors.textPrimary,
        )
    }
}

private val barColors
    @Composable get() = TopAppBarDefaults.topAppBarColors(
        containerColor = MoTheme.colors.background,
        scrolledContainerColor = MoTheme.colors.background,
        titleContentColor = MoTheme.colors.textPrimary,
        navigationIconContentColor = MoTheme.colors.textPrimary,
        actionIconContentColor = MoTheme.colors.textPrimary,
    )

/** Top-level destination app bar: title on the start side, optional actions. */
@Composable
fun MoTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    TopAppBar(title = title, modifier = modifier, actions = actions, colors = barColors, scrollBehavior = scrollBehavior)
}

/** Nested screen app bar with back navigation. */
@Composable
fun MoDetailAppBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    CenterAlignedTopAppBar(
        title = { Text(title, style = MoTheme.type.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp)) },
        navigationIcon = {
            MoIconButton(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack, modifier = Modifier.padding(start = Spacing.xs))
        },
        actions = actions,
        modifier = modifier,
        colors = barColors,
        scrollBehavior = scrollBehavior,
    )
}

@Composable
fun ScreenTitle(text: String) {
    Text(text, style = MoTheme.type.headlineMedium, color = MoTheme.colors.textPrimary)
}

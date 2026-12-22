package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Palette
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/**
 * Confirmation dialog for consequential actions: centered icon, display-face title, and a pair of
 * pill buttons. [destructive] makes the confirm action red. Eases in with a slight scale.
 */
@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    icon: ImageVector? = null,
    dismissLabel: String = "Cancel",
) {
    val colors = MoTheme.colors
    val reduced = Motion.reduced
    val appear = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, Motion.medium()) }
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 400.dp)
                .graphicsLayer {
                    val p = appear.value
                    alpha = p
                    scaleX = 0.94f + 0.06f * p
                    scaleY = 0.94f + 0.06f * p
                }
                .clip(Radius.xl)
                .background(colors.surface)
                .padding(Spacing.xxl)
                .semantics { paneTitle = title },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (icon != null) {
                IconBadge(
                    icon,
                    tint = if (destructive) colors.negative else colors.textPrimary,
                    background = if (destructive) colors.negativeMuted else colors.surfaceElevated,
                    size = 52.dp,
                )
                Spacer(Modifier.height(Spacing.lg))
            }
            Text(title, style = MoTheme.type.titleLarge, color = colors.textPrimary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.sm))
            Text(message, style = MoTheme.type.bodyMedium, color = colors.textSecondary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.xxl))
            // Stacked full-width actions: labels never wrap, even at large font scales.
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                MoPrimaryButton(
                    confirmLabel,
                    onConfirm,
                    tone = if (destructive) MoButtonTone.Negative else MoButtonTone.Primary,
                    modifier = Modifier.fillMaxWidth(),
                )
                MoSecondaryButton(dismissLabel, onDismiss, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Studio bottom sheet: generous top radius, soft scrim and a slim drag handle. */
@Composable
fun MoBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
        containerColor = MoTheme.colors.surface,
        contentColor = MoTheme.colors.textPrimary,
        scrimColor = MoTheme.colors.scrim,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = Radius.sheetDp, topEnd = Radius.sheetDp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = Spacing.md, bottom = Spacing.sm)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(Radius.pill)
                    .background(MoTheme.colors.surfaceHighlight),
            )
        },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding(), content = content)
    }
}

/** Snackbar host: an ink pill floating above content, with a quiet green action. */
@Composable
fun MoSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data: SnackbarData ->
        Snackbar(
            snackbarData = data,
            modifier = Modifier.padding(horizontal = Spacing.md),
            shape = Radius.lg,
            containerColor = MoTheme.colors.textPrimary,
            contentColor = MoTheme.colors.background,
            actionColor = if (MoTheme.colors.isDark) Palette.GreenText else Palette.GreenNight,
        )
    }
}

@Composable
fun SheetTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.sm), horizontalAlignment = Alignment.Start) {
        Text(title, style = MoTheme.type.titleLarge, color = MoTheme.colors.textPrimary)
        if (subtitle != null) {
            Box(Modifier.height(Spacing.xxs))
            Text(subtitle, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
        }
    }
}

package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/** Confirmation dialog for consequential actions. [destructive] colors the confirm action. */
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
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = icon?.let { { Icon(it, null, tint = if (destructive) MoTheme.colors.negative else MoTheme.colors.primary) } },
        title = { Text(title, style = MoTheme.type.titleLarge) },
        text = { Text(message, style = MoTheme.type.bodyMedium, color = MoTheme.colors.textSecondary) },
        confirmButton = {
            MoTextButton(confirmLabel, onConfirm, color = if (destructive) MoTheme.colors.negative else MoTheme.colors.primary)
        },
        dismissButton = { MoTextButton(dismissLabel, onDismiss, color = MoTheme.colors.textSecondary) },
        containerColor = MoTheme.colors.surfaceElevated,
        shape = Radius.lg,
    )
}

/** Styled modal bottom sheet with drag handle. */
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
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = Spacing.md, bottom = Spacing.xs)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(Radius.pill)
                    .background(MoTheme.colors.outline),
            )
        },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding(), content = content)
    }
}

/** Snackbar host with MoMoney styling. */
@Composable
fun MoSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data: SnackbarData ->
        Snackbar(
            snackbarData = data,
            shape = Radius.md,
            containerColor = MoTheme.colors.textPrimary,
            contentColor = MoTheme.colors.background,
            actionColor = if (MoTheme.colors.isDark) com.workwithafridi.momoney.core.designsystem.theme.Palette.GreenText else com.workwithafridi.momoney.core.designsystem.theme.Palette.GreenNight,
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


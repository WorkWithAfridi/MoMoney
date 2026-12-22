package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

enum class MoButtonTone { Primary, Positive, Negative, Neutral }

private val ButtonHeight = 54.dp

@Composable
fun MoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: MoButtonTone = MoButtonTone.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val colors = MoTheme.colors
    val (container, content) = when (tone) {
        MoButtonTone.Primary, MoButtonTone.Positive -> colors.primary to colors.onPrimary
        MoButtonTone.Negative -> colors.negative to colors.onNegative
        MoButtonTone.Neutral -> colors.surfaceElevated to colors.textPrimary
    }
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.defaultMinSize(minHeight = ButtonHeight),
        shape = Radius.md,
        contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.md),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = colors.surfaceElevated,
            disabledContentColor = colors.textTertiary,
        ),
    ) {
        ButtonContent(text, leadingIcon, loading, content)
    }
}

@Composable
fun MoSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentColor: Color = MoTheme.colors.textPrimary,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = ButtonHeight),
        shape = Radius.md,
        border = BorderStroke(1.dp, MoTheme.colors.outline),
        contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.md),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = contentColor,
            disabledContentColor = MoTheme.colors.textTertiary,
        ),
    ) {
        ButtonContent(text, leadingIcon, loading = false, contentColor)
    }
}

@Composable
fun MoTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MoTheme.colors.primary) {
    TextButton(onClick = onClick, modifier = modifier.defaultMinSize(minHeight = 48.dp)) {
        Text(text, style = MoTheme.type.labelLarge, color = color)
    }
}

@Composable
private fun ButtonContent(text: String, icon: ImageVector?, loading: Boolean, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = color)
            Spacer(Modifier.width(Spacing.sm))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.sm))
        }
        Text(text, style = MoTheme.type.labelLarge)
    }
}

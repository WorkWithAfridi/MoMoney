package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.IconSize
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/**
 * One trade in the activity list. Direction is carried by icon, label and sign; color is a quiet
 * accent on the icon only. Buys bring BTC in (arrow in), sells send BTC out (arrow out).
 */
@Composable
fun TransactionListItem(
    isBuy: Boolean,
    title: String,
    subtitle: String,
    primaryAmount: String,
    secondaryAmount: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (isBuy) MoTheme.colors.positive else MoTheme.colors.negative
    val bg = if (isBuy) MoTheme.colors.positiveMuted else MoTheme.colors.negativeMuted
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClickLabel = "View trade details", onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $subtitle, $primaryAmount, $secondaryAmount" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(if (isBuy) Icons.Rounded.SouthWest else Icons.Rounded.NorthEast, tint = tint, background = bg)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MoTheme.type.titleSmall, color = MoTheme.colors.textPrimary)
            Spacer(Modifier.size(Spacing.xxs))
            Text(subtitle, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                primaryAmount,
                style = MoTheme.numbers.body.copy(fontWeight = FontWeight.SemiBold),
                color = if (isBuy) MoTheme.colors.positive else MoTheme.colors.textPrimary,
            )
            Spacer(Modifier.size(Spacing.xxs))
            Text(secondaryAmount, style = MoTheme.numbers.small, color = MoTheme.colors.textSecondary)
        }
    }
}

/** Groups settings rows on one white module, with a quiet caption above. */
@Composable
fun SettingsGroup(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        if (title != null) {
            Text(
                title,
                style = MoTheme.type.labelMedium,
                color = MoTheme.colors.textSecondary,
                modifier = Modifier.padding(start = Spacing.xs, bottom = Spacing.sm),
            )
        }
        MoCard(contentPadding = PaddingValues(vertical = Spacing.xs)) { content() }
    }
}

/** Rounded tonal tile holding a settings icon. */
@Composable
private fun SettingsIcon(icon: ImageVector, tint: Color) {
    Box(
        Modifier
            .size(36.dp)
            .clip(Radius.sm)
            .background(MoTheme.colors.surfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(IconSize.sm + 1.dp))
    }
}

@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    value: String? = null,
    titleColor: Color = MoTheme.colors.textPrimary,
    iconTint: Color = MoTheme.colors.textPrimary,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            SettingsIcon(icon, iconTint)
            Spacer(Modifier.width(Spacing.md))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MoTheme.type.bodyLarge.copy(fontWeight = FontWeight.Medium), color = titleColor)
            if (subtitle != null) Text(subtitle, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
        }
        if (value != null) {
            Text(value, style = MoTheme.type.bodyMedium, color = MoTheme.colors.textSecondary)
            Spacer(Modifier.width(Spacing.xs))
        }
        if (onClick != null && showChevron) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MoTheme.colors.textTertiary)
        }
    }
}

/** Settings toggle. The Material switch animates thumb and track; the Studio colors keep it calm. */
@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            SettingsIcon(icon, MoTheme.colors.textPrimary)
            Spacer(Modifier.width(Spacing.md))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MoTheme.type.bodyLarge.copy(fontWeight = FontWeight.Medium), color = MoTheme.colors.textPrimary)
            if (subtitle != null) Text(subtitle, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
        }
        Spacer(Modifier.width(Spacing.md))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MoTheme.colors.surface,
                checkedTrackColor = MoTheme.colors.positiveAccent,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = MoTheme.colors.surface,
                uncheckedTrackColor = MoTheme.colors.surfaceHighlight,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
fun RadioOptionRow(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MoTheme.type.bodyLarge.copy(fontWeight = FontWeight.Medium), color = MoTheme.colors.textPrimary)
            if (subtitle != null) Text(subtitle, style = MoTheme.type.bodySmall, color = MoTheme.colors.textSecondary)
        }
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = MoTheme.colors.primary, unselectedColor = MoTheme.colors.outline),
        )
    }
}

package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.workwithafridi.momoney.core.designsystem.theme.MinTouchTarget
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing

/**
 * Compact segmented control used for timeframes, filters and theme selection.
 * Each option is a proper selectable with a 48dp target.
 */
@Composable
fun <T> SegmentedSelector(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .clip(Radius.md)
            .background(MoTheme.colors.surfaceElevated)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(
                if (isSelected) MoTheme.colors.surface else MoTheme.colors.surfaceElevated,
                animationSpec = Motion.short(),
                label = "segmentBg",
            )
            val fg by animateColorAsState(
                if (isSelected) MoTheme.colors.textPrimary else MoTheme.colors.textSecondary,
                animationSpec = Motion.short(),
                label = "segmentFg",
            )
            Box(
                modifier = Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .heightIn(min = MinTouchTarget - 6.dp)
                    .clip(Radius.sm)
                    .background(bg)
                    .selectable(selected = isSelected, enabled = enabled, role = Role.Tab, onClick = { onSelect(option) })
                    .padding(horizontal = Spacing.md),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), style = MoTheme.type.labelMedium, color = fg)
            }
        }
    }
}

/** Percentage shortcuts (25%, 50%, 75%, Max). */
@Composable
fun PercentageSelector(
    options: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    enabled: Boolean = true,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        options.forEachIndexed { index, text ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(Radius.pill)
                    .background(if (isSelected) MoTheme.colors.primaryMuted else MoTheme.colors.surfaceElevated)
                    .selectable(selected = isSelected, enabled = enabled, role = Role.Button, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text,
                    style = MoTheme.type.labelMedium,
                    color = when {
                        !enabled -> MoTheme.colors.textTertiary
                        isSelected -> MoTheme.colors.primary
                        else -> MoTheme.colors.textPrimary
                    },
                )
            }
        }
    }
}

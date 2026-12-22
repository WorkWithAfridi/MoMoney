package com.workwithafridi.momoney.core.designsystem.component

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius

sealed interface KeypadKey {
    data class Digit(val value: Char) : KeypadKey
    data object Decimal : KeypadKey
    data object Backspace : KeypadKey
}

/**
 * In-sheet numeric keypad. Avoids the IME (and its inset juggling) for amount entry, which is
 * a familiar pattern for money input. Long-press backspace clears.
 */
@Composable
fun NumericKeypad(
    onKey: (KeypadKey) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    keyHeight: androidx.compose.ui.unit.Dp = 54.dp,
) {
    val rows = listOf(
        listOf(KeypadKey.Digit('1'), KeypadKey.Digit('2'), KeypadKey.Digit('3')),
        listOf(KeypadKey.Digit('4'), KeypadKey.Digit('5'), KeypadKey.Digit('6')),
        listOf(KeypadKey.Digit('7'), KeypadKey.Digit('8'), KeypadKey.Digit('9')),
        listOf(KeypadKey.Decimal, KeypadKey.Digit('0'), KeypadKey.Backspace),
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { key ->
                    val description = when (key) {
                        is KeypadKey.Digit -> key.value.toString()
                        KeypadKey.Decimal -> "Decimal point"
                        KeypadKey.Backspace -> "Delete. Long press to clear"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(keyHeight)
                            .clip(Radius.md)
                            .combinedClickable(
                                role = Role.Button,
                                onLongClick = if (key == KeypadKey.Backspace) onClear else null,
                                onClick = { onKey(key) },
                            )
                            .semantics { contentDescription = description },
                        contentAlignment = Alignment.Center,
                    ) {
                        when (key) {
                            is KeypadKey.Digit -> Text(key.value.toString(), style = MoTheme.numbers.medium.copy(fontSize = 24.sp), color = MoTheme.colors.textPrimary)
                            KeypadKey.Decimal -> Text(".", style = MoTheme.numbers.medium.copy(fontSize = 24.sp), color = MoTheme.colors.textPrimary)
                            KeypadKey.Backspace -> Icon(Icons.AutoMirrored.Rounded.Backspace, null, tint = MoTheme.colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

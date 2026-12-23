package com.workwithafridi.momoney.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

/**
 * Height of the app window in dp, for compact-layout decisions. Uses the actual window
 * container (correct in split-screen and freeform), unlike `Configuration.screenHeightDp`.
 */
@Composable
@ReadOnlyComposable
fun windowHeightDp(): Int = with(LocalDensity.current) {
    LocalWindowInfo.current.containerSize.height.toDp().value.toInt()
}

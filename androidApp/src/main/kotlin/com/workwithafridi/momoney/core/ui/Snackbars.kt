package com.workwithafridi.momoney.core.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.staticCompositionLocalOf

/** App-wide snackbar host so any screen can surface transient feedback above the bottom bar. */
val LocalSnackbarHostState = staticCompositionLocalOf { SnackbarHostState() }

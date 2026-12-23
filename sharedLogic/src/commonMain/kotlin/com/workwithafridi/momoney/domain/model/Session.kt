package com.workwithafridi.momoney.domain.model

data class SessionState(
    val isLoaded: Boolean,
    val onboardingCompleted: Boolean,
    val isSignedIn: Boolean,
    val displayName: String,
    val accountCreatedAtMillis: Long?,
) {
    /** True when this session exists only on this device (no backend authentication). */
    val isLocalDemo: Boolean get() = true
}

enum class ThemePreference { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val defaultInterval: CandleInterval = CandleInterval.Default,
    val hapticsEnabled: Boolean = true,
    val confirmTrades: Boolean = true,
    /** False only for the placeholder before persisted preferences are read. */
    val isLoaded: Boolean = true,
)

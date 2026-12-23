package com.workwithafridi.momoney.core.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Device network reachability. Android observes ConnectivityManager; other hosts assume online. */
interface NetworkMonitor {
    val isOnline: StateFlow<Boolean>
}

/** For hosts without a platform monitor, and tests that drive connectivity by hand. */
class ManualNetworkMonitor(initiallyOnline: Boolean = true) : NetworkMonitor {
    private val state = MutableStateFlow(initiallyOnline)
    override val isOnline: StateFlow<Boolean> = state.asStateFlow()
    fun setOnline(online: Boolean) { state.value = online }
}

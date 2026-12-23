package com.workwithafridi.momoney.support

import com.workwithafridi.momoney.MoMoneyApplication
import com.workwithafridi.momoney.core.di.AppContainer

/**
 * Uses the graph a test installed in [TestGraph]; without one it falls back to the production
 * graph (real Binance, Room and DataStore), which the launch smoke test relies on.
 */
class TestMoMoneyApplication : MoMoneyApplication() {
    private val production by lazy { super.container }
    override val container: AppContainer
        get() = TestGraph.installed?.container ?: production
}

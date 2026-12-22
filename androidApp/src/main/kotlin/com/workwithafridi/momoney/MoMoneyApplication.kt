package com.workwithafridi.momoney

import android.app.Application
import com.workwithafridi.momoney.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MoMoneyApplication : Application() {
    /** Process-wide scope for app-lifetime work such as the (simulated) market stream. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationScope)
    }
}

package com.workwithafridi.momoney

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.workwithafridi.momoney.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MoMoneyApplication : Application() {
    /** Process-wide scope for app-lifetime work such as the market stream. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, applicationScope)
        // ProcessLifecycleOwner debounces stop events, so rotation doesn't drop the socket;
        // leaving the app does, and returning reconnects and refreshes history.
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = container.onForegroundChanged(true)
                override fun onStop(owner: LifecycleOwner) = container.onForegroundChanged(false)
            },
        )
    }
}

package com.workwithafridi.momoney

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.workwithafridi.momoney.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

open class MoMoneyApplication : Application() {
    /** Process-wide scope for app-lifetime work such as the market stream. */
    protected val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Built on first use (the launcher activity); instrumented tests substitute their own graph. */
    open val container: AppContainer by lazy { AppContainer.create(this, applicationScope) }

    override fun onCreate() {
        super.onCreate()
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

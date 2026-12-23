package com.workwithafridi.momoney.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

/** JVM is a test host only (ADR-013); tests normally inject MockEngine. */
actual fun defaultHttpEngine(): HttpClientEngine = OkHttp.create()

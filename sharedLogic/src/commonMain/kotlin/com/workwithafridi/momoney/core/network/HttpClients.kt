package com.workwithafridi.momoney.core.network

import com.workwithafridi.momoney.core.error.DataError
import com.workwithafridi.momoney.core.error.DataException
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Platform HTTP engine: OkHttp on Android/JVM, Darwin (NSURLSession) on iOS. */
expect fun defaultHttpEngine(): HttpClientEngine

/** Lenient for forward compatibility: Binance may add fields at any time. */
val MarketJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = false
}

/**
 * The one shared client (create it once in the composition root). Timeouts are set per request
 * (REST) because a long-lived WebSocket must not inherit a request timeout.
 */
fun createHttpClient(engine: HttpClientEngine = defaultHttpEngine()): HttpClient = HttpClient(engine) {
    expectSuccess = false
    install(ContentNegotiation) { json(MarketJson) }
    install(HttpTimeout)
    install(WebSockets)
}

/** Maps transport and parsing failures to [DataError]. Never call with a CancellationException. */
fun Throwable.toDataError(): DataError = when (this) {
    is DataException -> error
    is HttpRequestTimeoutException, is ConnectTimeoutException, is SocketTimeoutException -> DataError.Timeout
    is SerializationException, is IllegalArgumentException -> DataError.InvalidData(message ?: "parse error")
    is IOException -> DataError.NoConnection
    is CancellationException -> DataError.Unknown("cancelled")
    else -> DataError.Unknown(message)
}

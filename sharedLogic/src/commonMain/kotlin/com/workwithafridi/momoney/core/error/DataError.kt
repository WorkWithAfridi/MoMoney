package com.workwithafridi.momoney.core.error

/** Domain-friendly description of a data-layer failure. Presentation maps it to copy. */
sealed interface DataError {
    data object NoConnection : DataError
    data object Timeout : DataError
    data class Http(val status: Int) : DataError
    data class RateLimited(val retryAfterMillis: Long?) : DataError
    data class InvalidData(val detail: String) : DataError
    data class Unknown(val detail: String?) : DataError

    /** Whether repeating the same request later can reasonably succeed. */
    val isTransient: Boolean
        get() = when (this) {
            NoConnection, Timeout, is RateLimited -> true
            is Http -> status >= 500
            is InvalidData, is Unknown -> false
        }

    /** Short, user-facing explanation (no stack traces or raw exception text). */
    val message: String
        get() = when (this) {
            NoConnection -> "No internet connection."
            Timeout -> "The market service took too long to respond."
            is Http -> if (status >= 500) "The market service is unavailable (HTTP $status)." else "The market service rejected the request (HTTP $status)."
            is RateLimited -> "Too many requests. Retrying shortly."
            is InvalidData -> "Received unexpected market data."
            is Unknown -> "Something went wrong loading market data."
        }
}

class DataException(val error: DataError, cause: Throwable? = null) : Exception(error.message, cause)

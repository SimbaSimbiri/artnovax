package com.simbiri.artnovax.network

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

sealed interface ApiError {
    /** The server could not be reached. */
    data object Offline : ApiError

    data object TooManyRequests : ApiError

    /** The server failed or answered in an unexpected way. */
    data object Server : ApiError

    /** The access token is missing, expired, or no longer valid. */
    data object Unauthorized : ApiError

    /** The server understood the request and refused it. */
    data class Rejected(val code: String, val message: String) : ApiError
}

internal fun ApiResult<*>.isNotFound(): Boolean =
    ((this as? ApiResult.Failure)?.error as? ApiError.Rejected)?.code == "NOT_FOUND"

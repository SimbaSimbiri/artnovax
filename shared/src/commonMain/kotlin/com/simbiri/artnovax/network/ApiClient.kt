package com.simbiri.artnovax.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.ContentConvertException
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.plugins.timeout
import io.ktor.http.content.ByteArrayContent
import io.ktor.serialization.kotlinx.json.json
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Sends requests to the ArtNovaX server. Requests are never logged, because
 * they contain passwords and tokens.
 */
class ApiClient(
    engine: HttpClientEngine,
    private val baseUrl: String = "https://artnovax-ktor-production.up.railway.app",
) {
    @PublishedApi
    internal val http = HttpClient(engine) { configure() }

    suspend inline fun <reified T> get(
        path: String,
        token: String? = null,
    ): ApiResult<T> = read(send(HttpMethod.Get, path, token) {})

    suspend inline fun <reified B : Any, reified T> post(
        path: String,
        body: B,
        token: String? = null,
    ): ApiResult<T> = read(
        send(HttpMethod.Post, path, token) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    )

    suspend inline fun <reified B : Any, reified T> put(
        path: String,
        body: B,
        token: String? = null,
    ): ApiResult<T> = read(
        send(HttpMethod.Put, path, token) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    )

    suspend inline fun <reified T> delete(
        path: String,
        token: String? = null,
    ): ApiResult<T> = read(send(HttpMethod.Delete, path, token) {})

    suspend inline fun <reified T> postWithoutBody(
        path: String,
        token: String? = null,
    ): ApiResult<T> = read(send(HttpMethod.Post, path, token) {})

    /** From the storage for files, which has its own addresses and needs no token. */
    suspend fun download(address: String): ApiResult<ByteArray> = transfer {
        http.get(address) { timeout { requestTimeoutMillis = FILE_TIMEOUT_MILLIS } }
    }.let { read(it) }

    suspend fun upload(
        address: String,
        headers: Map<String, String>,
        bytes: ByteArray,
        mimeType: String,
    ): ApiResult<Unit> = transfer {
        http.put(address) {
            timeout { requestTimeoutMillis = FILE_TIMEOUT_MILLIS }
            // Ktor sends these two itself.
            headers.filterKeys { it.lowercase() !in setOf("content-type", "content-length") }
                .forEach { (name, value) -> header(name, value) }
            setBody(ByteArrayContent(bytes, ContentType.parse(mimeType)))
        }
    }.let { read(it) }

    private suspend fun transfer(
        request: suspend () -> HttpResponse,
    ): ApiResult<HttpResponse> = try {
        val response = request()
        // The storage explains problems in other ways than the server.
        if (response.status.isSuccess()) ApiResult.Success(response) else ApiResult.Failure(ApiError.Server)
    } catch (_: IOException) {
        ApiResult.Failure(ApiError.Offline)
    }

    @PublishedApi
    internal suspend fun send(
        method: HttpMethod,
        path: String,
        token: String?,
        prepare: HttpRequestBuilder.() -> Unit,
    ): ApiResult<HttpResponse> = try {
        val response = http.request(baseUrl + path) {
            this.method = method
            token?.let { bearerAuth(it) }
            prepare()
        }
        if (response.status.isSuccess()) ApiResult.Success(response) else ApiResult.Failure(errorOf(response))
    } catch (_: IOException) {
        ApiResult.Failure(ApiError.Offline)
    }

    @PublishedApi
    internal suspend inline fun <reified T> read(
        result: ApiResult<HttpResponse>,
    ): ApiResult<T> = when (result) {
        is ApiResult.Failure -> result
        is ApiResult.Success -> try {
            ApiResult.Success(if (T::class == Unit::class) Unit as T else result.data.body<T>())
        } catch (_: IOException) {
            ApiResult.Failure(ApiError.Offline)
        } catch (_: SerializationException) {
            ApiResult.Failure(ApiError.Server)
        } catch (_: ContentConvertException) {
            ApiResult.Failure(ApiError.Server)
        }
    }

    private suspend fun errorOf(
        response: HttpResponse,
    ): ApiError {
        if (response.status == HttpStatusCode.TooManyRequests) return ApiError.TooManyRequests
        if (response.status.value >= 500) return ApiError.Server

        // Proxies in between may answer with something other than JSON.
        val body = try {
            response.body<ErrorBody>()
        } catch (_: Exception) {
            ErrorBody()
        }
        val code = body.error ?: body.code
        return when {
            response.status == HttpStatusCode.Unauthorized && (code == null || code == "UNAUTHORIZED") ->
                ApiError.Unauthorized
            code == null -> ApiError.Server
            else -> ApiError.Rejected(code, body.message.orEmpty())
        }
    }

    private fun HttpClientConfig<*>.configure() {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    // The server requires values that happen to be the defaults here.
                    encodeDefaults = true
                }
            )
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 30_000
        }
    }

    private companion object {
        /** Recordings can take long with a slow connection. */
        const val FILE_TIMEOUT_MILLIS = 15 * 60_000L
    }

    /** Login errors name their code differently from all others. */
    @Serializable
    private data class ErrorBody(
        val error: String? = null,
        val code: String? = null,
        val message: String? = null,
    )
}

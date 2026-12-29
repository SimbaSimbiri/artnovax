package com.simbiri.artnovax.account

import com.simbiri.artnovax.AppServices
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.io.IOException

/** Behaves like the ArtNovaX server for one user. */
internal class FakeServer {
    val requests = mutableListOf<String>()
    var isOffline = false
    var isEmailVerified = true
    var emailTaken = false
    var renewals = 0

    /** The tokens end in a number that grows with every renewal. */
    private var valid = 1

    val engine = MockEngine { request ->
        if (isOffline) throw IOException("offline")
        val path = request.url.encodedPath
        requests += path
        val body = request.body.toByteArray().decodeToString()

        when (path) {
            "/auth/register" ->
                if (emailTaken) {
                    error(409, "DUPLICATE_RESOURCE", "Registration failed. An account already uses this email address.")
                } else {
                    json("""{"userId":"user-1"}""", HttpStatusCode.Created)
                }
            "/auth/login" ->
                if (PASSWORD in body) tokens() else respond(
                    """{"code":"INVALID_CREDENTIALS","message":"Wrong."}""", HttpStatusCode.Unauthorized, JSON,
                )
            "/auth/refresh" -> {
                delay(50)
                if ("refresh-$valid\"" in body) {
                    renewals++
                    valid++
                    tokens()
                } else {
                    respond("""{"code":"INVALID_REFRESH_TOKEN","message":"No."}""", HttpStatusCode.Unauthorized, JSON)
                }
            }
            "/me" -> ifSignedIn(request) {
                json(
                    """{"id":"user-1","accountName":"quietpainter","emailAddress":"ada@example.org",
                        "emailVerified":$isEmailVerified,"firstName":"Ada","somethingNew":[1]}"""
                )
            }
            "/me/email-verification/confirm" -> ifSignedIn(request) {
                if ("12345678" in body) {
                    isEmailVerified = true
                    respond("", HttpStatusCode.NoContent)
                } else {
                    error(400, "VALIDATION_ERROR", "The code is wrong or has expired.")
                }
            }
            "/auth/password-reset" -> respond("", HttpStatusCode.Accepted)
            else -> respond("", HttpStatusCode.NoContent)
        }
    }

    /** Makes the current access token too old. The refresh token still works. */
    fun expireAccessToken() {
        expired = valid
    }

    /** As after changing the password on another device. */
    fun endSession() {
        valid += 100
    }

    private var expired = 0

    fun services(store: SessionStore = MemorySessionStore()) = AppServices(engine, store)

    private fun MockRequestHandleScope.ifSignedIn(
        request: HttpRequestData,
        answer: MockRequestHandleScope.() -> HttpResponseData,
    ): HttpResponseData {
        val isValid = valid != expired && request.headers[HttpHeaders.Authorization] == "Bearer access-$valid"
        return if (isValid) answer() else respond(
            """{"code":"UNAUTHORIZED","message":"No."}""", HttpStatusCode.Unauthorized, JSON,
        )
    }

    private fun MockRequestHandleScope.tokens() =
        json("""{"userId":"user-1","accessToken":"access-$valid","tokenType":"Bearer","refreshToken":"refresh-$valid"}""")

    private fun MockRequestHandleScope.json(text: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(text, status, JSON)

    private fun MockRequestHandleScope.error(status: Int, code: String, message: String) =
        respond("""{"error":"$code","message":"$message"}""", HttpStatusCode.fromValue(status), JSON)

    companion object {
        const val PASSWORD = "a calm quiet morning"
        private val JSON = headersOf(HttpHeaders.ContentType, "application/json")

        fun session(number: Int = 1, isEmailVerified: Boolean = true) = Session(
            Account("user-1", "ada@example.org", "quietpainter", "Ada", isEmailVerified), "access-$number", "refresh-$number",
        )
    }
}

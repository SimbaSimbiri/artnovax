package com.simbiri.artnovax.account

import com.simbiri.artnovax.AppServices
import com.simbiri.artnovax.Storage
import com.simbiri.artnovax.editor.FakeEditor
import com.simbiri.artnovax.media.FakeStorage
import com.simbiri.artnovax.media.MediaFile
import com.simbiri.artnovax.reminders.PlannedReminder
import com.simbiri.artnovax.storage.Vault
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Behaves like the ArtNovaX server for one user. */
internal class FakeServer {
    // Several requests may arrive at the same time.
    val requests: MutableList<String> = CopyOnWriteArrayList()
    var isOffline = false
    var isEmailVerified = true
    var emailTaken = false
    var renewals = 0

    /** What the device was told to remind of, the newest last. */
    val planned: MutableList<PlannedReminder?> = CopyOnWriteArrayList()
    var reminders = """{"reminderEnabled":false,"frequency":"DAILY","weeklyDay":"SUNDAY","reminderTime":"19:00","quietFrom":"22:00","quietUntil":"07:00","nudgeEnabled":false,"timeZone":"UTC"}"""
    var isPersonalized = false
    var avoided = """{"avoid":["OTHER"]}"""
    var deletionPlan = """{"canDelete":true,"blockingCommunities":[],"deletedCommunities":[],"authoredContentKept":0}"""
    var supportSuggested = false
    var helpLines = "[]"
    var userType = "ENTHUSIAST"
    val storage = FakeStorage()
    val editor = FakeEditor(storage)

    /** Email addresses with the number of their role. */
    val invitations: MutableMap<String, Int> = ConcurrentHashMap()
    var registration = ""
    var password = PASSWORD

    /** Logging in fails, although the rest works. */
    var isLoginBroken = false

    /** Open reports with their ID, as the server answers them. */
    val reports: MutableMap<String, String> = ConcurrentHashMap()
    val decisions: MutableList<String> = CopyOnWriteArrayList()
    var lastReport = ""
    var reasons = """[{"code":"SUPPORTS_GOAL","goal":"GROUNDING"},{"code":"A_NEW_REASON","goal":null}]"""

    /** Every version of a run that arrived, with its ID. */
    val runs: MutableList<Pair<String, String>> = CopyOnWriteArrayList()

    /** What the history consists of, by ID. */
    val storedRuns: MutableMap<String, Pair<Instant, String>> = ConcurrentHashMap()
    var sessions = listOf(FakeSession("1", "Grounding Through Color", listOf("GROUNDING", "STRESS_RELIEF")))

    /** The tokens end in a number that grows with every renewal. */
    private var valid = 1

    val engine = MockEngine { request ->
        if (isOffline) throw IOException("offline")
        val path = request.url.encodedPath
        requests += path
        if (request.url.host == FakeStorage.HOST) {
            val answer = storage.answer(request.method, path, request.body.toByteArray(), request.body.contentType?.toString())
            return@MockEngine if (answer == null) respond("<Error/>", HttpStatusCode.NotFound) else respond(answer)
        }
        val body = request.body.toByteArray().decodeToString()

        when (path) {
            "/auth/register" ->
                if ("\"invitationCode\"" in body && "12345678" !in body) {
                    error(400, "VALIDATION_ERROR", "The invitation code is wrong, or has expired.")
                } else if (emailTaken) {
                    error(409, "DUPLICATE_RESOURCE", "Registration failed. An account already uses this email address.")
                } else {
                    registration = body
                    json("""{"userId":"user-1"}""", HttpStatusCode.Created)
                }
            "/auth/login" ->
                if (isLoginBroken) error(500, "UNKNOWN_ERROR", "Broken.") else if (password in body) tokens() else respond(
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
                        "emailVerified":$isEmailVerified,"firstName":"Ada","userType":"$userType","somethingNew":[1]}"""
                )
            }
            "/me/password" -> ifSignedIn(request) {
                val change = Json.parseToJsonElement(body).jsonObject.mapValues { it.value.jsonPrimitive.content }
                when {
                    change["currentPassword"] != password -> respond(
                        """{"code":"CURRENT_PASSWORD_NOT_VERIFIED","message":"No."}""", HttpStatusCode.Forbidden, JSON,
                    )
                    change["newPassword"] == password -> respond(
                        """{"code":"PASSWORD_REUSE_NOT_ALLOWED","message":"No."}""", HttpStatusCode.BadRequest, JSON,
                    )
                    else -> {
                        password = change.getValue("newPassword")
                        endSession()
                        respond("", HttpStatusCode.NoContent)
                    }
                }
            }
            "/me/sessions" -> ifSignedIn(request) {
                endSession()
                respond("", HttpStatusCode.NoContent)
            }
            in sessions.map { "/therapy-sessions/${it.id}/reports" } -> ifSignedIn(request) {
                if (lastReport.isNotEmpty()) return@ifSignedIn error(409, "DUPLICATE_RESOURCE", "Already reported.")
                lastReport = body
                json("""{"id":"r","supportSuggested":${"UPSETTING" in body}}""", HttpStatusCode.Created)
            }
            "/management/content-reports" -> ifSignedIn(request) {
                val isOpen = request.url.parameters["status"] == "OPEN"
                json(if (isOpen) reports.values.joinToString(",", "[", "]") else "[]")
            }
            in reports.keys.map { "/management/content-reports/$it" } -> ifSignedIn(request) {
                reports -= path.substringAfterLast("/")
                decisions += body
                respond("", HttpStatusCode.NoContent)
            }
            "/me/email-verification/confirm" -> ifSignedIn(request) {
                if ("12345678" in body) {
                    isEmailVerified = true
                    respond("", HttpStatusCode.NoContent)
                } else {
                    error(400, "VALIDATION_ERROR", "The code is wrong or has expired.")
                }
            }
            "/therapy-sessions" -> {
                val offset = request.url.parameters["offset"]?.toInt() ?: 0
                json(sessions.drop(offset).take(100).joinToString(",", "[", "]") { it.summary })
            }
            in sessions.map { "/therapy-sessions/${it.id}" } ->
                json(sessions.first { path.endsWith("/${it.id}") }.details)
            in sessions.flatMap { session -> session.media.map { "/therapy-sessions/${session.id}/assets/${it.id}/download" } } ->
                json(storage.downloadLink(path.split("/")[4]))
            "/crisis-resources" -> json(helpLines)
            "/me/recommendations" -> ifSignedIn(request) {
                json(
                    """{"recommenderVersion":"rules-1","personalized":false,"supportSuggested":$supportSuggested,"recommendations":""" +
                        sessions.joinToString(",", "[", "]") { """{"session":${it.summary},"reasons":$reasons}""" } + "}"
                )
            }
            "/me/therapy-runs" -> ifSignedIn(request) {
                val before = request.url.parameters["startedBefore"]?.let(Instant::parse)
                val page = storedRuns.values.sortedByDescending { it.first }
                    .filter { before == null || it.first < before }.take(100)
                json(page.joinToString(",", "[", "]") { it.second })
            }
            in runPaths(path) -> ifSignedIn(request) {
                val id = path.substringAfterLast("/")
                if (request.method == HttpMethod.Delete) {
                    if (storedRuns.remove(id) == null) return@ifSignedIn error(404, "NOT_FOUND", "Not here.")
                    return@ifSignedIn respond("", HttpStatusCode.NoContent)
                }
                runs += id to body
                val run = Json.parseToJsonElement(body).jsonObject
                val seconds = run.getValue("modules").jsonArray.sumOf { it.jsonObject.getValue("activeSeconds").jsonPrimitive.int }
                storedRuns[id] = Instant.parse(run.getValue("startedAt").jsonPrimitive.content) to JsonObject(
                    run + mapOf("id" to JsonPrimitive(id), "sessionTitle" to JsonPrimitive("Stored"), "activeSeconds" to JsonPrimitive(seconds))
                ).toString()
                json("{}")
            }
            "/me/consents" -> ifSignedIn(request) {
                json("""[{"type":"PERSONALIZATION","granted":$isPersonalized,"decidedAt":null},{"type":"ANALYTICS","granted":true}]""")
            }
            "/me/consents/PERSONALIZATION" -> ifSignedIn(request) {
                isPersonalized = "true" in body
                json("{}")
            }
            "/me/content-preferences" -> ifSignedIn(request) {
                if (request.method == HttpMethod.Put) avoided = body
                json(avoided)
            }
            "/me/reminders" -> ifSignedIn(request) {
                if (request.method == HttpMethod.Put) {
                    val isComplete = listOf(
                        "reminderEnabled", "frequency", "reminderTime", "quietFrom", "quietUntil", "nudgeEnabled", "timeZone",
                    ).all { "\"$it\"" in body }
                    if (!isComplete) return@ifSignedIn error(400, "INVALID_REQUEST", "Something is missing.")
                    reminders = body
                }
                json("""{"settings":$reminders,"nextReminderAt":null,"nextNudgeAt":null}""")
            }
            "/me/export" -> ifSignedIn(request) { json("""{"profile":{"firstName":"Ada"},"therapyRuns":[]}""") }
            "/me/deletion" -> ifSignedIn(request) {
                when {
                    request.method == HttpMethod.Get -> json(deletionPlan)
                    PASSWORD in body -> respond("", HttpStatusCode.NoContent)
                    else -> respond(
                        """{"code":"CURRENT_PASSWORD_NOT_VERIFIED","message":"No."}""", HttpStatusCode.Forbidden, JSON,
                    )
                }
            }
            "/management/invitations" -> ifSignedIn(request) {
                if (request.method == HttpMethod.Get) {
                    return@ifSignedIn json(invitations.keys.joinToString(",", "[", "]", transform = ::invitation))
                }
                val new = Json.parseToJsonElement(body).jsonObject
                val address = new.getValue("emailAddress").jsonPrimitive.content
                if (address == "ada@example.org") return@ifSignedIn error(409, "CONFLICT", "Has an account.")
                invitations[address] = new.getValue("userType").jsonPrimitive.int
                json(invitation(address), HttpStatusCode.Created)
            }
            in invitations.keys.map { "/management/invitations/$it" } -> ifSignedIn(request) {
                invitations -= path.substringAfterLast("/")
                respond("", HttpStatusCode.NoContent)
            }
            "/auth/password-reset" -> respond("", HttpStatusCode.Accepted)
            else -> if (path.startsWith("/management/therapy-sessions")) {
                ifSignedIn(request) {
                    val answer = editor.answer(request.method, path, body)
                    if (answer.status >= 400) error(answer.status, answer.text, "No.") else respond(
                        answer.text, HttpStatusCode.fromValue(answer.status), JSON,
                    )
                }
            } else if (path.startsWith("/therapy-sessions/")) {
                error(404, "NOT_FOUND", "Not here.")
            } else {
                respond("", HttpStatusCode.NoContent)
            }
        }
    }

    private fun invitation(address: String): String {
        val role = listOf("POST_MODERATOR", "EVENTS_MODERATOR", "PSYCHOLOGIST", "ADMIN_EXEC", "DEV")[invitations.getValue(address) - 1]
        val expiresAt = Clock.System.now() + 7.days - 1.minutes
        return """{"id":"$address","emailAddress":"$address","userType":"$role","createdAt":"x","expiresAt":"$expiresAt"}"""
    }

    private fun runPaths(path: String) = if (path.startsWith("/me/therapy-runs/")) listOf(path) else emptyList()

    /** Makes the current access token too old. The refresh token still works. */
    fun expireAccessToken() {
        expired = valid
    }

    /** As after changing the password on another device. */
    fun endSession() {
        valid += 100
    }

    private var expired = 0

    fun services(store: SessionStore = MemorySessionStore(), folder: String? = null) =
        AppServices(engine, store, folder?.let { Storage(it, FakeVault) }, planned::add)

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

internal class FakeSession(
    val id: String,
    private val title: String,
    private val goals: List<String>,
    private val cautions: List<String> = emptyList(),
    private val steps: List<String>? = null,
    private val cover: MediaFile? = null,
    /** Belongs to every step. */
    private val stepMedia: List<MediaFile> = emptyList(),
) {
    val media get() = listOfNotNull(cover) + stepMedia

    private val shared
        get() = """"id":"$id","title":"$title","description":"Slow down with $title.","tagline":null,
            "intensity":"GENTLE","goalTags":${goals.quoted()},"contraindications":${cautions.quoted()},
            "moduleCount":2,"estimatedDurationMinutes":10,"somethingNew":true,"coverAsset":${Json.encodeToString(cover)}"""

    val summary get() = "{$shared}"
    val details get() = "{$shared,\"modules\":[" + (steps?.mapIndexed(::step) ?: DEFAULT_STEPS).joinToString(",") + "]}"

    private fun step(index: Int, modality: String) = """{"id":"step-$index","orderIndex":$index,
        "title":"Step $modality","whyThisHelps":"It helps.","modality":"$modality","estimatedDurationSeconds":60,
        "isSkippable":${modality == "JOURNALING"},"goal":"x","instructions":"Do $modality",
        "assets":${Json.encodeToString(stepMedia)}}"""

    private fun List<String>.quoted() = joinToString(",", "[", "]") { "\"$it\"" }

    private companion object {
        /** Not in order, and with a kind of step that the app does not know. */
        val DEFAULT_STEPS = listOf(
            """{"id":"b","orderIndex":1,"title":"Color your breath","whyThisHelps":"It keeps your hands busy.",
                "modality":"SCULPTING","estimatedDurationSeconds":480,"isSkippable":true,"instructions":"y"}""",
            """{"id":"a","orderIndex":0,"title":"Breathe","whyThisHelps":"It calms the body.",
                "modality":"BREATHING","estimatedDurationSeconds":20,"instructions":"y"}""",
        )
    }
}

/** Only makes the content unreadable, so that tests run everywhere. */
internal object FakeVault : Vault {
    override fun encrypt(bytes: ByteArray) = ByteArray(bytes.size) { (bytes[it].toInt() xor 0x5A).toByte() }

    override fun decrypt(bytes: ByteArray) = encrypt(bytes)
}

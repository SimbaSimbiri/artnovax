package com.simbiri.artnovax.editor

import com.simbiri.artnovax.media.FakeStorage
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The part of the server where sessions are written. */
internal class FakeEditor(
    private val storage: FakeStorage = FakeStorage(),
) {
    class Answer(val status: Int, val text: String = "")

    val sessions = mutableListOf<ManagedSession>()
    private var ids = 0

    fun session(
        title: String,
        author: String = "user-1",
        status: String = "DRAFT",
        steps: Int = 0,
    ) = ManagedSession(
        id = "session-${++ids}", authorId = author, title = title, description = "About $title.", status = status, version = 1,
        therapeuticPriority = "ART_SKILL", intensity = "GENTLE", locale = "en-KE", goalTags = listOf("GROUNDING"),
        contraindications = listOf("A_NEW_CAUTION"), cultureTags = listOf("Kenyan"),
        modules = List(steps) {
            ManagedStep("step-${++ids}", it, "Part ${it + 1}", "Goal", "Do this", "Because", "DRAWING", 90)
        },
        moduleCount = steps, estimatedDurationMinutes = steps * 2,
    ).also { sessions += it }

    @Synchronized
    fun answer(method: HttpMethod, path: String, body: String): Answer {
        val parts = path.removePrefix("/management/therapy-sessions").trim('/').split("/").filter { it.isNotEmpty() }
        if (parts.isEmpty()) {
            if (method == HttpMethod.Get) return Answer(200, Json.encodeToString(sessions.map { it.copy(modules = emptyList()) }))
            val new = session("New").copy(version = 1)
            sessions[sessions.lastIndex] = new.with(Json.decodeFromString(body))
            return created(new.id)
        }
        val index = sessions.indexOfFirst { it.id == parts[0] }
        if (index < 0) return Answer(404, "NOT_FOUND")
        val session = sessions[index]
        fun change(new: ManagedSession, status: Int = 204): Answer {
            sessions[index] = new.copy(moduleCount = new.modules.size)
            return Answer(status, if (status == 201) "{}" else "")
        }

        return when (parts.getOrNull(1)) {
            null -> when (method) {
                HttpMethod.Get -> Answer(200, Json.encodeToString(session))
                HttpMethod.Put -> change(session.with(Json.decodeFromString(body)))
                else -> Answer(204).also { sessions.removeAt(index) }
            }
            "versions" -> {
                val copy = session.copy(id = "session-${++ids}", version = session.version + 1, status = "DRAFT")
                sessions += copy
                created(copy.id)
            }
            "asset-uploads" -> if (parts.size == 2) Answer(201, storage.uploadLink()) else {
                val file = storage.confirm(body) ?: return Answer(409, "CONFLICT")
                val stepId = (Json.parseToJsonElement(body).jsonObject["therapyModuleId"] as? JsonPrimitive)?.contentOrNull
                change(
                    if (stepId == null) session.copy(coverAsset = file) else session.copy(
                        modules = session.modules.map { step ->
                            if (step.id == stepId) step.copy(assets = step.assets.filter { it.role != file.role } + file) else step
                        }
                    )
                )
            }
            "assets" -> if (method == HttpMethod.Get) Answer(200, storage.downloadLink(parts[2])) else change(
                session.copy(
                    coverAsset = session.coverAsset?.takeIf { it.id != parts[2] },
                    modules = session.modules.map { step -> step.copy(assets = step.assets.filter { it.id != parts[2] }) },
                )
            )
            "lifecycle" -> change(
                session.copy(
                    status = when (parts[2]) {
                        "submit-for-review" -> "IN_REVIEW"
                        "return-to-draft" -> "DRAFT"
                        "publish" -> "PUBLISHED"
                        else -> "ARCHIVED"
                    }
                )
            )
            else -> changeSteps(session, parts.getOrNull(2), method, body)?.let { change(session.copy(modules = it.first), it.second) }
                ?: Answer(404, "NOT_FOUND")
        }
    }

    private fun changeSteps(
        session: ManagedSession,
        stepId: String?,
        method: HttpMethod,
        body: String,
    ): Pair<List<ManagedStep>, Int>? {
        val json = Json.parseToJsonElement(body.ifEmpty { "{}" }).jsonObject
        fun step(id: String, position: Int): ManagedStep = Json.decodeFromString(
            JsonObject(json + mapOf("id" to JsonPrimitive(id), "orderIndex" to JsonPrimitive(position))).toString()
        )
        val steps = session.steps

        return when {
            stepId == null -> steps + step("step-${++ids}", json.getValue("orderIndex").jsonPrimitive.int) to 201
            stepId == "reorder" -> {
                val order = (json.getValue("orderedModuleIds") as JsonArray).jsonArray.map { it.jsonPrimitive.content }
                steps.map { it.copy(orderIndex = order.indexOf(it.id)) } to 204
            }
            steps.none { it.id == stepId } -> null
            method == HttpMethod.Delete ->
                steps.filter { it.id != stepId }.mapIndexed { index, step -> step.copy(orderIndex = index) } to 204
            else -> steps.map { if (it.id == stepId) step(stepId, it.orderIndex) else it } to 204
        }
    }

    private fun created(id: String) = Answer(201, """{"therapySessionId":"$id","status":"DRAFT","version":1}""")

    private fun ManagedSession.with(info: SessionInfo) = copy(
        title = info.title, description = info.description, tagline = info.tagline, intensity = info.intensity,
        therapeuticPriority = info.therapeuticPriority, locale = info.locale, goalTags = info.goalTags,
        contraindications = info.contraindications, cultureTags = info.cultureTags,
    )
}

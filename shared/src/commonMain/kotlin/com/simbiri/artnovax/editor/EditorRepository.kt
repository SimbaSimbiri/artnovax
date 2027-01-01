package com.simbiri.artnovax.editor

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.breathing.BreathingGuide
import com.simbiri.artnovax.media.MediaFile
import com.simbiri.artnovax.media.MediaRepository
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import kotlinx.serialization.Serializable

/**
 * Sessions before, during and after publishing. Works only online, because
 * several people may work with the same session.
 */
class EditorRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
    private val media: MediaRepository,
) {
    /** The own ones, and for reviewers those of everyone. */
    suspend fun loadSessions(): ApiResult<List<ManagedSession>> {
        val sessions = mutableListOf<ManagedSession>()

        do {
            val page = accounts.authorized {
                client.get<List<ManagedSession>>("$PATH?limit=$PAGE_SIZE&offset=${sessions.size}", it)
            }
            when (page) {
                is ApiResult.Failure -> return page
                is ApiResult.Success -> sessions += page.data
            }
        } while (page.data.size == PAGE_SIZE)

        // A session created in between moves others to the next page.
        return ApiResult.Success(sessions.distinctBy { it.id })
    }

    suspend fun load(id: String): ApiResult<ManagedSession> = accounts.authorized { client.get("$PATH/$id", it) }

    /** Returns the ID of the new draft. */
    suspend fun create(info: SessionInfo): ApiResult<String> =
        accounts.authorized { client.post<_, CreatedDto>(PATH, info, it) }.id()

    suspend fun update(
        id: String,
        info: SessionInfo,
    ): ApiResult<Unit> = accounts.authorized { client.put("$PATH/$id", info, it) }

    suspend fun delete(id: String): ApiResult<Unit> = accounts.authorized { client.delete("$PATH/$id", it) }

    suspend fun addStep(
        sessionId: String,
        position: Int,
        step: StepContent,
    ): ApiResult<Unit> = accounts.authorized {
        client.post("$PATH/$sessionId/modules", NewStepDto(position, step), it)
    }

    suspend fun updateStep(
        sessionId: String,
        stepId: String,
        step: StepContent,
    ): ApiResult<Unit> = accounts.authorized { client.put("$PATH/$sessionId/modules/$stepId", step, it) }

    suspend fun deleteStep(
        sessionId: String,
        stepId: String,
    ): ApiResult<Unit> = accounts.authorized { client.delete("$PATH/$sessionId/modules/$stepId", it) }

    suspend fun removeMedia(
        sessionId: String,
        file: MediaFile,
    ): ApiResult<Unit> = media.remove(sessionId, file)

    suspend fun reorder(
        sessionId: String,
        stepIds: List<String>,
    ): ApiResult<Unit> = accounts.authorized { client.put("$PATH/$sessionId/modules/reorder", OrderDto(stepIds), it) }

    suspend fun change(
        sessionId: String,
        change: StageChange,
    ): ApiResult<Unit> = accounts.authorized {
        client.postWithoutBody("$PATH/$sessionId/lifecycle/${change.path}", it)
    }

    /** Copies a published session into a draft and returns its ID. */
    suspend fun revise(sessionId: String): ApiResult<String> =
        accounts.authorized { client.postWithoutBody<CreatedDto>("$PATH/$sessionId/versions", it) }.id()

    private fun ApiResult<CreatedDto>.id(): ApiResult<String> = when (this) {
        is ApiResult.Success -> ApiResult.Success(data.therapySessionId)
        is ApiResult.Failure -> this
    }

    @Serializable
    private class CreatedDto(val therapySessionId: String)

    @Serializable
    private class OrderDto(val orderedModuleIds: List<String>)

    @Serializable
    private class NewStepDto(
        val orderIndex: Int,
        val title: String,
        val goal: String,
        val instructions: String,
        val whyThisHelps: String,
        val modality: String,
        val estimatedDurationSeconds: Int,
        val isSkippable: Boolean,
        val isRepeatable: Boolean,
        val videoUrl: String?,
        val breathing: BreathingGuide?,
    ) {
        constructor(position: Int, step: StepContent) : this(
            position, step.title, step.goal, step.instructions, step.whyThisHelps, step.modality,
            step.estimatedDurationSeconds, step.isSkippable, step.isRepeatable, step.videoUrl, step.breathing,
        )
    }

    private companion object {
        const val PATH = "/management/therapy-sessions"
        const val PAGE_SIZE = 100
    }
}

enum class StageChange(
    internal val path: String,
) {
    SUBMIT("submit-for-review"),
    RETURN("return-to-draft"),
    PUBLISH("publish"),
    ARCHIVE("archive"),
}

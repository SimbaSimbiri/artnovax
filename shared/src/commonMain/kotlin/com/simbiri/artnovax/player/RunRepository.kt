package com.simbiri.artnovax.player

import com.simbiri.artnovax.Storage
import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.AccountState
import com.simbiri.artnovax.catalog.SessionDetails
import com.simbiri.artnovax.drawing.Stroke
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.minutes

/**
 * Keeps what the user did in sessions, first on the device and then on the
 * server. Everything works offline and is sent later.
 */
class RunRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
    storage: Storage?,
    private val scope: CoroutineScope,
) {
    private val files = storage?.let(::RunFiles)
    private val mutableRuns = MutableStateFlow<Map<String, Run>>(emptyMap())

    /** Of every user who logged in since the app started. */
    val runs: StateFlow<Map<String, Run>> = mutableRuns.asStateFlow()

    /** The user whose files have been read. */
    private val loadedUser = MutableStateFlow<String?>(null)

    /** Only one write at a time, so that an older one never comes last. */
    private val writing = Mutex()
    private val syncRequests = Channel<Unit>(Channel.CONFLATED)
    private val drawings = mutableMapOf<String, List<Stroke>>()

    init {
        scope.launch {
            accounts.state.map { (it as? AccountState.SignedIn)?.account?.userId }.distinctUntilChanged()
                .collectLatest { userId ->
                    if (userId != null) {
                        load(userId)
                        keepSyncing(userId)
                    }
                }
        }
    }

    /** Waits for the files of the current user. */
    suspend fun unfinishedRun(
        sessionId: String,
    ): Run? {
        val userId = currentUserId() ?: return null
        loadedUser.first { it == userId }
        return runs.value.unfinished(userId, sessionId)
    }

    /** Null when nobody is signed in. Kept only once it is saved. */
    fun newRun(
        session: SessionDetails,
    ): Run? = currentUserId()?.let { Run.of(session, it) }

    /** Returns at once. The newest version is written shortly after. */
    fun save(
        run: Run,
        thenSync: Boolean = false,
    ) {
        mutableRuns.update { it + (run.id to run) }
        scope.launch {
            writing.withLock { runs.value[run.id]?.let { files?.write(it) } }
            if (thenSync) syncRequests.trySend(Unit)
        }
    }

    suspend fun drawing(
        run: Run,
        stepId: String,
    ): List<Stroke> = writing.withLock { drawings[run.id + stepId] ?: files?.readDrawing(run, stepId) }.orEmpty()

    /** Drawings stay on the device. */
    fun saveDrawing(
        run: Run,
        stepId: String,
        strokes: List<Stroke>,
    ) {
        scope.launch {
            writing.withLock {
                if (files == null) drawings[run.id + stepId] = strokes else files.writeDrawing(run, stepId, strokes)
            }
        }
    }

    private suspend fun load(
        userId: String,
    ) {
        val saved = writing.withLock { files?.readRuns(userId).orEmpty() }
        // Runs in memory are newer.
        mutableRuns.update { current -> saved.associateBy { it.id } + current }
        loadedUser.value = userId
    }

    /** Tries again from time to time, for example until the device is online. */
    private suspend fun keepSyncing(
        userId: String,
    ): Nothing {
        while (true) {
            runs.value.values.filter { it.userId == userId && it.isWaitingForSync }.forEach { sync(it) }
            withTimeoutOrNull(RETRY_AFTER) { syncRequests.receive() }
        }
    }

    private suspend fun sync(
        run: Run,
    ) {
        val result = accounts.authorized { token ->
            client.put<RunDto, Unit>("/me/therapy-runs/${run.id}", RunDto.of(run), token)
        }
        if (result !is ApiResult.Success) return

        // The user may have continued in the meantime.
        mutableRuns.update { current ->
            current[run.id]?.let { current + (run.id to it.copy(syncedAt = run.updatedAt)) } ?: current
        }
        writing.withLock { runs.value[run.id]?.let { files?.write(it) } }
    }

    private fun currentUserId(): String? = (accounts.state.value as? AccountState.SignedIn)?.account?.userId

    @Serializable
    private class RunDto(
        val therapySessionId: String,
        val status: RunStatus,
        val startedAt: String,
        val endedAt: String?,
        val moodBefore: Int?,
        val moodAfter: Int?,
        val rating: Int?,
        val reflectionNote: String?,
        val modules: List<ModuleDto>,
        val updatedAt: String,
    ) {
        companion object {
            fun of(run: Run) = RunDto(
                therapySessionId = run.session.id,
                status = run.status,
                startedAt = run.startedAt,
                endedAt = run.endedAt,
                moodBefore = run.moodBefore,
                moodAfter = run.moodAfter,
                rating = run.rating,
                reflectionNote = run.reflection.trim().ifEmpty { null },
                modules = run.progress.map { (id, step) ->
                    ModuleDto(id, step.status, step.activeSeconds, step.updatedAt)
                },
                updatedAt = run.updatedAt,
            )
        }
    }

    @Serializable
    private class ModuleDto(
        val therapyModuleId: String,
        val status: StepStatus,
        val activeSeconds: Int,
        val updatedAt: String,
    )

    private companion object {
        val RETRY_AFTER = 2.minutes
    }
}

/** The one that the user would continue. */
internal fun Map<String, Run>.unfinished(
    userId: String,
    sessionId: String,
): Run? = values.filter { it.userId == userId && it.session.id == sessionId && it.isUnfinished }
    .maxByOrNull { it.updatedAt }

package com.simbiri.artnovax.catalog

import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.network.isNotFound
import com.simbiri.artnovax.storage.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The published sessions. What was loaded once stays on the device, so it can
 * be read offline. The content is public and therefore not encrypted.
 */
class CatalogRepository(
    private val client: ApiClient,
    folder: String?,
) {
    private val file = folder?.let { AtomicFile(it, "catalog.json") }
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var copy: Copy? = null

    suspend fun savedSessions(): List<SessionSummary>? = mutex.withLock { read().sessions }

    suspend fun savedDetails(id: String): SessionDetails? = mutex.withLock { read().details[id] }

    /** The hashes of all pictures and recordings of saved sessions. */
    suspend fun usedMedia(): Set<String> = mutex.withLock {
        read().details.values.flatMapTo(mutableSetOf()) { details -> details.media.map { it.sha256 } }
    }

    suspend fun loadSessions(): ApiResult<List<SessionSummary>> {
        val sessions = mutableListOf<SessionSummary>()

        do {
            val page = client.get<List<SessionSummary>>("/therapy-sessions?limit=$PAGE_SIZE&offset=${sessions.size}")
            when (page) {
                is ApiResult.Failure -> return page
                is ApiResult.Success -> sessions += page.data
            }
        } while (page.data.size == PAGE_SIZE)

        // A session published in between moves others to the next page.
        val complete = sessions.distinctBy { it.id }
        change { saved ->
            val ids = complete.mapTo(mutableSetOf()) { it.id }
            Copy(complete, saved.details.filterKeys { it in ids })
        }
        return ApiResult.Success(complete)
    }

    suspend fun loadDetails(
        id: String,
    ): ApiResult<SessionDetails> {
        val result = client.get<SessionDetails>("/therapy-sessions/$id")

        if (result is ApiResult.Success) {
            change { it.copy(details = it.details + (id to result.data)) }
        } else if (result.isNotFound()) {
            change { saved -> Copy(saved.sessions?.filter { it.id != id }, saved.details - id) }
        }
        return result
    }

    private suspend fun change(
        change: (Copy) -> Copy,
    ) = mutex.withLock {
        val new = change(read())
        copy = new

        withContext(Dispatchers.Default) {
            try {
                file?.write(json.encodeToString(new).encodeToByteArray())
            } catch (_: Exception) {
                // For example a full disk. The app then only works online.
            }
        }
    }

    private suspend fun read(): Copy = copy ?: withContext(Dispatchers.Default) {
        try {
            file?.read()?.let { json.decodeFromString<Copy>(it.decodeToString()) }
        } catch (_: Exception) {
            // Damaged, or written by an incompatible version.
            null
        } ?: Copy()
    }.also { copy = it }

    @Serializable
    private data class Copy(
        /** Null until the list was loaded for the first time. */
        val sessions: List<SessionSummary>? = null,
        val details: Map<String, SessionDetails> = emptyMap(),
    )

    private companion object {
        const val PAGE_SIZE = 100
    }
}

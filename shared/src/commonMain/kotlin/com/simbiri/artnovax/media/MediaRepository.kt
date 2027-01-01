package com.simbiri.artnovax.media

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.storage.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.serialization.Serializable

/**
 * Pictures and recordings of sessions. What was loaded once stays on the
 * device, so it can be used offline and costs no more data. The content is
 * public and therefore not encrypted.
 */
class MediaRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
    folder: String?,
) {
    private val folder = "${folder ?: temporaryFolder()}/media"

    /** One download after the other, so that nothing is loaded twice. */
    private val loading = Mutex()
    /** Hashes that were asked for since the app started. Only used while [loading] is locked. */
    private val inUse = mutableSetOf<String>()
    private val mutableKept = MutableStateFlow<Set<String>>(emptySet())

    /** The hashes of all files on this device. */
    val kept: StateFlow<Set<String>> = mutableKept.asStateFlow()

    /** Returns where the file is, after loading it if necessary. */
    suspend fun load(
        owner: MediaOwner,
        file: MediaFile,
    ): ApiResult<String> {
        if (!HASH.matches(file.sha256)) return ApiResult.Failure(ApiError.Server)

        return loading.withLock {
            inUse += file.sha256
            val path = "$folder/${file.sha256}"
            if (withContext(Dispatchers.Default) { sizeOf(path) } == file.sizeBytes) {
                mutableKept.update { it + file.sha256 }
                return@withLock ApiResult.Success(path)
            }
            when (val content = download(owner, file)) {
                is ApiResult.Failure -> content
                is ApiResult.Success -> keep(content.data, path, file.sha256)
            }
        }
    }

    /** Stops at the first file that cannot be loaded. */
    suspend fun loadAll(
        owner: MediaOwner,
        files: List<MediaFile>,
        onProgress: (loaded: Int) -> Unit,
    ): ApiResult<Unit> {
        files.forEachIndexed { index, file ->
            val result = load(owner, file)
            if (result is ApiResult.Failure) return result
            onProgress(index + 1)
        }
        return ApiResult.Success(Unit)
    }

    /**
     * Deletes everything that does not belong to the [used] hashes. Keeps what
     * was loaded since the app started, because a screen may be showing it.
     */
    suspend fun clean(
        used: Set<String>,
    ) = loading.withLock {
        withContext(Dispatchers.Default) {
            val needed = used + inUse
            val names = attempt { SystemFileSystem.list(Path(folder)).map { it.name } }.orEmpty()
            names.filter { it !in needed }.forEach { attempt { SystemFileSystem.delete(Path(folder, it)) } }
            mutableKept.value = names.filterTo(mutableSetOf()) { it in needed }
        }
    }

    /** Replaces an earlier file with the same purpose. The cover has no [stepId]. */
    suspend fun upload(
        sessionId: String,
        stepId: String?,
        media: NewMedia,
        altText: String?,
        transcript: String?,
        isOutline: Boolean = false,
    ): ApiResult<Unit> {
        val hash = withContext(Dispatchers.Default) { sha256Of(media.bytes) }
        val description = FileDto(
            therapyModuleId = stepId,
            role = when {
                stepId == null -> "SESSION_COVER"
                isOutline -> MediaFile.OUTLINE
                media.isPicture -> "PRIMARY_MEDIA"
                else -> "BACKGROUND_AUDIO"
            },
            mediaType = if (media.isPicture) "IMAGE" else "AUDIO",
            mimeType = media.mimeType,
            sizeBytes = media.bytes.size.toLong(),
            sha256 = hash,
            altText = altText,
            transcript = transcript,
        )
        val path = "$MANAGEMENT/$sessionId/asset-uploads"
        val grant = accounts.authorized { client.post<_, UploadDto>(path, description, it) }
        if (grant is ApiResult.Failure) return grant
        val upload = (grant as ApiResult.Success).data

        val sent = client.upload(upload.uploadUrl, upload.requiredHeaders, media.bytes, media.mimeType)
        if (sent is ApiResult.Failure) return sent

        return accounts.authorized {
            client.post("$path/confirm", description.copy(storageKey = upload.storageKey), it)
        }
    }

    suspend fun remove(
        sessionId: String,
        file: MediaFile,
    ): ApiResult<Unit> = accounts.authorized { client.delete("$MANAGEMENT/$sessionId/assets/${file.id}", it) }

    private suspend fun download(
        owner: MediaOwner,
        file: MediaFile,
    ): ApiResult<ByteArray> {
        val address = if (owner.isPublished) {
            client.get<DownloadDto>("/therapy-sessions/${owner.sessionId}/assets/${file.id}/download")
        } else {
            accounts.authorized { client.get<DownloadDto>("$MANAGEMENT/${owner.sessionId}/assets/${file.id}/download", it) }
        }
        return when (address) {
            is ApiResult.Failure -> address
            is ApiResult.Success -> client.download(address.data.downloadUrl)
        }
    }

    private suspend fun keep(
        content: ByteArray,
        path: String,
        hash: String,
    ): ApiResult<String> = withContext(Dispatchers.Default) {
        // Damaged on the way, or replaced by someone.
        if (sha256Of(content) != hash) return@withContext ApiResult.Failure(ApiError.Server)
        val isKept = attempt { AtomicFile(folder, hash).write(content) } != null
        if (!isKept) return@withContext ApiResult.Failure(ApiError.Server)

        mutableKept.update { it + hash }
        ApiResult.Success(path)
    }

    private fun sizeOf(path: String): Long? = attempt { SystemFileSystem.metadataOrNull(Path(path))?.size }

    /** For example with a full disk. */
    private inline fun <T> attempt(
        action: () -> T,
    ): T? = try {
        action()
    } catch (_: Exception) {
        null
    }

    @Serializable
    private data class FileDto(
        val therapyModuleId: String?,
        val role: String,
        val mediaType: String,
        val mimeType: String,
        val sizeBytes: Long,
        val sha256: String,
        val altText: String?,
        val transcript: String?,
        val storageKey: String = "",
    )

    @Serializable
    private class UploadDto(
        val uploadUrl: String,
        val storageKey: String,
        val requiredHeaders: Map<String, String>,
    )

    @Serializable
    private class DownloadDto(val downloadUrl: String)

    private companion object {
        const val MANAGEMENT = "/management/therapy-sessions"

        /** The hash becomes a file name, so nothing else is accepted. */
        val HASH = Regex("[0-9a-f]{64}")
    }
}

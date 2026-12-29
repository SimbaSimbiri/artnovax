package com.simbiri.artnovax.player

import com.simbiri.artnovax.Storage
import com.simbiri.artnovax.drawing.Stroke
import com.simbiri.artnovax.storage.AtomicFile
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.serialization.json.Json

/**
 * Encrypted files of runs and drawings, in one folder for each user. Never
 * throws: what cannot be read counts as missing.
 */
internal class RunFiles(
    private val storage: Storage,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun readRuns(
        userId: String,
    ): List<Run> = names(userId).filter { it.endsWith(RUN) }.mapNotNull { name ->
        read(userId, name)?.let { json.decodeFromString<Run>(it) }
    }

    fun write(run: Run) = write(run.userId, run.id + RUN, json.encodeToString(run))

    fun readDrawing(
        run: Run,
        stepId: String,
    ): List<Stroke>? = read(run.userId, drawingName(run, stepId))
        ?.let { json.decodeFromString<DrawingFile>(it).toStrokes() }

    fun writeDrawing(
        run: Run,
        stepId: String,
        strokes: List<Stroke>,
    ) = write(run.userId, drawingName(run, stepId), json.encodeToString(DrawingFile.of(strokes)))

    private fun drawingName(run: Run, stepId: String) = "${run.id}.$stepId.drawing"

    private fun folder(userId: String) = Path(storage.folder, "runs", userId).toString()

    private fun names(userId: String): List<String> = attempt {
        SystemFileSystem.list(Path(folder(userId))).map { it.name }
    }.orEmpty()

    private fun read(
        userId: String,
        name: String,
    ): String? = attempt { AtomicFile(folder(userId), name).read()?.let { storage.vault.decrypt(it).decodeToString() } }

    private fun write(
        userId: String,
        name: String,
        text: String,
    ) {
        // For example on a full disk. The user can still finish the session.
        attempt { AtomicFile(folder(userId), name).write(storage.vault.encrypt(text.encodeToByteArray())) }
    }

    private fun <T> attempt(
        action: () -> T,
    ): T? = try {
        action()
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val RUN = ".run"
    }
}

package com.simbiri.artnovax.player

import com.simbiri.artnovax.Storage
import com.simbiri.artnovax.journey.PastRun
import com.simbiri.artnovax.reminders.SavedReminders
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
        read(userId, name)?.let { attempt { json.decodeFromString<Run>(it) } }
    }

    /** Of everyone who uses this device. */
    fun readAllRuns(): List<Run> = attempt { SystemFileSystem.list(Path(storage.folder, "runs")).map { it.name } }
        .orEmpty().flatMap(::readRuns)

    fun write(run: Run) = write(run.userId, run.id + RUN, json.encodeToString(run))

    /** Removes the run together with its drawings. */
    fun delete(
        userId: String,
        runId: String,
    ) = names(userId).filter { it.startsWith("$runId.") }.forEach { name ->
        attempt { AtomicFile(folder(userId), name).delete() }
    }

    fun deleteAll(userId: String) {
        names(userId).forEach { name -> attempt { AtomicFile(folder(userId), name).delete() } }
        attempt { SystemFileSystem.delete(Path(folder(userId)), mustExist = false) }
    }

    fun readHistory(userId: String): List<PastRun>? = read(userId, HISTORY)
        ?.let { attempt { json.decodeFromString<List<PastRun>>(it) } }

    fun writeHistory(
        userId: String,
        history: List<PastRun>,
    ) = write(userId, HISTORY, json.encodeToString(history))

    fun readReminders(userId: String): SavedReminders? = read(userId, REMINDERS)
        ?.let { attempt { json.decodeFromString<SavedReminders>(it) } }

    fun writeReminders(
        userId: String,
        reminders: SavedReminders,
    ) = write(userId, REMINDERS, json.encodeToString(reminders))

    fun readDrawing(
        run: Run,
        stepId: String,
    ): Drawing? = read(run.userId, drawingName(run, stepId))
        ?.let { attempt { json.decodeFromString<DrawingFile>(it).toDrawing() } }

    fun writeDrawing(
        run: Run,
        stepId: String,
        drawing: Drawing,
    ) = write(run.userId, drawingName(run, stepId), json.encodeToString(DrawingFile.of(drawing)))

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
        const val HISTORY = "history"
        const val REMINDERS = "reminders"
    }
}

package com.simbiri.artnovax.account

import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/** Replaces its content in one step, so a crash never leaves half a file. */
internal class SessionFile(
    folder: String,
) {
    private val parent = Path(folder)
    private val file = Path(folder, "session")
    private val replacement = Path(folder, "session.new")

    fun read(): ByteArray? =
        if (SystemFileSystem.exists(file)) SystemFileSystem.source(file).buffered().use { it.readByteArray() } else null

    fun write(bytes: ByteArray) {
        SystemFileSystem.createDirectories(parent)
        SystemFileSystem.sink(replacement).buffered().use { it.write(bytes) }
        SystemFileSystem.atomicMove(replacement, file)
    }

    fun delete() {
        SystemFileSystem.delete(file, mustExist = false)
        SystemFileSystem.delete(replacement, mustExist = false)
    }
}

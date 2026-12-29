package com.simbiri.artnovax.storage

import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/** Replaces its content in one step, so a crash never leaves half a file. */
internal class AtomicFile(
    folder: String,
    name: String,
) {
    private val parent = Path(folder)
    private val file = Path(folder, name)
    private val replacement = Path(folder, "$name.new")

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

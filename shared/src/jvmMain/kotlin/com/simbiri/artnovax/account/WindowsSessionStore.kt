package com.simbiri.artnovax.account

import com.sun.jna.platform.win32.Crypt32Util
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Encrypts the session with the Windows account of the user, so other users
 * and other computers cannot read it.
 */
class WindowsSessionStore(
    folder: File = File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), "ArtNovaX"),
) : SessionStore {
    private val file = SessionFile(folder.path)

    override suspend fun load(): Session? = withContext(Dispatchers.IO) {
        try {
            file.read()?.let { Json.decodeFromString<Session>(Crypt32Util.cryptUnprotectData(it).decodeToString()) }
        } catch (_: Exception) {
            file.delete()
            null
        }
    }

    override suspend fun save(session: Session) = withContext(Dispatchers.IO) {
        try {
            file.write(Crypt32Util.cryptProtectData(Json.encodeToString(session).encodeToByteArray()))
        } catch (_: Exception) {
            // The old session no longer works, so it must not be used again.
            file.delete()
        }
    }

    override suspend fun clear() = withContext(Dispatchers.IO) { file.delete() }
}

/** Forgets the session when the app closes. */
class MemorySessionStore(
    private var session: Session? = null,
) : SessionStore {
    override suspend fun load() = session

    override suspend fun save(session: Session) {
        this.session = session
    }

    override suspend fun clear() {
        session = null
    }
}

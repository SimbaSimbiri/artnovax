package com.simbiri.artnovax.account

import com.simbiri.artnovax.storage.AtomicFile
import com.simbiri.artnovax.storage.Vault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class EncryptedSessionStore(
    folder: String,
    private val vault: Vault,
) : SessionStore {
    private val file = AtomicFile(folder, "session")

    override suspend fun load(): Session? = withContext(Dispatchers.Default) {
        try {
            file.read()?.let { Json.decodeFromString<Session>(vault.decrypt(it).decodeToString()) }
        } catch (_: Exception) {
            // For example when the system has removed the key.
            file.delete()
            null
        }
    }

    override suspend fun save(session: Session) = withContext(Dispatchers.Default) {
        try {
            file.write(vault.encrypt(Json.encodeToString(session).encodeToByteArray()))
        } catch (_: Exception) {
            // The old session no longer works, so it must not be used again.
            file.delete()
        }
    }

    override suspend fun clear() = withContext(Dispatchers.Default) { file.delete() }
}

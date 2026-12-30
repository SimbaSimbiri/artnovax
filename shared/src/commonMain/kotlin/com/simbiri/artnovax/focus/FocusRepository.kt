package com.simbiri.artnovax.focus

import com.simbiri.artnovax.storage.AtomicFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What keeps distractions away during a session. */
@Serializable
data class FocusSettings(
    val isFullScreen: Boolean = false,
    /** Has no effect until the device allows it. */
    val isSilent: Boolean = false,
)

/** Remembers the choices for this device, whoever is signed in. */
class FocusRepository(
    folder: String?,
    private val scope: CoroutineScope,
) {
    private val file = folder?.let { AtomicFile(it, "focus.json") }
    private val mutex = Mutex()
    private val mutableSettings = MutableStateFlow(FocusSettings())
    val settings: StateFlow<FocusSettings> = mutableSettings.asStateFlow()

    init {
        scope.launch {
            mutex.withLock {
                val saved = attempt { file?.read()?.let { JSON.decodeFromString<FocusSettings>(it.decodeToString()) } }
                // The user may already have chosen something.
                if (saved != null) mutableSettings.compareAndSet(FocusSettings(), saved)
            }
        }
    }

    fun change(
        change: FocusSettings.() -> FocusSettings,
    ) {
        mutableSettings.update(change)
        scope.launch {
            mutex.withLock { attempt { file?.write(JSON.encodeToString(settings.value).encodeToByteArray()) } }
        }
    }

    /** Losing these choices is harmless, so problems with the file are ignored. */
    private inline fun <T> attempt(
        action: () -> T,
    ): T? = try {
        action()
    } catch (_: Exception) {
        null
    }

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

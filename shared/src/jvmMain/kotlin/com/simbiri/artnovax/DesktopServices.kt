package com.simbiri.artnovax

import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.account.WindowsSessionStore
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File

fun desktopServices(): AppServices {
    val isWindows = System.getProperty("os.name").startsWith("Windows")
    val folder = File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), "ArtNovaX")

    return AppServices(
        engine = OkHttp.create(),
        sessionStore = if (isWindows) WindowsSessionStore(folder) else MemorySessionStore(),
        dataFolder = folder.path,
    )
}

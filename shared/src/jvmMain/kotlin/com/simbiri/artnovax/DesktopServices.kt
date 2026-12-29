package com.simbiri.artnovax

import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.account.WindowsSessionStore
import io.ktor.client.engine.okhttp.OkHttp

fun desktopServices(): AppServices {
    val isWindows = System.getProperty("os.name").startsWith("Windows")
    return AppServices(OkHttp.create(), if (isWindows) WindowsSessionStore() else MemorySessionStore())
}

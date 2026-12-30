package com.simbiri.artnovax

import com.simbiri.artnovax.account.EncryptedSessionStore
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.reminders.ReminderScheduler
import com.simbiri.artnovax.storage.WindowsVault
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File

/** Keeps nothing on other systems than Windows, where nothing is encrypted yet. */
fun desktopServices(
    reminders: ReminderScheduler,
): AppServices {
    if (!System.getProperty("os.name").startsWith("Windows")) {
        return AppServices(OkHttp.create(), MemorySessionStore(), storage = null, reminders)
    }
    val folder = File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), "ArtNovaX").path
    val vault = WindowsVault()

    return AppServices(OkHttp.create(), EncryptedSessionStore(folder, vault), Storage(folder, vault), reminders)
}

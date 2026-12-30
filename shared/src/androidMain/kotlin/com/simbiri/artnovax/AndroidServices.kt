package com.simbiri.artnovax

import android.content.Context
import com.simbiri.artnovax.account.EncryptedSessionStore
import com.simbiri.artnovax.reminders.ReminderScheduler
import com.simbiri.artnovax.storage.KeystoreVault
import io.ktor.client.engine.okhttp.OkHttp

fun androidServices(
    context: Context,
    reminders: ReminderScheduler,
): AppServices {
    val folder = context.noBackupFilesDir.path
    val vault = KeystoreVault()

    return AppServices(OkHttp.create(), EncryptedSessionStore(folder, vault), Storage(folder, vault), reminders)
}

package com.simbiri.artnovax

import android.content.Context
import com.simbiri.artnovax.account.KeystoreSessionStore
import io.ktor.client.engine.okhttp.OkHttp

fun androidServices(
    context: Context,
) = AppServices(
    engine = OkHttp.create(),
    sessionStore = KeystoreSessionStore(context.applicationContext),
    dataFolder = context.noBackupFilesDir.path,
)

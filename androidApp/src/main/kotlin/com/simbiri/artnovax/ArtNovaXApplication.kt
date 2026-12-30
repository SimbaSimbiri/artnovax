package com.simbiri.artnovax

import android.app.Application
import com.simbiri.artnovax.focus.preventForgottenSilence

class ArtNovaXApplication : Application() {
    /** Outlives the activity, which Android recreates when the screen turns. */
    val services by lazy { androidServices(this, AndroidReminders(this)) }

    override fun onCreate() {
        super.onCreate()
        preventForgottenSilence(this)
    }
}

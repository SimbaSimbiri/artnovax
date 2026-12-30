package com.simbiri.artnovax

import android.app.Application

class ArtNovaXApplication : Application() {
    /** Outlives the activity, which Android recreates when the screen turns. */
    val services by lazy { androidServices(this, AndroidReminders(this)) }
}

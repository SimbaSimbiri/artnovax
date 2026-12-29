package com.simbiri.artnovax.drawing

import android.os.Build

actual val availablePens: List<Pen> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        listOf(Pen.FAST, Pen.ANDROID_INK, Pen.STANDARD)
    } else {
        listOf(Pen.STANDARD)
    }

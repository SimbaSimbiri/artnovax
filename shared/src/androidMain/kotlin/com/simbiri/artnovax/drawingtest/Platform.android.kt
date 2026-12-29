package com.simbiri.artnovax.drawingtest

import android.os.Build
import android.os.SystemClock

internal actual fun deviceName(): String =
    "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"

internal actual fun inputClockMillis(): Long? = SystemClock.uptimeMillis()

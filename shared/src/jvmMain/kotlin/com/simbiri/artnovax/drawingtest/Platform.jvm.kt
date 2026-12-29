package com.simbiri.artnovax.drawingtest

internal actual fun deviceName(): String =
    "${System.getProperty("os.name")} ${System.getProperty("os.version")}, desktop"

internal actual fun inputClockMillis(): Long? = null

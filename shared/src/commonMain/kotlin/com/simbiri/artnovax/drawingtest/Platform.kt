package com.simbiri.artnovax.drawingtest

/** Names the device in test results. */
internal expect fun deviceName(): String

/**
 * The clock used by pointer events, or null where that clock is not known.
 */
internal expect fun inputClockMillis(): Long?

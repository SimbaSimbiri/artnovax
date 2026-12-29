package com.simbiri.artnovax.drawing

/**
 * How the current stroke appears while the user draws. Finished strokes have
 * one format for every pen, so drawings open on every device.
 */
enum class Pen {
    /** Drawn by Compose; works everywhere. */
    STANDARD,

    /** The look of finished strokes with less delay. */
    FAST,

    /** Drawn by Android Ink: smoothed, and with an even width. */
    ANDROID_INK,
}

/** The pens that work on this device, best first. */
expect val availablePens: List<Pen>

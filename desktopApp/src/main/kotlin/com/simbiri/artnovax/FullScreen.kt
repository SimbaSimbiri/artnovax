package com.simbiri.artnovax

import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lets the window fill the screen and gives it back its former size. */
internal class FullScreen(
    private val window: WindowState,
    private val scope: CoroutineScope,
) {
    private var placementBefore = window.placement
    private var restoring: Job? = null

    var isOn = false
        private set

    fun set(
        isOn: Boolean,
    ) {
        if (isOn == this.isOn) return
        this.isOn = isOn
        val isRestoring = restoring?.isActive == true
        restoring?.cancel()

        if (isOn) {
            if (!isRestoring) placementBefore = window.placement
            window.placement = WindowPlacement.Fullscreen
            return
        }
        // Compose loses track of the window when it goes from full screen to
        // maximized at once.
        window.placement = WindowPlacement.Floating
        if (placementBefore == WindowPlacement.Floating) return
        restoring = scope.launch {
            delay(RESTORE_AFTER_MILLIS)
            window.placement = placementBefore
        }
    }

    private companion object {
        const val RESTORE_AFTER_MILLIS = 150L
    }
}

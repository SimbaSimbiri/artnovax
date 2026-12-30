package com.simbiri.artnovax.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf

/** Makes the window fill the screen, or gives it back its former size. */
val LocalFullScreen = staticCompositionLocalOf<(isFullScreen: Boolean) -> Unit> { {} }

/** Windows does not let apps silence others. */
@Composable
actual fun rememberSilencer(): Silencer = Unsupported

private object Unsupported : Silencer {
    override val isSupported = false
    override val isAllowed = false

    override fun openSettings() = Unit
}

@Composable
internal actual fun KeepFocus(
    settings: FocusSettings,
) {
    if (!settings.isFullScreen) return
    val setFullScreen = LocalFullScreen.current

    DisposableEffect(setFullScreen) {
        setFullScreen(true)
        onDispose { setFullScreen(false) }
    }
}

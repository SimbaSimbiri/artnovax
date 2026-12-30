package com.simbiri.artnovax.focus

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import com.simbiri.artnovax.common.Question
import com.simbiri.artnovax.privacy.Choice
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.focus_allow
import com.simbiri.artnovax.resources.focus_allow_text
import com.simbiri.artnovax.resources.focus_full_screen
import com.simbiri.artnovax.resources.focus_open_settings
import com.simbiri.artnovax.resources.focus_silence
import com.simbiri.artnovax.resources.focus_silence_text
import org.jetbrains.compose.resources.stringResource

/** Lets sessions silence other apps, where the device can do that. */
interface Silencer {
    val isSupported: Boolean

    /** The user gives this permission in the settings of the device. */
    val isAllowed: Boolean

    fun openSettings()
}

@Composable
expect fun rememberSilencer(): Silencer

/**
 * Keeps distractions away as long as it is part of the screen. Notifications
 * return as soon as the app is in the background.
 */
@Composable
internal expect fun KeepFocus(
    settings: FocusSettings,
)

@Composable
internal fun FocusChoices(
    settings: FocusSettings,
    onChange: (FocusSettings.() -> FocusSettings) -> Unit,
    silencer: Silencer = rememberSilencer(),
) = Column {
    var isAsking by remember { mutableStateOf(false) }

    Choice(
        text = Res.string.focus_full_screen,
        isChosen = settings.isFullScreen,
        role = Role.Switch,
        onChange = { onChange { copy(isFullScreen = it) } },
    )
    if (!silencer.isSupported) return@Column

    Choice(
        text = Res.string.focus_silence,
        isChosen = settings.isSilent && silencer.isAllowed,
        role = Role.Switch,
        onChange = { if (it && !silencer.isAllowed) isAsking = true else onChange { copy(isSilent = it) } },
    )
    Text(
        text = stringResource(Res.string.focus_silence_text),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (isAsking) {
        Question(
            title = stringResource(Res.string.focus_allow),
            text = Res.string.focus_allow_text,
            confirm = Res.string.focus_open_settings,
            onConfirm = {
                // Counts once the user comes back with the permission.
                onChange { copy(isSilent = true) }
                silencer.openSettings()
            },
            onClose = { isAsking = false },
        )
    }
}

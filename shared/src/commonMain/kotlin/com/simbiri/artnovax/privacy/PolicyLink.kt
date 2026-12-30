package com.simbiri.artnovax.privacy

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.privacy_policy
import org.jetbrains.compose.resources.stringResource

/** Opens the privacy policy of the app on the website. */
@Composable
internal fun PolicyLink() {
    val uriHandler = LocalUriHandler.current
    TextButton(
        onClick = {
            try {
                uriHandler.openUri("https://artnovax.org/app/privacy")
            } catch (_: IllegalArgumentException) {
                // Nothing on this device opens websites.
            }
        },
    ) { Text(stringResource(Res.string.privacy_policy)) }
}

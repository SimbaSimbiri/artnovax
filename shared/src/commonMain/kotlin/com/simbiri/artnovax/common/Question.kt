package com.simbiri.artnovax.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.cancel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Asks before something that the user may regret. */
@Composable
internal fun Question(
    title: String,
    text: StringResource,
    confirm: StringResource,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
    dismiss: StringResource = Res.string.cancel,
) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = { Text(stringResource(text)) },
    confirmButton = {
        TextButton(
            onClick = {
                onClose()
                onConfirm()
            },
        ) { Text(stringResource(confirm)) }
    },
    dismissButton = { TextButton(onClick = onClose) { Text(stringResource(dismiss)) } },
)

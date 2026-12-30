package com.simbiri.artnovax.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.account.ui.FormScreen
import com.simbiri.artnovax.account.ui.FormText
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.help
import com.simbiri.artnovax.resources.help_call
import com.simbiri.artnovax.resources.help_cannot_open
import com.simbiri.artnovax.resources.help_elsewhere
import com.simbiri.artnovax.resources.help_find
import com.simbiri.artnovax.resources.help_private
import com.simbiri.artnovax.resources.help_text
import com.simbiri.artnovax.resources.not_medical
import com.simbiri.artnovax.resources.help_website
import com.simbiri.artnovax.resources.help_write
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

class HelpViewModel(
    private val repository: HelpLineRepository,
) : ViewModel() {
    /** Never empty, so that nobody has to wait here. */
    var lines by mutableStateOf(HelpLineRepository.BUILT_IN)
        private set

    init {
        viewModelScope.launch {
            lines = repository.saved()
            repository.load()?.let { lines = it }
        }
    }
}

@Composable
fun HelpScreen(
    model: HelpViewModel,
    onBack: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var hasFailed by remember { mutableStateOf(false) }
    val open = { address: String ->
        hasFailed = try {
            uriHandler.openUri(address)
            false
        } catch (_: Exception) {
            // For example a tablet or a computer that cannot make calls.
            true
        }
    }

    FormScreen(stringResource(Res.string.help), onBack) {
        Text(stringResource(Res.string.help_text), style = MaterialTheme.typography.bodyLarge)
        if (hasFailed) FormMessage(Res.string.help_cannot_open)
        model.lines.forEach { HelpLineCard(it, open) }
        FormText(stringResource(Res.string.help_elsewhere))
        TextButton(onClick = { open("https://findahelpline.com") }) { Text(stringResource(Res.string.help_find)) }
        FormText(stringResource(Res.string.help_private))
        FormText(stringResource(Res.string.not_medical))
    }
}

@Composable
private fun HelpLineCard(
    line: HelpLine,
    onOpen: (address: String) -> Unit,
) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
        Text(line.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text(line.description, style = MaterialTheme.typography.bodyMedium)
        Text(line.availability, style = MaterialTheme.typography.titleSmall)
        line.phone?.let { phone ->
            Button(
                onClick = { onOpen("tel:${phone.dialed}") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(stringResource(Res.string.help_call, phone)) }
        }
        line.textNumber?.let { number ->
            OutlinedButton(onClick = { onOpen("sms:${number.dialed}") }) {
                Text(stringResource(Res.string.help_write, number))
            }
        }
        line.website?.takeIf { it.startsWith("https://") }?.let { website ->
            TextButton(onClick = { onOpen(website) }) { Text(stringResource(Res.string.help_website)) }
        }
    }
}

private val String.dialed get() = filter { it == '+' || it in '0'..'9' }

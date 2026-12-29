package com.simbiri.artnovax.account.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.back
import com.simbiri.artnovax.resources.code
import com.simbiri.artnovax.resources.email
import com.simbiri.artnovax.resources.hide
import com.simbiri.artnovax.resources.password
import com.simbiri.artnovax.resources.show
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** One column that stays readable on wide screens and scrolls on small ones. */
@Composable
internal fun FormScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        // Stays in place while the form scrolls below it.
        Box(Modifier.heightIn(min = 56.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.back))
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 440.dp).fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                content()
            }
        }
    }
}

@Composable
internal fun FormText(
    text: String,
) = Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** [mistake] is only passed when it should be visible. */
@Composable
internal fun FormField(
    state: TextFieldState,
    label: StringResource,
    hint: String? = null,
    mistake: String? = null,
    contentType: ContentType? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    onDone: (() -> Unit)? = null,
) = OutlinedTextField(
    state = state,
    modifier = Modifier.fillMaxWidth().semantics { contentType?.let { this.contentType = it } },
    label = { Text(stringResource(label)) },
    supportingText = (mistake ?: hint)?.let { { Text(it) } },
    isError = mistake != null,
    lineLimits = TextFieldLineLimits.SingleLine,
    inputTransformation = inputTransformation,
    outputTransformation = outputTransformation,
    keyboardOptions = KeyboardOptions(
        capitalization = capitalization,
        autoCorrectEnabled = false,
        keyboardType = keyboardType,
        imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done,
    ),
    onKeyboardAction = onDone?.let { done -> KeyboardActionHandler { done() } },
)

@Composable
internal fun EmailField(
    state: TextFieldState,
    mistake: String?,
    onDone: (() -> Unit)? = null,
) = FormField(
    state = state,
    label = Res.string.email,
    mistake = mistake,
    contentType = ContentType.EmailAddress,
    keyboardType = KeyboardType.Email,
    onDone = onDone,
)

@Composable
internal fun PasswordField(
    state: TextFieldState,
    isNew: Boolean,
    label: StringResource = Res.string.password,
    hint: String? = null,
    mistake: String? = null,
    onDone: (() -> Unit)? = null,
) {
    var isVisible by remember { mutableStateOf(false) }

    OutlinedSecureTextField(
        state = state,
        modifier = Modifier.fillMaxWidth().semantics {
            contentType = if (isNew) ContentType.NewPassword else ContentType.Password
        },
        label = { Text(stringResource(label)) },
        supportingText = (mistake ?: hint)?.let { { Text(it) } },
        isError = mistake != null,
        textObfuscationMode = if (isVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        trailingIcon = {
            TextButton(onClick = { isVisible = !isVisible }) {
                Text(stringResource(if (isVisible) Res.string.hide else Res.string.show))
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done,
        ),
        onKeyboardAction = onDone?.let { done -> KeyboardActionHandler { done() } },
    )
}

@Composable
internal fun CodeField(
    state: TextFieldState,
    mistake: String?,
    onDone: (() -> Unit)? = null,
) = FormField(
    state = state,
    label = Res.string.code,
    mistake = mistake,
    contentType = ContentType.SmsOtpCode,
    keyboardType = KeyboardType.Number,
    inputTransformation = EightDigits,
    onDone = onDone,
)

/** Pasted codes and dates may contain spaces or slashes. */
internal val EightDigits = InputTransformation {
    val text = asCharSequence()
    val digits = text.filter { it in '0'..'9' }.take(8)
    if (digits.length != text.length) replace(0, length, digits)
}

/** Screen readers announce it when it appears. */
@Composable
internal fun FormMessage(
    message: StringResource?,
    isError: Boolean = true,
    textAlign: TextAlign = TextAlign.Start,
) {
    if (message == null) return
    Text(
        text = stringResource(message),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        textAlign = textAlign,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}

@Composable
internal fun SubmitButton(
    label: StringResource,
    isBusy: Boolean,
    onClick: () -> Unit,
) {
    Button(onClick = onClick, enabled = !isBusy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        if (isBusy) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text(stringResource(label))
        }
    }
}

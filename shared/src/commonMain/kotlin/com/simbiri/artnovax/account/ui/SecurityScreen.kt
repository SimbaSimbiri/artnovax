package com.simbiri.artnovax.account.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.AccountRules
import com.simbiri.artnovax.common.Question
import com.simbiri.artnovax.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

class SecurityViewModel(
    private val accounts: AccountRepository,
) : FormViewModel() {
    val currentPassword = TextFieldState()
    val newPassword = TextFieldState()
    var isChanged by mutableStateOf(false)
        private set

    val isNewPasswordValid get() = AccountRules.isPassword(newPassword.string)

    fun changePassword() {
        isChanged = false
        send(currentPassword.text.isNotEmpty() && isNewPasswordValid) {
            val result = accounts.changePassword(currentPassword.string, newPassword.string)
            isChanged = result.isSuccessOrShown {
                when (it.code) {
                    "CURRENT_PASSWORD_NOT_VERIFIED" -> Res.string.error_current_password
                    "PASSWORD_REUSE_NOT_ALLOWED" -> Res.string.error_same_password
                    else -> null
                }
            }
            if (isChanged) {
                currentPassword.clearText()
                newPassword.clearText()
            }
        }
    }

    /** Leads back to the start when it works. */
    fun logOutEverywhere() {
        isChanged = false
        send { accounts.logOutEverywhere().isSuccessOrShown() }
    }
}

@Composable
fun SecurityScreen(
    model: SecurityViewModel,
    onBack: () -> Unit,
) {
    var isAsking by remember { mutableStateOf(false) }

    FormScreen(stringResource(Res.string.security), onBack) {
        Title(Res.string.change_password)
        FormText(stringResource(Res.string.change_password_text))
        PasswordField(
            state = model.currentPassword,
            isNew = false,
            label = Res.string.current_password,
            mistake = if (model.showsMistakes && model.currentPassword.text.isEmpty()) {
                stringResource(Res.string.mistake_required)
            } else {
                null
            },
        )
        NewPasswordField(
            state = model.newPassword,
            isWrong = model.showsMistakes && !model.isNewPasswordValid,
            onDone = model::changePassword,
        )
        FormMessage(model.error)
        if (model.isChanged) FormMessage(Res.string.password_changed, isError = false)
        SubmitButton(Res.string.change_password, model.isBusy, onClick = model::changePassword)

        HorizontalDivider()
        Title(Res.string.log_out_everywhere)
        FormText(stringResource(Res.string.log_out_everywhere_text))
        OutlinedButton(onClick = { isAsking = true }, enabled = !model.isBusy) {
            Text(stringResource(Res.string.log_out_everywhere))
        }
    }
    if (isAsking) {
        Question(
            title = stringResource(Res.string.log_out_everywhere_question),
            text = Res.string.log_out_everywhere_answer,
            confirm = Res.string.log_out,
            onConfirm = model::logOutEverywhere,
            onClose = { isAsking = false },
        )
    }
}

@Composable
private fun Title(
    text: StringResource,
) = Text(stringResource(text), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

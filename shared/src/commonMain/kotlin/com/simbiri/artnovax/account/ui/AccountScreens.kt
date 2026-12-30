package com.simbiri.artnovax.account.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.account.Account
import com.simbiri.artnovax.account.AccountRules
import com.simbiri.artnovax.account.AccountState.SignedOut
import com.simbiri.artnovax.privacy.PolicyLink
import com.simbiri.artnovax.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun WelcomeScreen(
    reason: SignedOut.Reason,
    onSignUp: () -> Unit,
    onLogIn: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(Res.string.app_name),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(Res.string.home_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(Res.string.home_subtitle),
            modifier = Modifier.padding(bottom = 24.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        when (reason) {
            SignedOut.Reason.NONE -> Unit
            SignedOut.Reason.EXPIRED -> FormMessage(Res.string.session_expired, false, TextAlign.Center)
            SignedOut.Reason.PASSWORD_CHANGED -> FormMessage(Res.string.log_in_with_new_password, false, TextAlign.Center)
            SignedOut.Reason.DELETED -> FormMessage(Res.string.account_deleted, false, TextAlign.Center)
        }

        val buttonModifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().heightIn(min = 52.dp)
        Button(onClick = onSignUp, modifier = buttonModifier) { Text(stringResource(Res.string.sign_up)) }
        OutlinedButton(onClick = onLogIn, modifier = buttonModifier) { Text(stringResource(Res.string.log_in)) }
        TextButton(onClick = onOpenHelp) { Text(stringResource(Res.string.help)) }
    }
}

@Composable
fun LogInScreen(
    model: LogInViewModel,
    onForgotPassword: (emailAddress: String) -> Unit,
    onBack: () -> Unit,
) {
    FormScreen(stringResource(Res.string.log_in), onBack) {
        EmailField(
            state = model.emailAddress,
            mistake = mistake(Res.string.mistake_email, model.showsMistakes && !model.isEmailValid),
        )
        PasswordField(
            state = model.password,
            isNew = false,
            mistake = mistake(Res.string.mistake_required, model.showsMistakes && model.password.text.isEmpty()),
            onDone = { model.logIn() },
        )
        FormMessage(model.error)
        SubmitButton(Res.string.log_in, model.isBusy, onClick = { model.logIn() })
        TextButton(onClick = { onForgotPassword(model.emailAddress.trimmed) }) {
            Text(stringResource(Res.string.forgot_password))
        }
    }
}

@Composable
fun SignUpScreen(
    model: SignUpViewModel,
    onNeedsLogIn: (emailAddress: String) -> Unit,
    onBack: () -> Unit,
) {
    LaunchedEffect(model.needsLogIn) { if (model.needsLogIn) onNeedsLogIn(model.emailAddress.trimmed) }
    val shows = model.showsMistakes

    FormScreen(stringResource(Res.string.sign_up), onBack) {
        TextButton(onClick = { model.hasInvitation = !model.hasInvitation }) {
            Text(stringResource(if (model.hasInvitation) Res.string.has_no_invitation else Res.string.has_invitation))
        }
        if (model.hasInvitation) {
            CodeField(
                state = model.invitationCode,
                mistake = mistake(Res.string.mistake_code, shows && !model.isInvitationValid),
            )
            FormText(stringResource(Res.string.invitation_text))
        }
        EmailField(
            state = model.emailAddress,
            mistake = mistake(Res.string.mistake_email, shows && !model.isEmailValid),
        )
        NewPasswordField(
            state = model.password,
            isWrong = shows && !model.isPasswordValid,
        )
        FormField(
            state = model.firstName,
            label = Res.string.first_name,
            mistake = mistake(Res.string.mistake_required, shows && model.firstName.text.isBlank()),
            contentType = ContentType.PersonFirstName,
            capitalization = KeyboardCapitalization.Words,
        )
        FormField(
            state = model.lastName,
            label = Res.string.last_name,
            mistake = mistake(Res.string.mistake_required, shows && model.lastName.text.isBlank()),
            contentType = ContentType.PersonLastName,
            capitalization = KeyboardCapitalization.Words,
        )
        FormField(
            state = model.accountName,
            label = Res.string.account_name,
            hint = stringResource(Res.string.account_name_hint),
            mistake = mistake(Res.string.mistake_account_name, shows && !model.isAccountNameValid),
            contentType = ContentType.NewUsername,
        )
        FormField(
            state = model.birthDate,
            inputTransformation = EightDigits,
            label = Res.string.birth_date,
            hint = stringResource(Res.string.birth_date_hint),
            mistake = mistake(Res.string.mistake_birth_date, shows && !model.isBirthDateValid)
                ?: mistake(
                    if (model.hasInvitation) Res.string.mistake_too_young else Res.string.mistake_age,
                    shows && model.hasOtherAge,
                    AccountRules.AGE_TO_JOIN.first,
                    AccountRules.AGE_TO_JOIN.last,
                ),
            keyboardType = KeyboardType.Number,
            outputTransformation = DateSlashes,
            onDone = { model.signUp() },
        )
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(
                value = model.emailOptIn,
                role = Role.Checkbox,
                onValueChange = { model.emailOptIn = it },
            ).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = model.emailOptIn, onCheckedChange = null)
            Text(stringResource(Res.string.email_opt_in), style = MaterialTheme.typography.bodyMedium)
        }
        FormText(stringResource(Res.string.not_medical))
        PolicyLink()
        FormMessage(model.error)
        SubmitButton(Res.string.sign_up, model.isBusy, onClick = { model.signUp() })
    }
}

/** [onLater] is possible, because only communities need a confirmed address. */
@Composable
fun ConfirmEmailScreen(
    model: ConfirmEmailViewModel,
    emailAddress: String,
    isVerified: Boolean,
    onDone: () -> Unit,
) {
    LaunchedEffect(isVerified) { if (isVerified) onDone() }

    FormScreen(stringResource(Res.string.confirm_email)) {
        FormText(stringResource(Res.string.confirm_email_text, emailAddress))
        CodeField(
            state = model.code,
            mistake = mistake(Res.string.mistake_code, model.showsMistakes && !model.isCodeValid),
            onDone = { model.confirm() },
        )
        FormMessage(model.error)
        if (model.isCodeSent) FormMessage(Res.string.code_sent, isError = false)
        SubmitButton(Res.string.confirm, model.isBusy, onClick = { model.confirm() })
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton(onClick = { model.sendCode() }, enabled = !model.isBusy) {
                Text(stringResource(Res.string.send_code_again))
            }
            TextButton(onClick = onDone) { Text(stringResource(Res.string.later)) }
        }
    }
}

@Composable
fun ResetPasswordScreen(
    model: ResetPasswordViewModel,
    onNeedsLogIn: (emailAddress: String) -> Unit,
    onBack: () -> Unit,
) {
    LaunchedEffect(model.needsLogIn) { if (model.needsLogIn) onNeedsLogIn(model.emailAddress.trimmed) }

    FormScreen(stringResource(Res.string.reset_password), onBack) {
        if (!model.isCodeSent) {
            FormText(stringResource(Res.string.reset_password_text))
            EmailField(
                state = model.emailAddress,
                mistake = mistake(Res.string.mistake_email, model.showsMistakes && !model.isEmailValid),
                onDone = { model.sendCode() },
            )
            FormMessage(model.error)
            SubmitButton(Res.string.send_code, model.isBusy, onClick = { model.sendCode() })
        } else {
            FormText(stringResource(Res.string.reset_code_text, model.emailAddress.trimmed))
            CodeField(
                state = model.code,
                mistake = mistake(Res.string.mistake_code, model.showsMistakes && !model.isCodeValid),
            )
            NewPasswordField(
                state = model.password,
                isWrong = model.showsMistakes && !model.isPasswordValid,
                onDone = { model.resetPassword() },
            )
            FormMessage(model.error)
            SubmitButton(Res.string.set_password, model.isBusy, onClick = { model.resetPassword() })
            TextButton(onClick = model::changeEmail, enabled = !model.isBusy) {
                Text(stringResource(Res.string.no_code))
            }
        }
    }
}

@Composable
fun ProfileScreen(
    account: Account,
    onOpenHelp: () -> Unit,
    /** Null for everyone who only uses sessions. */
    onOpenEditor: (() -> Unit)?,
    /** Null for everyone who may not invite others. */
    onOpenTeam: (() -> Unit)?,
    onConfirmEmail: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onLogOut: () -> Unit,
) {
    FormScreen(account.firstName ?: stringResource(Res.string.destination_profile)) {
        account.accountName?.let { FormText("@$it") }
        FormText(account.emailAddress)
        if (account.isEmailVerified == false) {
            FormMessage(Res.string.email_not_confirmed, isError = false)
            Button(onClick = onConfirmEmail) { Text(stringResource(Res.string.confirm_email)) }
        }
        OutlinedButton(onClick = onOpenHelp) { Text(stringResource(Res.string.help)) }
        if (onOpenEditor != null) {
            OutlinedButton(onClick = onOpenEditor) { Text(stringResource(Res.string.editor)) }
        }
        if (onOpenTeam != null) {
            OutlinedButton(onClick = onOpenTeam) { Text(stringResource(Res.string.team)) }
        }
        OutlinedButton(onClick = onOpenReminders) { Text(stringResource(Res.string.reminders)) }
        OutlinedButton(onClick = onOpenSecurity) { Text(stringResource(Res.string.security)) }
        OutlinedButton(onClick = onOpenPrivacy) { Text(stringResource(Res.string.privacy)) }
        OutlinedButton(onClick = onLogOut) { Text(stringResource(Res.string.log_out)) }
    }
}

@Composable
internal fun NewPasswordField(
    state: TextFieldState,
    isWrong: Boolean,
    onDone: (() -> Unit)? = null,
) = PasswordField(
    state = state,
    isNew = true,
    label = Res.string.new_password,
    hint = stringResource(Res.string.password_hint, AccountRules.MIN_PASSWORD_LENGTH),
    mistake = mistake(Res.string.password_hint, isWrong, AccountRules.MIN_PASSWORD_LENGTH),
    onDone = onDone,
)

@Composable
private fun mistake(
    text: StringResource,
    isVisible: Boolean,
    vararg arguments: Any,
): String? = if (isVisible) stringResource(text, *arguments) else null

/** Shows 31122001 as 31/12/2001 while the user types. */
private val DateSlashes = OutputTransformation {
    if (length > 2) insert(2, "/")
    if (length > 5) insert(5, "/")
}

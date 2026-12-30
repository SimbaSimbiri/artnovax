package com.simbiri.artnovax.account.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.AccountRules
import com.simbiri.artnovax.account.SignUp
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.error_code
import com.simbiri.artnovax.resources.error_code_requests
import com.simbiri.artnovax.resources.error_email_taken
import com.simbiri.artnovax.resources.error_invitation
import com.simbiri.artnovax.resources.error_login
import com.simbiri.artnovax.resources.error_name_taken

class LogInViewModel(
    private val accounts: AccountRepository,
    emailAddress: String,
) : FormViewModel() {
    val emailAddress = TextFieldState(emailAddress)
    val password = TextFieldState()

    val isEmailValid get() = AccountRules.isEmailAddress(emailAddress.string)

    /** The app moves on by itself once the user is signed in. */
    fun logIn() = send(isValid = isEmailValid && password.text.isNotEmpty()) {
        accounts.logIn(emailAddress.trimmed, password.string).isSuccessOrShown {
            if (it.code == "INVALID_CREDENTIALS") Res.string.error_login else null
        }
    }
}

class SignUpViewModel(
    private val accounts: AccountRepository,
) : FormViewModel() {
    val emailAddress = TextFieldState()
    val password = TextFieldState()
    val firstName = TextFieldState()
    val lastName = TextFieldState()
    val accountName = TextFieldState()

    /** Digits only, in the order day, month, year. */
    val birthDate = TextFieldState()

    /** Only counts when [hasInvitation]. */
    val invitationCode = TextFieldState()
    var hasInvitation by mutableStateOf(false)
    var emailOptIn by mutableStateOf(false)

    /** The account exists, but logging in failed, for example offline. */
    var needsLogIn by mutableStateOf(false)
        private set

    val isEmailValid get() = AccountRules.isEmailAddress(emailAddress.string)
    val isPasswordValid get() = AccountRules.isPassword(password.string)
    val isAccountNameValid get() = AccountRules.isAccountName(accountName.string)
    val isBirthDateValid get() = AccountRules.birthDateOf(birthDate.string) != null
    val hasOtherAge
        get() = AccountRules.birthDateOf(birthDate.string)
            ?.let { !AccountRules.hasAgeToJoin(it, isStaff = hasInvitation) } == true
    val isInvitationValid get() = !hasInvitation || AccountRules.isCode(invitationCode.string)

    private val isValid
        get() = isEmailValid && isPasswordValid && isAccountNameValid && isBirthDateValid && !hasOtherAge &&
            isInvitationValid && firstName.text.isNotBlank() && lastName.text.isNotBlank()

    fun signUp() = send(isValid) {
        val form = SignUp(
            accountName = accountName.trimmed,
            emailAddress = emailAddress.trimmed,
            password = password.string,
            firstName = firstName.trimmed,
            lastName = lastName.trimmed,
            birthDate = AccountRules.birthDateOf(birthDate.string).toString(),
            emailOptIn = emailOptIn,
            invitationCode = invitationCode.string.takeIf { hasInvitation },
        )
        val isCreated = accounts.signUp(form).isSuccessOrShown {
            when {
                it.code == "VALIDATION_ERROR" && "invitation" in it.message -> Res.string.error_invitation
                it.code != "DUPLICATE_RESOURCE" -> null
                "account name" in it.message -> Res.string.error_name_taken
                else -> Res.string.error_email_taken
            }
        }
        if (isCreated && accounts.logIn(form.emailAddress, form.password) is ApiResult.Failure) needsLogIn = true
    }
}

class ConfirmEmailViewModel(
    private val accounts: AccountRepository,
) : FormViewModel() {
    val code = TextFieldState()
    var isCodeSent by mutableStateOf(false)
        private set
    var isConfirmed by mutableStateOf(false)
        private set

    val isCodeValid get() = AccountRules.isCode(code.string)

    fun confirm() = send(isCodeValid) {
        isConfirmed = accounts.confirmEmail(code.string).isSuccessOrShown { Res.string.error_code }
    }

    fun sendCode() = send {
        isCodeSent = false
        val result = accounts.sendEmailCode()

        if (result.isConflict()) {
            // Either too many codes, or confirmed on another device.
            accounts.updateAccount()
        }
        isCodeSent = result.isSuccessOrShown { Res.string.error_code_requests }
    }

    private fun ApiResult<Unit>.isConflict() =
        ((this as? ApiResult.Failure)?.error as? ApiError.Rejected)?.code == "CONFLICT"
}

class ResetPasswordViewModel(
    private val accounts: AccountRepository,
    emailAddress: String,
) : FormViewModel() {
    val emailAddress = TextFieldState(emailAddress)
    val code = TextFieldState()
    val password = TextFieldState()

    /** The second step asks for the code and the new password. */
    var isCodeSent by mutableStateOf(false)
        private set

    /** The password is set, but logging in failed, for example offline. */
    var needsLogIn by mutableStateOf(false)
        private set

    val isEmailValid get() = AccountRules.isEmailAddress(emailAddress.string)
    val isCodeValid get() = AccountRules.isCode(code.string)
    val isPasswordValid get() = AccountRules.isPassword(password.string)

    fun sendCode() = send(isEmailValid) {
        if (accounts.sendPasswordCode(emailAddress.trimmed).isSuccessOrShown()) isCodeSent = true
    }

    fun changeEmail() {
        isCodeSent = false
        code.clearText()
        error = null
        showsMistakes = false
    }

    fun resetPassword() = send(isCodeValid && isPasswordValid) {
        val isReset = accounts.resetPassword(emailAddress.trimmed, code.string, password.string)
            .isSuccessOrShown { Res.string.error_code }
        if (isReset && accounts.logIn(emailAddress.trimmed, password.string) is ApiResult.Failure) needsLogIn = true
    }
}

internal val TextFieldState.string: String get() = text.toString()
internal val TextFieldState.trimmed: String get() = text.trim().toString()

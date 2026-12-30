package com.simbiri.artnovax.account

import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/** What a new user enters. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SignUp(
    val accountName: String,
    val emailAddress: String,
    val password: String,
    val firstName: String,
    val lastName: String,
    /** As in 2001-12-31. */
    val birthDate: String,
    val emailOptIn: Boolean,
    /** For staff. Left out for everyone else. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val invitationCode: String? = null,
) {
    /** Keeps the password out of logs. */
    override fun toString() = "SignUp"
}

@Serializable
internal class TokensDto(
    val userId: String,
    val accessToken: String,
    val refreshToken: String,
)

@Serializable
internal class CurrentUserDto(
    val id: String,
    val accountName: String,
    val emailAddress: String,
    val emailVerified: Boolean,
    val firstName: String,
    val userType: String? = null,
)

internal class AccountApi(
    private val client: ApiClient,
) {
    suspend fun signUp(signUp: SignUp): ApiResult<Unit> = client.post("/auth/register", signUp)

    suspend fun logIn(
        emailAddress: String,
        password: String,
    ): ApiResult<TokensDto> = client.post("/auth/login", LoginDto(emailAddress, password))

    suspend fun refresh(refreshToken: String): ApiResult<TokensDto> =
        client.post("/auth/refresh", RefreshTokenDto(refreshToken))

    suspend fun logOut(refreshToken: String): ApiResult<Unit> =
        client.post("/auth/logout", RefreshTokenDto(refreshToken))

    suspend fun currentUser(token: String): ApiResult<CurrentUserDto> = client.get("/me", token)

    suspend fun sendEmailCode(token: String): ApiResult<Unit> =
        client.postWithoutBody("/me/email-verification", token)

    suspend fun confirmEmail(
        code: String,
        token: String,
    ): ApiResult<Unit> = client.post("/me/email-verification/confirm", CodeDto(code), token)

    suspend fun deleteAccount(
        password: String,
        token: String,
    ): ApiResult<Unit> = client.post("/me/deletion", DeletionDto(password), token)

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        token: String,
    ): ApiResult<Unit> = client.put("/me/password", PasswordChangeDto(currentPassword, newPassword), token)

    suspend fun logOutEverywhere(token: String): ApiResult<Unit> = client.delete("/me/sessions", token)

    suspend fun sendPasswordCode(emailAddress: String): ApiResult<Unit> =
        client.post("/auth/password-reset", EmailDto(emailAddress))

    suspend fun resetPassword(
        emailAddress: String,
        code: String,
        newPassword: String,
    ): ApiResult<Unit> = client.post("/auth/password-reset/confirm", PasswordResetDto(emailAddress, code, newPassword))

    @Serializable
    private class LoginDto(val emailAddress: String, val password: String)

    @Serializable
    private class RefreshTokenDto(val refreshToken: String)

    @Serializable
    private class DeletionDto(val currentPassword: String)

    @Serializable
    private class PasswordChangeDto(val currentPassword: String, val newPassword: String)

    @Serializable
    private class CodeDto(val code: String)

    @Serializable
    private class EmailDto(val emailAddress: String)

    @Serializable
    private class PasswordResetDto(val emailAddress: String, val code: String, val newPassword: String)
}

package com.simbiri.artnovax.account

import com.simbiri.artnovax.account.AccountState.SignedOut.Reason
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface AccountState {
    /** The device has not been asked for a session yet. */
    data object Unknown : AccountState

    data class SignedOut(val reason: Reason = Reason.NONE) : AccountState {
        enum class Reason {
            /** The user logged out or never logged in. */
            NONE,

            /** The server ended the session. */
            EXPIRED,

            /** Logging in again afterwards failed, for example offline. */
            PASSWORD_CHANGED,

            /** The user deleted the account. */
            DELETED,
        }
    }

    /** [isFresh] when the user just logged in, not when the app started. */
    data class SignedIn(val account: Account, val isFresh: Boolean = false) : AccountState
}

/**
 * Signs users in and out and keeps them signed in.
 *
 * [scope] must live as long as the app.
 */
class AccountRepository(
    client: ApiClient,
    private val store: SessionStore,
    private val scope: CoroutineScope,
) {
    private val api = AccountApi(client)
    private val mutableState = MutableStateFlow<AccountState>(AccountState.Unknown)
    val state: StateFlow<AccountState> = mutableState.asStateFlow()

    /** Guards [session] and the store. */
    private val mutex = Mutex()
    private var session: Session? = null

    init {
        scope.launch {
            mutex.withLock {
                session = store.load()
                mutableState.value = session?.let { AccountState.SignedIn(it.account) } ?: AccountState.SignedOut()
            }
            if (session != null) updateAccount()
        }
    }

    suspend fun signUp(
        signUp: SignUp,
    ): ApiResult<Unit> = api.signUp(signUp)

    suspend fun logIn(
        emailAddress: String,
        password: String,
    ): ApiResult<Unit> {
        val tokens = when (val result = api.logIn(emailAddress, password)) {
            is ApiResult.Success -> result.data
            is ApiResult.Failure -> return result
        }
        // Asked before showing the app, which then starts with complete details.
        val account = when (val result = api.currentUser(tokens.accessToken)) {
            is ApiResult.Success -> result.data.toAccount()
            is ApiResult.Failure -> Account(tokens.userId, emailAddress)
        }
        withContext(NonCancellable) {
            mutex.withLock {
                keep(Session(account, tokens.accessToken, tokens.refreshToken))
                mutableState.value = AccountState.SignedIn(account, isFresh = true)
            }
        }
        return ApiResult.Success(Unit)
    }

    /** Works offline too; the server is then told nothing. */
    suspend fun logOut() {
        val ended = withContext(NonCancellable) {
            mutex.withLock { session.also { forget(Reason.NONE) } }
        } ?: return
        scope.launch { api.logOut(ended.refreshToken) }
    }

    /**
     * Deletes the account for good. [beforeSignOut] removes what this device
     * keeps about the user, and only runs once the server has succeeded.
     */
    suspend fun deleteAccount(
        password: String,
        beforeSignOut: suspend (userId: String) -> Unit,
    ): ApiResult<Unit> {
        val userId = mutex.withLock { session?.account?.userId } ?: return ApiResult.Failure(ApiError.Unauthorized)
        val result = authorized { api.deleteAccount(password, it) }

        if (result is ApiResult.Success) {
            withContext(NonCancellable) {
                beforeSignOut(userId)
                mutex.withLock { forget(Reason.DELETED) }
            }
        }
        return result
    }

    /**
     * The server ends every session, also this one. So the user is logged in
     * again with the new password, without noticing.
     */
    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ): ApiResult<Unit> = withContext(NonCancellable) {
        val token = mutex.withLock { session?.accessToken }
            ?: return@withContext ApiResult.Failure(ApiError.Unauthorized)
        val result = replacePassword(currentPassword, newPassword)
        if (result != ApiResult.Failure(ApiError.Unauthorized)) return@withContext result

        when (val renewed = renew(token)) {
            is ApiResult.Success -> replacePassword(currentPassword, newPassword)
            is ApiResult.Failure -> renewed
        }
    }

    /** Other requests wait meanwhile, and then use the new session. */
    private suspend fun replacePassword(
        currentPassword: String,
        newPassword: String,
    ): ApiResult<Unit> = mutex.withLock {
        val current = session ?: return@withLock ApiResult.Failure(ApiError.Unauthorized)
        val result = api.changePassword(currentPassword, newPassword, current.accessToken)

        if (result is ApiResult.Success) {
            when (val tokens = api.logIn(current.account.emailAddress, newPassword)) {
                is ApiResult.Success -> keep(
                    current.copy(accessToken = tokens.data.accessToken, refreshToken = tokens.data.refreshToken)
                )
                is ApiResult.Failure -> forget(Reason.PASSWORD_CHANGED)
            }
        }
        result
    }

    /** Needs the server, unlike [logOut]. */
    suspend fun logOutEverywhere(): ApiResult<Unit> {
        val result = authorized { api.logOutEverywhere(it) }
        if (result is ApiResult.Success) withContext(NonCancellable) { mutex.withLock { forget(Reason.NONE) } }
        return result
    }

    suspend fun sendEmailCode(): ApiResult<Unit> = authorized { api.sendEmailCode(it) }

    suspend fun confirmEmail(
        code: String,
    ): ApiResult<Unit> {
        val result = authorized { api.confirmEmail(code, it) }
        if (result is ApiResult.Success) changeAccount { it.copy(isEmailVerified = true) }
        return result
    }

    suspend fun sendPasswordCode(emailAddress: String): ApiResult<Unit> = api.sendPasswordCode(emailAddress)

    suspend fun resetPassword(
        emailAddress: String,
        code: String,
        newPassword: String,
    ): ApiResult<Unit> = api.resetPassword(emailAddress, code, newPassword)

    /** Reads the account again, which may have changed on another device. */
    suspend fun updateAccount() {
        val result = authorized { api.currentUser(it) }
        if (result is ApiResult.Success) {
            changeAccount { current -> if (current.userId == result.data.id) result.data.toAccount() else current }
        }
    }

    /**
     * Runs a [request] that needs an access token. When the token has expired,
     * it is renewed and the request sent once more.
     */
    suspend fun <T> authorized(
        request: suspend (token: String) -> ApiResult<T>,
    ): ApiResult<T> {
        val token = mutex.withLock { session?.accessToken } ?: return ApiResult.Failure(ApiError.Unauthorized)
        val result = request(token)
        if (result != ApiResult.Failure(ApiError.Unauthorized)) return result

        return when (val renewed = renew(token)) {
            is ApiResult.Success -> request(renewed.data)
            is ApiResult.Failure -> renewed
        }
    }

    /**
     * Returns a new access token. A refresh token works only once, and using
     * it again signs the user out. So requests that expire together share one
     * renewal, and leaving a screen does not interrupt it.
     */
    private suspend fun renew(
        expiredToken: String,
    ): ApiResult<String> = withContext(NonCancellable) {
        mutex.withLock {
            val current = session ?: return@withLock ApiResult.Failure(ApiError.Unauthorized)
            if (current.accessToken != expiredToken) return@withLock ApiResult.Success(current.accessToken)

            // A second window of the app may have renewed it already.
            val stored = store.load()
            if (stored != null && stored.account.userId == current.account.userId &&
                stored.accessToken != expiredToken
            ) {
                session = stored
                return@withLock ApiResult.Success(stored.accessToken)
            }

            when (val result = api.refresh(current.refreshToken)) {
                is ApiResult.Success -> {
                    keep(current.copy(accessToken = result.data.accessToken, refreshToken = result.data.refreshToken))
                    ApiResult.Success(result.data.accessToken)
                }
                is ApiResult.Failure -> {
                    val error = result.error
                    if (error is ApiError.Unauthorized || error is ApiError.Rejected) forget(Reason.EXPIRED)
                    result
                }
            }
        }
    }

    private suspend fun changeAccount(
        change: (Account) -> Account,
    ) = withContext(NonCancellable) {
        mutex.withLock {
            val current = session ?: return@withLock
            val account = change(current.account)
            if (account == current.account) return@withLock

            keep(current.copy(account = account))
            val isFresh = (mutableState.value as? AccountState.SignedIn)?.isFresh == true
            mutableState.value = AccountState.SignedIn(account, isFresh)
        }
    }

    private suspend fun keep(
        new: Session,
    ) {
        session = new
        store.save(new)
    }

    private suspend fun forget(
        reason: Reason,
    ) {
        session = null
        store.clear()
        mutableState.value = AccountState.SignedOut(reason)
    }

    private fun CurrentUserDto.toAccount() = Account(id, emailAddress, accountName, firstName, emailVerified, userType)
}

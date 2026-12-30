package com.simbiri.artnovax.account

import kotlinx.serialization.Serializable

/** The signed-in user, as far as the app needs to know them. */
@Serializable
data class Account(
    val userId: String,
    val emailAddress: String,
    val accountName: String? = null,
    val firstName: String? = null,
    /** Null until the server has told. */
    val isEmailVerified: Boolean? = null,
    /** Decides whether the user may create sessions, for example "PSYCHOLOGIST". */
    val userType: String? = null,
)

/** Everything needed to stay signed in. */
@Serializable
data class Session(
    val account: Account,
    val accessToken: String,
    val refreshToken: String,
) {
    /** Keeps the tokens out of logs. */
    override fun toString() = "Session(userId=${account.userId})"
}

/**
 * Keeps the session encrypted on the device. Implementations never throw: a
 * session that cannot be read counts as missing.
 */
interface SessionStore {
    suspend fun load(): Session?

    suspend fun save(session: Session)

    suspend fun clear()
}

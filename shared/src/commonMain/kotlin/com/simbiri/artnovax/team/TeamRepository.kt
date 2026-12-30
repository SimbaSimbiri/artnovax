package com.simbiri.artnovax.team

import com.simbiri.artnovax.account.Account
import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** What someone in the team does. The numbers are those of the server. */
enum class TeamRole(
    val code: Int,
    /** Can invite others and change what they may do. */
    val isAdministrator: Boolean = false,
) {
    PSYCHOLOGIST(3),
    POST_MODERATOR(1),
    EVENTS_MODERATOR(2),
    ADMIN_EXEC(4, isAdministrator = true),
    DEV(5, isAdministrator = true),
}

val Account.canInvite: Boolean
    get() = TeamRole.entries.any { it.name == userType && it.isAdministrator }

@Serializable
data class Invitation(
    val id: String,
    val emailAddress: String,
    val userType: String,
    val expiresAt: Instant,
) {
    /** Null for a role that this version of the app does not know. */
    val role: TeamRole? get() = TeamRole.entries.find { it.name == userType }

    /** Counts the current day, so that it is never 0 while the code works. */
    fun daysLeft(now: Instant): Int = ((expiresAt - now) / 1.days).toInt().coerceAtLeast(0) + 1
}

/** Lets administrators invite people to the team. */
class TeamRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
) {
    /** Those that still work. */
    suspend fun loadInvitations(): ApiResult<List<Invitation>> = accounts.authorized { client.get(PATH, it) }

    /** Sends a code by email, in place of any earlier one. */
    suspend fun invite(
        emailAddress: String,
        role: TeamRole,
    ): ApiResult<Unit> = accounts.authorized { client.post(PATH, NewInvitationDto(emailAddress, role.code), it) }

    suspend fun withdraw(id: String): ApiResult<Unit> = accounts.authorized { client.delete("$PATH/$id", it) }

    @Serializable
    private class NewInvitationDto(val emailAddress: String, val userType: Int)

    private companion object {
        const val PATH = "/management/invitations"
    }
}

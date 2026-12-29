package com.simbiri.artnovax.privacy

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.player.RunRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

data class PrivacyChoices(
    /** Whether past sessions and moods may shape suggestions. */
    val isPersonalized: Boolean,
    /** Names of the server, including those that this version does not know. */
    val avoided: Set<String>,
)

/** What happens when the account is deleted. */
@Serializable
data class DeletionPlan(
    val canDelete: Boolean,
    /** Communities with other members, which need a new owner first. */
    val blockingCommunities: List<Community> = emptyList(),
    val deletedCommunities: List<Community> = emptyList(),
) {
    @Serializable
    data class Community(val name: String)
}

/**
 * The privacy choices of the user. The server also offers permissions for
 * things that the app does not do; the app does not ask for those.
 */
class PrivacyRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
    private val runs: RunRepository,
) {
    suspend fun load(): ApiResult<PrivacyChoices> {
        val consents = accounts.authorized { client.get<List<ConsentDto>>("/me/consents", it) }
        if (consents !is ApiResult.Success) return consents as ApiResult.Failure
        val avoided = accounts.authorized { client.get<AvoidedDto>("/me/content-preferences", it) }
        if (avoided !is ApiResult.Success) return avoided as ApiResult.Failure

        return ApiResult.Success(
            PrivacyChoices(
                isPersonalized = consents.data.any { it.type == PERSONALIZATION && it.granted },
                avoided = avoided.data.avoid,
            )
        )
    }

    suspend fun setPersonalized(
        isAllowed: Boolean,
    ): ApiResult<Unit> = accounts.authorized {
        client.put("/me/consents/$PERSONALIZATION", DecisionDto(isAllowed), it)
    }

    suspend fun setAvoided(
        avoided: Set<String>,
    ): ApiResult<Unit> = accounts.authorized { client.put("/me/content-preferences", AvoidedDto(avoided), it) }

    /** Everything that the server knows about the user, as readable JSON. */
    suspend fun export(): ApiResult<String> =
        when (val result = accounts.authorized { client.get<JsonElement>("/me/export", it) }) {
            is ApiResult.Success -> ApiResult.Success(READABLE.encodeToString(JsonElement.serializer(), result.data))
            is ApiResult.Failure -> result
        }

    suspend fun deletionPlan(): ApiResult<DeletionPlan> = accounts.authorized { client.get("/me/deletion", it) }

    /** Also removes drawings and texts, which only this device has. */
    suspend fun deleteAccount(
        password: String,
    ): ApiResult<Unit> = accounts.deleteAccount(password, beforeSignOut = runs::forgetUser)

    @Serializable
    private class ConsentDto(val type: String, val granted: Boolean)

    @Serializable
    private class DecisionDto(val granted: Boolean)

    @Serializable
    private class AvoidedDto(val avoid: Set<String>)

    private companion object {
        const val PERSONALIZATION = "PERSONALIZATION"
        val READABLE = Json { prettyPrint = true }
    }
}

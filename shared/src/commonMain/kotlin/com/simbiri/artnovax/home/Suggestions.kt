package com.simbiri.artnovax.home

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.catalog.Goal
import com.simbiri.artnovax.catalog.SessionSummary
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import kotlinx.datetime.TimeZoneContext
import kotlinx.serialization.Serializable

@Serializable
data class Suggestions(
    /** The user may need support and not only a session. */
    val supportSuggested: Boolean = false,
    val recommendations: List<Suggestion> = emptyList(),
)

@Serializable
data class Suggestion(
    val session: SessionSummary,
    val reasons: List<Reason> = emptyList(),
) {
    /** As text, so that a new reason on the server does not break older apps. */
    @Serializable
    data class Reason(
        val code: String,
        val goal: String? = null,
    ) {
        val knownGoal: Goal? get() = Goal.entries.find { it.name == goal }
    }
}

class SuggestionRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
) {
    /** The server prefers sessions in the given [language] and for the time of day. */
    suspend fun load(
        language: String,
    ): ApiResult<Suggestions> {
        val timeZone = TimeZoneContext.System.currentTimeZone().id.replace("+", "%2B")
        return accounts.authorized { token ->
            client.get("/me/recommendations?limit=$COUNT&timeZone=$timeZone&locale=$language", token)
        }
    }

    private companion object {
        const val COUNT = 4
    }
}

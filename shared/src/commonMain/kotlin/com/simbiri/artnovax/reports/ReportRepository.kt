package com.simbiri.artnovax.reports

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Names of the server, in the order in which the app offers them. */
enum class ReportReason {
    UPSETTING,
    CULTURALLY_INSENSITIVE,
    INACCURATE,
    TECHNICAL_PROBLEM,
    OTHER,
}

enum class ReportStatus {
    OPEN,

    /** The session was corrected or removed. */
    RESOLVED,

    /** No change was needed. */
    DISMISSED,
}

/** What a user reported. The server does not say who it was. */
@Serializable
data class Report(
    val id: String,
    val therapySessionId: String,
    val sessionTitle: String,
    val reason: String,
    val details: String? = null,
    val createdAt: Instant,
) {
    /** Unknown reasons of a newer server count as other ones. */
    val knownReason: ReportReason get() = ReportReason.entries.find { it.name == reason } ?: ReportReason.OTHER
}

@Serializable
data class SentReport(
    /** Whether the user may need the help lines. */
    val supportSuggested: Boolean = false,
)

/** Tells the team about sessions that are not right. */
class ReportRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
) {
    suspend fun send(
        sessionId: String,
        reason: ReportReason,
        details: String?,
    ): ApiResult<SentReport> = accounts.authorized {
        client.post("/therapy-sessions/$sessionId/reports", NewReportDto(reason.name, details), it)
    }

    /** All of them for administrators, and for authors those about their own sessions. The oldest come first. */
    suspend fun load(status: ReportStatus): ApiResult<List<Report>> {
        val reports = mutableListOf<Report>()

        do {
            val page = accounts.authorized {
                client.get<List<Report>>("$PATH?status=$status&limit=$PAGE_SIZE&offset=${reports.size}", it)
            }
            when (page) {
                is ApiResult.Failure -> return page
                is ApiResult.Success -> reports += page.data
            }
        } while (page.data.size == PAGE_SIZE)

        return ApiResult.Success(reports.distinctBy { it.id })
    }

    suspend fun close(
        id: String,
        status: ReportStatus,
    ): ApiResult<Unit> = accounts.authorized { client.put("$PATH/$id", DecisionDto(status.name), it) }

    @Serializable
    private class NewReportDto(val reason: String, val details: String?)

    @Serializable
    private class DecisionDto(val status: String)

    companion object {
        const val MAX_DETAILS_LENGTH = 1_000
        private const val PATH = "/management/content-reports"
        private const val PAGE_SIZE = 100
    }
}

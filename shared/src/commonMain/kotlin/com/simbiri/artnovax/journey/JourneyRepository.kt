package com.simbiri.artnovax.journey

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.AccountState
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunRepository
import com.simbiri.artnovax.player.RunStage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/** Past attempts from every device of the user, also readable offline. */
class JourneyRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
    private val runs: RunRepository,
) {
    /** What the server told, for each user. */
    private val known = MutableStateFlow<Map<String, List<PastRun>>>(emptyMap())

    /** Null until something is known about the current user. */
    val history: Flow<List<PastRun>?> = combine(accounts.state, known, runs.runs) { state, known, local ->
        val userId = (state as? AccountState.SignedIn)?.account?.userId
        val own = local.values.filter { it.userId == userId && it.stage != RunStage.BEFORE }
        if (userId == null || (known[userId] == null && own.isEmpty())) return@combine null

        // This device knows its own attempts best.
        (known[userId].orEmpty().associateBy { it.id } + own.associate { it.id to PastRun.of(it) }).values.toList()
    }

    suspend fun load(): ApiResult<Unit> {
        val userId = currentUserId() ?: return ApiResult.Failure(ApiError.Unauthorized)
        if (known.value[userId] == null) {
            runs.savedHistory(userId)?.let { saved -> known.update { mapOf(userId to saved) + it } }
        }
        runs.sync(userId)

        // Whatever the server knew before this and does not mention now has
        // been deleted on another device.
        val sentBefore = runs.runs.value.values.filter { it.userId == userId && !it.isWaitingForSync && it.syncedAt != null }
        val loaded = when (val result = loadAll()) {
            is ApiResult.Failure -> return result
            is ApiResult.Success -> result.data
        }
        val ids = loaded.mapTo(mutableSetOf()) { it.id }
        sentBefore.filter { it.id !in ids }.forEach { runs.forget(userId, it.id) }

        known.update { it + (userId to loaded) }
        runs.saveHistory(userId, loaded)
        return ApiResult.Success(Unit)
    }

    /** With drawings and texts, when the attempt was made on this device. */
    fun localRun(id: String): Run? = runs.runs.value[id]

    suspend fun delete(
        id: String,
    ): ApiResult<Unit> {
        val userId = currentUserId() ?: return ApiResult.Failure(ApiError.Unauthorized)
        val result = runs.delete(userId, id)

        if (result is ApiResult.Success) {
            val left = known.value[userId].orEmpty().filter { it.id != id }
            known.update { it + (userId to left) }
            runs.saveHistory(userId, left)
        }
        return result
    }

    private suspend fun loadAll(): ApiResult<List<PastRun>> {
        val all = mutableListOf<PastRun>()
        while (true) {
            // The plus of an offset would otherwise arrive as a space.
            val before = all.lastOrNull()?.let { "&startedBefore=" + it.startedAt.replace("+", "%2B") }.orEmpty()
            val page = accounts.authorized { token ->
                client.get<List<PastRun>>("/me/therapy-runs?limit=$PAGE_SIZE$before", token)
            }
            when (page) {
                is ApiResult.Failure -> return page
                is ApiResult.Success -> all += page.data
            }
            if (page.data.size < PAGE_SIZE) return ApiResult.Success(all.distinctBy { it.id })
        }
    }

    private fun currentUserId() = (accounts.state.value as? AccountState.SignedIn)?.account?.userId

    private companion object {
        const val PAGE_SIZE = 100
    }
}

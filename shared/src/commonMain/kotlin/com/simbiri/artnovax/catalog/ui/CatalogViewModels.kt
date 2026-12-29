package com.simbiri.artnovax.catalog.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.catalog.CatalogRepository
import com.simbiri.artnovax.catalog.Goal
import com.simbiri.artnovax.catalog.SessionDetails
import com.simbiri.artnovax.catalog.SessionSummary
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.network.isNotFound
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunRepository
import com.simbiri.artnovax.player.RunStatus
import kotlinx.coroutines.launch

/** What the last attempt to load something from the server led to. */
enum class Loading { RUNNING, DONE, OFFLINE, FAILED, GONE }

class SessionListViewModel(
    private val catalog: CatalogRepository,
) : ViewModel() {
    /** Null until something can be shown. */
    var sessions by mutableStateOf<List<SessionSummary>?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set
    private var chosenGoal by mutableStateOf<Goal?>(null)

    /** Only goals that lead to a session. */
    val goals: List<Goal> get() = Goal.entries.filter { goal -> sessions.orEmpty().any { goal in it.goals } }

    /** Ignores a goal whose last session has disappeared. */
    val goal: Goal? get() = chosenGoal?.takeIf { it in goals }

    val visibleSessions: List<SessionSummary> get() = sessions.orEmpty().filter { goal == null || goal in it.goals }

    /** Choosing the same goal again shows everything. */
    fun toggle(goal: Goal) {
        chosenGoal = if (this.goal == goal) null else goal
    }

    /** Shows the saved list at once and replaces it with the current one. */
    fun load() {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING

        viewModelScope.launch {
            if (sessions == null) sessions = catalog.savedSessions()
            val result = catalog.loadSessions()
            if (result is ApiResult.Success) sessions = result.data
            loading = result.toLoading()
        }
    }
}

class SessionDetailsViewModel(
    private val catalog: CatalogRepository,
    private val runs: RunRepository,
    private val id: String,
) : ViewModel() {
    var session by mutableStateOf<SessionDetails?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set

    /** The run that the user can continue. */
    var unfinished by mutableStateOf<Run?>(null)
        private set

    init {
        load()
        viewModelScope.launch { runs.runs.collect { unfinished = runs.unfinishedRun(id) } }
    }

    /** The old attempt stays in the history of the user. */
    fun giveUpUnfinished() {
        val run = unfinished ?: return
        unfinished = null
        runs.save(run.change { copy(status = RunStatus.ABANDONED, endedAt = Run.now()) }, thenSync = true)
    }

    fun load() {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING

        viewModelScope.launch {
            if (session == null) session = catalog.savedDetails(id)
            val result = catalog.loadDetails(id)
            if (result is ApiResult.Success) session = result.data
            loading = result.toLoading()
        }
    }
}

internal fun ApiResult<*>.toLoading(): Loading = when {
    this is ApiResult.Success -> Loading.DONE
    isNotFound() -> Loading.GONE
    this == ApiResult.Failure(ApiError.Offline) -> Loading.OFFLINE
    else -> Loading.FAILED
}

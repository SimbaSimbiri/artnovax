package com.simbiri.artnovax.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.AccountState
import com.simbiri.artnovax.catalog.CatalogRepository
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.toLoading
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunRepository
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.time.Instant

class HomeViewModel(
    private val suggestionRepository: SuggestionRepository,
    private val catalog: CatalogRepository,
    accounts: AccountRepository,
    runs: RunRepository,
) : ViewModel() {
    var firstName by mutableStateOf<String?>(null)
        private set

    /** The one that the user worked on last. */
    var unfinished by mutableStateOf<Run?>(null)
        private set

    /** Null until something can be shown. */
    var suggestions by mutableStateOf<Suggestions?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set

    /** Without the session that the page already offers to continue. */
    val visibleSuggestions: List<Suggestion>
        get() = suggestions?.recommendations.orEmpty().filter { it.session.id != unfinished?.session?.id }

    init {
        viewModelScope.launch {
            combine(accounts.state, runs.runs) { state, all -> (state as? AccountState.SignedIn)?.account to all }
                .collect { (account, all) ->
                    firstName = account?.firstName
                    unfinished = all.values.filter { it.userId == account?.userId && it.isUnfinished }
                        .maxByOrNull { Instant.parse(it.updatedAt) }
                }
        }
    }

    fun load(
        language: String,
    ) {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING

        viewModelScope.launch {
            val result = suggestionRepository.load(language)
            if (result is ApiResult.Success) {
                suggestions = result.data
            } else if (suggestions == null) {
                // Better than an empty page, but without reasons.
                suggestions = catalog.savedSessions()?.take(OFFLINE_COUNT)?.takeIf { it.isNotEmpty() }
                    ?.let { saved -> Suggestions(recommendations = saved.map { Suggestion(it) }) }
            }
            loading = result.toLoading()
        }
    }

    private companion object {
        const val OFFLINE_COUNT = 4
    }
}

package com.simbiri.artnovax.journey.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.catalog.SessionStep
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.toLoading
import com.simbiri.artnovax.journey.Journey
import com.simbiri.artnovax.journey.JourneyRepository
import com.simbiri.artnovax.journey.PastRun
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.player.Drawing
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunRepository
import com.simbiri.artnovax.player.ui.isDrawn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import kotlin.time.Clock

class JourneyViewModel(
    private val journeys: JourneyRepository,
) : ViewModel() {
    /** Null until something can be shown. */
    var journey by mutableStateOf<Journey?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set

    init {
        viewModelScope.launch {
            journeys.history.collect { runs ->
                val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
                journey = runs?.let { Journey.of(it, today) }
            }
        }
    }

    fun load() {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING
        viewModelScope.launch { loading = journeys.load().toLoading() }
    }
}

class PastRunViewModel(
    private val journeys: JourneyRepository,
    private val runs: RunRepository,
    private val id: String,
) : ViewModel() {
    var run by mutableStateOf<PastRun?>(null)
        private set

    /** What only this device has. */
    var local by mutableStateOf<Run?>(null)
        private set
    var drawings by mutableStateOf<List<Pair<SessionStep, Drawing>>>(emptyList())
        private set
    var isDeleting by mutableStateOf(false)
        private set
    var deletion by mutableStateOf<Loading?>(null)
        private set

    init {
        viewModelScope.launch {
            run = journeys.history.map { all -> all?.find { it.id == id } }.first { it != null }
            val own = journeys.localRun(id) ?: return@launch
            local = own
            drawings = own.session.steps.filter { it.activity.isDrawn }
                .mapNotNull { step -> runs.drawing(own, step.id)?.let { step to it } }.filter { (_, drawing) -> drawing.visibleStrokes.isNotEmpty() }
        }
    }

    fun delete() {
        if (isDeleting) return
        isDeleting = true
        viewModelScope.launch {
            deletion = journeys.delete(id).let { if (it is ApiResult.Success) Loading.DONE else it.toLoading() }
            isDeleting = false
        }
    }
}

package com.simbiri.artnovax.player.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.catalog.Activity
import com.simbiri.artnovax.catalog.CatalogRepository
import com.simbiri.artnovax.catalog.SessionStep
import com.simbiri.artnovax.drawing.DrawingState
import com.simbiri.artnovax.drawing.DrawingTool
import com.simbiri.artnovax.drawing.Ink
import com.simbiri.artnovax.drawing.LineWidth
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.player.Drawing
import com.simbiri.artnovax.player.Run
import com.simbiri.artnovax.player.RunRepository
import com.simbiri.artnovax.player.RunStage
import com.simbiri.artnovax.player.RunStatus
import com.simbiri.artnovax.player.StepStatus
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Leads through a session. Everything is saved as it happens, so the user can
 * leave at any time and continue later.
 */
class PlayerViewModel(
    private val runs: RunRepository,
    private val catalog: CatalogRepository,
    private val sessionId: String,
) : ViewModel() {
    /** Null while loading. */
    var run by mutableStateOf<Run?>(null)
        private set

    /** The session was never opened on this device, which is offline now. */
    var isMissing by mutableStateOf(false)
        private set
    var isPaused by mutableStateOf(false)
        private set

    /** What the user writes in the current step. */
    var text by mutableStateOf(TextFieldState())
        private set
    val reflection = TextFieldState()

    /** Null for steps without a drawing, and until a saved one is open. */
    var drawing by mutableStateOf<DrawingState?>(null)
        private set
    private var savedChanges = 0
    private var unsavedSeconds = 0

    init {
        load()
        saveWhileTyping()
        saveWhileDrawing()
    }

    fun load() {
        isMissing = false
        viewModelScope.launch {
            val saved = runs.unfinishedRun(sessionId)
            val session = saved?.session ?: catalog.savedDetails(sessionId)
                ?: (catalog.loadDetails(sessionId) as? ApiResult.Success)?.data
            run = saved ?: session?.takeIf { it.steps.isNotEmpty() }?.let(runs::newRun)?.let {
                it.copy(session = it.session.copy(modules = it.session.steps))
            }
            isMissing = run == null
            saved?.let { reflection.edit { replace(0, length, it.reflection) } }
            openStep()
        }
    }

    /** Choosing the same mood again takes it back. */
    fun chooseMoodBefore(mood: Int) = change { copy(moodBefore = mood.takeIf { it != moodBefore }) }

    fun chooseMoodAfter(mood: Int) = change { copy(moodAfter = mood.takeIf { it != moodAfter }) }

    fun chooseRating(rating: Int) = change { copy(rating = rating.takeIf { it != this.rating }) }

    fun begin() {
        change { copy(stage = RunStage.STEPS) }
        enterStep()
    }

    fun next() = leaveStep(StepStatus.COMPLETED)

    fun skip() {
        if (run?.step?.isSkippable == true) leaveStep(StepStatus.SKIPPED)
    }

    fun previous() {
        val current = run ?: return
        saveInput()
        when {
            current.stage == RunStage.AFTER -> change { copy(stage = RunStage.STEPS) }
            current.stepIndex > 0 -> change { copy(stepIndex = stepIndex - 1) }
            else -> return
        }
        enterStep()
    }

    fun togglePause() {
        isPaused = !isPaused
        saveInput()
    }

    /** Called every second while the user can see the step. */
    fun tick() {
        val current = run ?: return
        if (isPaused || current.stage != RunStage.STEPS) return
        run = current.changeStep(addSeconds = 1)

        if (++unsavedSeconds >= SAVE_EVERY_SECONDS) save()
    }

    fun finish() {
        change {
            copy(
                stage = RunStage.DONE,
                status = RunStatus.COMPLETED,
                endedAt = Run.now(),
                reflection = this@PlayerViewModel.reflection.text.toString().take(Run.MAX_REFLECTION_LENGTH),
            )
        }
        save(thenSync = true)
    }

    /** The app may be closed at any time after this. */
    fun saveInput() {
        val current = run ?: return
        if (current.stage == RunStage.BEFORE || current.stage == RunStage.DONE) return
        saveDrawing()
        val written = text.text.toString()
        val step = current.step

        run = current.copy(
            reflection = reflection.text.toString().take(Run.MAX_REFLECTION_LENGTH),
            texts = if (step == null || !step.activity.isWritten) {
                current.texts
            } else {
                current.texts + (step.id to written)
            },
        ).let { if (it == current) it else it.change { this } }
        save()
    }

    override fun onCleared() {
        saveInput()
        if (run?.isUnfinished == true) save(thenSync = true)
    }

    private fun leaveStep(
        status: StepStatus,
    ) {
        val current = run ?: return
        // A double tap must not finish the next step too.
        if (current.stage != RunStage.STEPS || isOpening) return
        saveInput()
        run = run?.changeStep(status)
        val isLast = current.stepIndex == current.session.steps.lastIndex
        change { if (isLast) copy(stage = RunStage.AFTER) else copy(stepIndex = stepIndex + 1) }
        if (isLast) save(thenSync = true) else enterStep()
    }

    private fun enterStep() {
        isPaused = false
        run = run?.changeStep()
        save(thenSync = true)
        viewModelScope.launch { openStep() }
    }

    private var isOpening = false

    private suspend fun openStep() {
        val current = run ?: return
        val step = current.step ?: return
        isOpening = true
        text = TextFieldState(current.texts[step.id].orEmpty())
        drawing = null

        if (step.activity.isDrawn) {
            val state = DrawingState().apply { prepareFor(step) }
            runs.drawing(current, step.id)?.takeIf { it.strokes.isNotEmpty() }?.let { state.open(it.strokes, it.page, it.hiddenLayers) }
            savedChanges = state.changeCount
            drawing = state
        }
        isOpening = false
    }

    private fun DrawingState.prepareFor(
        step: SessionStep,
    ) {
        val isPainting = step.activity == Activity.PAINTING
        tool = if (isPainting) DrawingTool.MARKER else DrawingTool.PENCIL
        width = (if (isPainting) LineWidth.WIDE else LineWidth.MEDIUM).pixels
        color = (if (isPainting) Ink.BLUE else Ink.DARK).color
    }

    private fun saveDrawing() {
        val state = drawing ?: return
        val current = run ?: return
        val step = current.step ?: return
        if (state.changeCount == savedChanges) return
        savedChanges = state.changeCount
        runs.saveDrawing(current, step.id, Drawing(state.strokes.toList(), state.pageSize, state.hiddenLayers))
    }

    @OptIn(FlowPreview::class)
    private fun saveWhileTyping() {
        viewModelScope.launch {
            snapshotFlow { text.text.toString() to reflection.text.toString() }
                .drop(1).debounce(SAVE_DELAY_MILLIS).collect { saveInput() }
        }
    }

    @OptIn(FlowPreview::class)
    private fun saveWhileDrawing() {
        viewModelScope.launch {
            snapshotFlow { drawing?.changeCount }.drop(1).debounce(SAVE_DELAY_MILLIS).collect { saveDrawing() }
        }
    }

    private fun change(
        change: Run.() -> Run,
    ) {
        run = run?.change(change)
        save()
    }

    /** A session only counts as started once the user has begun. */
    private fun save(
        thenSync: Boolean = false,
    ) {
        val current = run ?: return
        if (current.stage == RunStage.BEFORE) return
        unsavedSeconds = 0
        // The repository knows best what the server has received.
        runs.save(current.copy(syncedAt = runs.runs.value[current.id]?.syncedAt), thenSync)
    }

    private companion object {
        const val SAVE_EVERY_SECONDS = 10
        const val SAVE_DELAY_MILLIS = 700L
    }
}

internal val Activity.isDrawn: Boolean
    get() = this == Activity.DRAWING || this == Activity.DOODLING || this == Activity.PAINTING

internal val Activity.isWritten: Boolean
    get() = this == Activity.JOURNALING || this == Activity.REFLECTION || this == Activity.POETRY ||
        this == Activity.PROMPT

package com.simbiri.artnovax.editor.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.account.ui.FormViewModel
import com.simbiri.artnovax.breathing.BreathingGuide
import com.simbiri.artnovax.catalog.Activity
import com.simbiri.artnovax.catalog.Caution
import com.simbiri.artnovax.catalog.Goal
import com.simbiri.artnovax.catalog.Intensity
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.toLoading
import com.simbiri.artnovax.editor.EditorRepository
import com.simbiri.artnovax.editor.EditorRights
import com.simbiri.artnovax.editor.EditorRules
import com.simbiri.artnovax.editor.ManagedSession
import com.simbiri.artnovax.editor.ManagedStep
import com.simbiri.artnovax.editor.SessionInfo
import com.simbiri.artnovax.editor.Stage
import com.simbiri.artnovax.editor.StageChange
import com.simbiri.artnovax.editor.StepContent
import com.simbiri.artnovax.media.MediaFile
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.video.YouTubeVideo
import kotlinx.coroutines.launch

class EditorListViewModel(
    private val repository: EditorRepository,
    val rights: EditorRights,
) : ViewModel() {
    /** Null until they were loaded for the first time. */
    var sessions by mutableStateOf<List<ManagedSession>?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set
    private var chosenStage by mutableStateOf<Stage?>(null)

    val stages: List<Stage> get() = Stage.entries.filter { stage -> sessions.orEmpty().any { it.stage == stage } }
    val stage: Stage? get() = chosenStage?.takeIf { it in stages }

    /** What waits for a decision of this user comes first. */
    val visibleSessions: List<ManagedSession>
        get() = sessions.orEmpty().filter { stage == null || it.stage == stage }
            .sortedWith(compareBy({ !rights.canDecide(it) }, { it.stage?.ordinal ?: Stage.entries.size }, { it.title }))

    /** Choosing the same stage again shows everything. */
    fun toggle(stage: Stage) {
        chosenStage = if (this.stage == stage) null else stage
    }

    fun load() {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING

        viewModelScope.launch {
            val result = repository.loadSessions()
            if (result is ApiResult.Success) sessions = result.data
            loading = result.toLoading()
        }
    }
}

class EditorSessionViewModel(
    private val repository: EditorRepository,
    val rights: EditorRights,
    private val id: String,
) : FormViewModel() {
    var session by mutableStateOf<ManagedSession?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set

    fun load() {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING
        viewModelScope.launch { reload() }
    }

    /** [distance] is -1 for one place up and 1 for one place down. */
    fun move(
        step: ManagedStep,
        distance: Int,
    ) {
        val ids = session?.steps.orEmpty().map { it.id }.toMutableList()
        val from = ids.indexOf(step.id)
        if (from < 0 || from + distance !in ids.indices) return
        ids.add(from + distance, ids.removeAt(from))
        sendAndReload { repository.reorder(id, ids) }
    }

    fun delete(step: ManagedStep) = sendAndReload { repository.deleteStep(id, step.id) }

    fun remove(file: MediaFile) = sendAndReload { repository.removeMedia(id, file) }

    fun change(change: StageChange) = sendAndReload { repository.change(id, change) }

    fun deleteDraft(onDeleted: () -> Unit) = send {
        if (repository.delete(id).isSuccessOrShown()) onDeleted()
    }

    fun revise(onRevised: (newId: String) -> Unit) = send {
        val result = repository.revise(id)
        if (result.isSuccessOrShown() && result is ApiResult.Success) onRevised(result.data)
    }

    /** Also after a failure, which may mean that someone else was faster. */
    private fun sendAndReload(
        request: suspend () -> ApiResult<Unit>,
    ) = send {
        request().isSuccessOrShown()
        reload()
    }

    private suspend fun reload() {
        val result = repository.load(id)
        if (result is ApiResult.Success) session = result.data
        loading = result.toLoading()
    }
}

/** A form that knows whether something would be lost. */
abstract class EditorFormViewModel<T> : FormViewModel() {
    var loading by mutableStateOf(Loading.RUNNING)
        protected set

    /** What the form started with, for noticing changes. */
    private var original by mutableStateOf<T?>(null)

    var isSaved by mutableStateOf(false)
        private set

    protected abstract val current: T
    protected abstract val isValid: Boolean

    val hasChanges: Boolean get() = loading == Loading.DONE && !isSaved && current != original

    protected fun startEditing() {
        original = current
        loading = Loading.DONE
    }

    protected abstract suspend fun send(content: T): ApiResult<*>

    fun save() = send(isValid) { if (send(current).isSuccessOrShown()) isSaved = true }
}

/** Creates a draft when [sessionId] is null. */
class SessionInfoViewModel(
    private val repository: EditorRepository,
    private val sessionId: String?,
) : EditorFormViewModel<SessionInfo>() {
    val title = TextFieldState()
    val tagline = TextFieldState()
    val description = TextFieldState()
    var intensity by mutableStateOf(Intensity.GENTLE.name)
        private set
    var goals by mutableStateOf(emptySet<String>())
        private set
    var cautions by mutableStateOf(emptySet<String>())
        private set

    /** The ID of a draft that was just created. */
    var createdId by mutableStateOf<String?>(null)
        private set

    /** Keeps what the form does not show. */
    private var loaded = SessionInfo(
        title = "", description = "", intensity = intensity, goalTags = emptyList(), contraindications = emptyList(),
    )

    val isTitleValid get() = title.value.length in EditorRules.MIN_TITLE..EditorRules.MAX_TITLE
    override val isValid get() = isTitleValid
    override val current
        get() = loaded.copy(
            title = title.value,
            tagline = tagline.value.ifEmpty { null },
            description = description.value,
            intensity = intensity,
            goalTags = goals.sorted(),
            contraindications = cautions.sorted(),
        )

    init {
        load()
    }

    fun load() {
        if (sessionId == null) return startEditing()
        loading = Loading.RUNNING
        viewModelScope.launch {
            val result = repository.load(sessionId)
            if (result !is ApiResult.Success) {
                loading = result.toLoading()
                return@launch
            }
            loaded = result.data.info
            title.setTextAndPlaceCursorAtEnd(loaded.title)
            tagline.setTextAndPlaceCursorAtEnd(loaded.tagline.orEmpty())
            description.setTextAndPlaceCursorAtEnd(loaded.description)
            intensity = loaded.intensity
            goals = loaded.goalTags.toSet()
            cautions = loaded.contraindications.toSet()
            startEditing()
        }
    }

    fun choose(intensity: Intensity) {
        this.intensity = intensity.name
    }

    fun toggle(goal: Goal) {
        goals = goals.toggled(goal.name)
    }

    fun toggle(caution: Caution) {
        cautions = cautions.toggled(caution.name)
    }

    override suspend fun send(content: SessionInfo): ApiResult<*> =
        if (sessionId == null) {
            repository.create(content).also { if (it is ApiResult.Success) createdId = it.data }
        } else {
            repository.update(sessionId, content)
        }

    private fun Set<String>.toggled(name: String) = if (name in this) this - name else this + name
}

/** Adds a step at the end when [stepId] is null. */
class StepViewModel(
    private val repository: EditorRepository,
    private val sessionId: String,
    private val stepId: String?,
) : EditorFormViewModel<StepContent>() {
    val title = TextFieldState()
    val instructions = TextFieldState()
    val whyThisHelps = TextFieldState()
    val goal = TextFieldState()
    val minutes = TextFieldState()
    val videoLink = TextFieldState()
    var activity by mutableStateOf(Activity.DRAWING.name)
        private set
    var isSkippable by mutableStateOf(false)

    /** Kept while the user looks at other activities. */
    var breathing by mutableStateOf(BreathingGuide.CALM)
    val isBreathing get() = activity == Activity.BREATHING.name

    private var loaded = StepContent("", "", "", "", activity, 0)
    private var position = 0

    val isTitleValid get() = title.value.length in EditorRules.MIN_TITLE..EditorRules.MAX_TITLE
    val isVideoValid get() = videoLink.value.isEmpty() || YouTubeVideo.of(videoLink.value) != null

    /** May stay empty in a draft. */
    val isTimeValid get() = minutes.value.isEmpty() || minutes.value.toIntOrNull() in 1..EditorRules.MAX_STEP_MINUTES
    override val isValid get() = isTitleValid && isVideoValid && isTimeValid
    override val current
        get() = loaded.copy(
            title = title.value,
            goal = goal.value,
            instructions = instructions.value,
            whyThisHelps = whyThisHelps.value,
            modality = activity,
            estimatedDurationSeconds = seconds,
            isSkippable = isSkippable,
            // An incomplete link counts as a change too.
            videoUrl = videoLink.value.ifEmpty { null }?.let { YouTubeVideo.of(it)?.address ?: it },
            breathing = breathing.takeIf { isBreathing },
        )

    /** Keeps durations such as 90 seconds unless the user changes them. */
    private val seconds: Int
        get() = if (minutes.value == minutesOf(loaded)) {
            loaded.estimatedDurationSeconds
        } else {
            (minutes.value.toIntOrNull() ?: 0) * 60
        }

    init {
        load()
    }

    fun load() {
        loading = Loading.RUNNING
        viewModelScope.launch {
            val result = repository.load(sessionId)
            if (result !is ApiResult.Success) {
                loading = result.toLoading()
                return@launch
            }
            position = result.data.steps.size
            if (stepId != null) {
                loaded = result.data.steps.find { it.id == stepId }?.content ?: run {
                    loading = Loading.GONE
                    return@launch
                }
                title.setTextAndPlaceCursorAtEnd(loaded.title)
                instructions.setTextAndPlaceCursorAtEnd(loaded.instructions)
                whyThisHelps.setTextAndPlaceCursorAtEnd(loaded.whyThisHelps)
                goal.setTextAndPlaceCursorAtEnd(loaded.goal)
                minutes.setTextAndPlaceCursorAtEnd(minutesOf(loaded))
                videoLink.setTextAndPlaceCursorAtEnd(loaded.videoUrl.orEmpty())
                activity = loaded.modality
                loaded.breathing?.let { breathing = it }
                isSkippable = loaded.isSkippable
            }
            startEditing()
        }
    }

    fun choose(activity: Activity) {
        this.activity = activity.name
    }

    override suspend fun send(content: StepContent): ApiResult<*> =
        if (stepId == null) {
            repository.addStep(sessionId, position, content)
        } else {
            repository.updateStep(sessionId, stepId, content)
        }

    private fun minutesOf(step: StepContent): String =
        if (step.estimatedDurationSeconds == 0) "" else "${((step.estimatedDurationSeconds + 30) / 60).coerceAtLeast(1)}"
}

private val TextFieldState.value get() = text.toString().trim()

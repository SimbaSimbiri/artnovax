package com.simbiri.artnovax.reminders

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.AccountState
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.player.RunRepository
import com.simbiri.artnovax.player.RunStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZoneContext
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.time.Instant

/** Settings on this device, and whether the server knows them. */
@Serializable
data class SavedReminders(
    val settings: ReminderSettings,
    val isSent: Boolean,
)

/**
 * Plans reminders on the device, so that they come without internet and after
 * a restart. The server only shares the settings between devices.
 */
class ReminderRepository(
    private val client: ApiClient,
    private val accounts: AccountRepository,
    private val runs: RunRepository,
    private val scheduler: ReminderScheduler,
    private val scope: CoroutineScope,
) {
    private val mutableSaved = MutableStateFlow<SavedReminders?>(null)
    val saved: StateFlow<SavedReminders?> = mutableSaved.asStateFlow()

    private val mutableNext = MutableStateFlow<PlannedReminder?>(null)
    val next: StateFlow<PlannedReminder?> = mutableNext.asStateFlow()

    /** Null until the account is known, and then the user it was planned for. */
    private val plannedFor = MutableStateFlow<PlannedFor?>(null)
    private val sending = Mutex()

    init {
        scope.launch {
            accounts.state.filter { it != AccountState.Unknown }
                .map { (it as? AccountState.SignedIn)?.account?.userId }.distinctUntilChanged()
                .collectLatest { userId -> followUser(userId) }
        }
    }

    private suspend fun followUser(
        userId: String?,
    ) {
        mutableSaved.value = userId?.let { runs.savedReminders(it) }
        if (userId == null) {
            plan(null)
            return
        }
        scope.launch { exchange(userId) }
        // A new session may make today's reminder unnecessary.
        runs.runs.map { it.keys }.distinctUntilChanged().collect { plan(userId) }
    }

    /** Works offline. The server is told as soon as possible. */
    suspend fun change(
        settings: ReminderSettings,
    ) {
        val userId = currentUserId() ?: return
        val zone = TimeZoneContext.System.currentTimeZone().id
        keep(userId, SavedReminders(settings.copy(timeZone = zone).withoutConflict(), isSent = false))
        plan(userId)
        scope.launch { exchange(userId) }
    }

    /** Sends own changes first, and otherwise takes over those of other devices. */
    suspend fun exchange(): Unit = currentUserId()?.let { exchange(it) } ?: Unit

    /**
     * Plans again, for example after a notification, a restart, or a change
     * of the clock. Returns once that is done, even when the app just started.
     */
    suspend fun planAgain() {
        val planned = plannedFor.filter { it != null }.first()
        plan(planned?.userId)
    }

    private suspend fun exchange(
        userId: String,
    ) = sending.withLock {
        val current = mutableSaved.value

        if (current != null && !current.isSent) {
            val result = accounts.authorized { client.put<ReminderSettings, Unit>("/me/reminders", current.settings, it) }
            // The user may have changed something else in the meantime.
            if (result is ApiResult.Success && mutableSaved.value == current) keep(userId, current.copy(isSent = true))
        } else {
            val result = accounts.authorized { client.get<ScheduleDto>("/me/reminders", it) }
            if (result is ApiResult.Success && mutableSaved.value == current && currentUserId() == userId) {
                keep(userId, SavedReminders(result.data.settings, isSent = true))
                plan(userId)
            }
        }
    }

    private suspend fun keep(
        userId: String,
        new: SavedReminders,
    ) {
        mutableSaved.value = new
        runs.saveReminders(userId, new)
    }

    private suspend fun plan(
        userId: String?,
    ) {
        val settings = if (userId == null) null else mutableSaved.value?.settings
        val next = settings?.next(
            now = Clock.System.now(),
            lastPracticedAt = lastPractice(userId.orEmpty()),
            zone = TimeZoneContext.System.currentTimeZone(),
        )
        mutableNext.value = next
        scheduler.plan(next)
        plannedFor.value = PlannedFor(userId)
    }

    private suspend fun lastPractice(
        userId: String,
    ): Instant? {
        val here = runs.runs.value.values.filter { it.userId == userId && it.stage != RunStage.BEFORE }.map { it.startedAt }
        val elsewhere = runs.savedHistory(userId).orEmpty().map { it.startedAt }
        return (here + elsewhere).maxOfOrNull { Instant.parse(it) }
    }

    private fun currentUserId(): String? = (accounts.state.value as? AccountState.SignedIn)?.account?.userId

    private class PlannedFor(val userId: String?)

    @Serializable
    private class ScheduleDto(val settings: ReminderSettings)
}

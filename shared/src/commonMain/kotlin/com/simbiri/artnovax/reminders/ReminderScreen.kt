package com.simbiri.artnovax.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.account.ui.FormScreen
import com.simbiri.artnovax.account.ui.FormText
import com.simbiri.artnovax.journey.ui.dateText
import com.simbiri.artnovax.privacy.Choice
import com.simbiri.artnovax.resources.*
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

class ReminderViewModel(
    private val reminders: ReminderRepository,
) : ViewModel() {
    val saved: StateFlow<SavedReminders?> = reminders.saved
    val next: StateFlow<PlannedReminder?> = reminders.next

    init {
        viewModelScope.launch { reminders.exchange() }
    }

    fun change(
        change: ReminderSettings.() -> ReminderSettings,
    ) {
        viewModelScope.launch { reminders.change((saved.value?.settings ?: ReminderSettings()).change()) }
    }
}

@Composable
fun ReminderScreen(
    settings: ReminderSettings,
    next: PlannedReminder?,
    onChange: (ReminderSettings.() -> ReminderSettings) -> Unit,
    onBack: () -> Unit,
) {
    val permission = rememberNotificationPermission()
    var choosesTime by remember { mutableStateOf(false) }
    val turnOn = { isOn: Boolean -> if (isOn && !permission.isGranted) permission.request() }

    FormScreen(stringResource(Res.string.reminders), onBack) {
        FormText(stringResource(Res.string.reminders_text))
        Choice(
            text = Res.string.reminder_enabled,
            isChosen = settings.reminderEnabled,
            role = Role.Switch,
            onChange = { isOn ->
                onChange { copy(reminderEnabled = isOn) }
                turnOn(isOn)
            },
        )
        if (settings.reminderEnabled) {
            HowOften(settings, onChange)
        }
        Choice(
            text = Res.string.nudge_enabled,
            isChosen = settings.nudgeEnabled,
            role = Role.Switch,
            onChange = { isOn ->
                onChange { copy(nudgeEnabled = isOn) }
                turnOn(isOn)
            },
        )
        if (settings.reminderEnabled || settings.nudgeEnabled) {
            OutlinedButton(onClick = { choosesTime = true }) {
                Text(stringResource(Res.string.reminder_time, settings.reminderTime))
            }
            if (!permission.isGranted) {
                FormMessage(Res.string.notifications_off)
                TextButton(onClick = permission::request) { Text(stringResource(Res.string.notifications_allow)) }
            } else if (next != null) {
                FormText(nextText(next))
            }
            if (!remindsWhenClosed) FormText(stringResource(Res.string.reminders_only_open))
        }
    }

    if (choosesTime) {
        TimeDialog(
            time = settings.time,
            onChoose = { time ->
                choosesTime = false
                onChange { copy(reminderTime = time) }
            },
            onDismiss = { choosesTime = false },
        )
    }
}

@Composable
private fun HowOften(
    settings: ReminderSettings,
    onChange: (ReminderSettings.() -> ReminderSettings) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = settings.frequency == ReminderSettings.Frequency.DAILY,
            onClick = { onChange { copy(frequency = ReminderSettings.Frequency.DAILY) } },
            label = { Text(stringResource(Res.string.reminder_daily)) },
        )
        FilterChip(
            selected = settings.frequency == ReminderSettings.Frequency.WEEKLY,
            onClick = { onChange { copy(frequency = ReminderSettings.Frequency.WEEKLY) } },
            label = { Text(stringResource(Res.string.reminder_weekly)) },
        )
    }
    if (settings.frequency == ReminderSettings.Frequency.WEEKLY) {
        val names = stringArrayResource(Res.array.weekdays)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReminderSettings.Day.entries.forEach { day ->
                FilterChip(
                    selected = settings.weeklyDay == day,
                    onClick = { onChange { copy(weeklyDay = day) } },
                    label = { Text(names.getOrNull(day.ordinal).orEmpty()) },
                )
            }
        }
    }
}

@Composable
private fun nextText(
    next: PlannedReminder,
): String {
    val time = next.at.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
    val weekday = stringArrayResource(Res.array.weekdays).getOrNull(time.dayOfWeek.ordinal).orEmpty()
    return stringResource(Res.string.reminder_next, weekday, dateText(time.date), time.time.toText())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    time: LocalTime,
    onChoose: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(time.hour, time.minute, is24Hour = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.reminder_choose_time)) },
        text = { TimeInput(state) },
        confirmButton = {
            TextButton(onClick = { onChoose(LocalTime(state.hour, state.minute).toText()) }) {
                Text(stringResource(Res.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Always as in 07:05, which the server expects. */
private fun LocalTime.toText(): String = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

package com.simbiri.artnovax.reminders

import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.app_name
import com.simbiri.artnovax.resources.notification_channel
import com.simbiri.artnovax.resources.notification_nudge
import com.simbiri.artnovax.resources.notification_reminder
import org.jetbrains.compose.resources.getString

class ReminderTexts(
    val channel: String,
    val title: String,
    val text: String,
)

/** Says nothing about health, because others may see the screen. */
suspend fun reminderTexts(
    kind: PlannedReminder.Kind,
) = ReminderTexts(
    channel = getString(Res.string.notification_channel),
    title = getString(Res.string.app_name),
    text = getString(
        when (kind) {
            PlannedReminder.Kind.REMINDER -> Res.string.notification_reminder
            PlannedReminder.Kind.NUDGE -> Res.string.notification_nudge
        }
    ),
)

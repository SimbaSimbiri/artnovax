package com.simbiri.artnovax

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.simbiri.artnovax.reminders.PlannedReminder
import com.simbiri.artnovax.reminders.PlannedReminder.Kind
import com.simbiri.artnovax.reminders.ReminderScheduler
import com.simbiri.artnovax.reminders.ReminderTexts
import com.simbiri.artnovax.reminders.reminderTexts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

private const val CHANNEL = "reminders"
private const val EXTRA_KIND = "kind"

/**
 * Uses two alarms, because Android offers no single one that is both fairly
 * punctual and works while the device sleeps deeply. The first to arrive
 * leads to a new plan, which replaces the other. Exact alarms would need a
 * permission that is meant for alarm clocks.
 */
class AndroidReminders(
    private val context: Context,
) : ReminderScheduler {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    override fun plan(reminder: PlannedReminder?) {
        // At most ten minutes late, but not during deep sleep.
        val punctual = alarm(PUNCTUAL, reminder)
        // Up to an hour late, but also during deep sleep.
        val duringSleep = alarm(DURING_SLEEP, reminder)

        if (reminder == null) {
            alarms.cancel(punctual)
            alarms.cancel(duringSleep)
        } else {
            val at = reminder.at.toEpochMilliseconds()
            alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MILLIS, punctual)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, duringSleep)
        }
    }

    private fun alarm(
        code: Int,
        reminder: PlannedReminder?,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        code,
        Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_KIND, reminder?.kind?.name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val PUNCTUAL = 0
        const val DURING_SLEEP = 1
        const val WINDOW_MILLIS = 10 * 60 * 1_000L
    }
}

/** Shows the planned reminder and plans the next one. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = Kind.entries.find { it.name == intent.getStringExtra(EXTRA_KIND) } ?: return
        planAgainInBackground(context) { showReminder(context, reminderTexts(kind)) }
    }
}

/** Android forgets alarms when it restarts, and the clock may have changed. */
class ReplanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> planAgainInBackground(context) {}
        }
    }
}

/** Android gives a receiver about ten seconds. */
private fun BroadcastReceiver.planAgainInBackground(
    context: Context,
    first: suspend () -> Unit,
) {
    val services = (context.applicationContext as ArtNovaXApplication).services
    val result = goAsync()

    CoroutineScope(Dispatchers.Default).launch {
        try {
            withTimeoutOrNull(8.seconds) {
                first()
                services.reminders.planAgain()
            }
        } finally {
            result.finish()
        }
    }
}

private fun showReminder(
    context: Context,
    texts: ReminderTexts,
) {
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) return

    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, texts.channel, NotificationManager.IMPORTANCE_DEFAULT)
        )
        Notification.Builder(context, CHANNEL)
    } else {
        @Suppress("DEPRECATION")
        Notification.Builder(context)
    }
    val open = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )
    manager.notify(
        0,
        builder
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.burgundy))
            // Android shows the name of the app above it.
            .setContentTitle(texts.text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build(),
    )
}

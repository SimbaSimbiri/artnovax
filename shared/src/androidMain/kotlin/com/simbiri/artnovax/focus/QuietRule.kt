package com.simbiri.artnovax.focus

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.service.notification.Condition
import android.service.notification.ZenPolicy
import androidx.annotation.RequiresApi

/**
 * The rule of this app for "Do Not Disturb". It works beside the settings of
 * the user and never changes them. Calls and alarms always come through.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class QuietRule(
    private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    val isAllowed: Boolean get() = manager.isNotificationPolicyAccessGranted

    fun start() = attempt {
        val id = manager.automaticZenRules.keys.firstOrNull() ?: manager.addAutomaticZenRule(newRule())
        manager.setAutomaticZenRuleState(id, condition(Condition.STATE_TRUE))
    }

    fun stop() = attempt {
        manager.automaticZenRules.keys.forEach { manager.setAutomaticZenRuleState(it, condition(Condition.STATE_FALSE)) }
    }

    private fun newRule() = AutomaticZenRule(
        NAME,
        null,
        // Android wants a screen that belongs to the rule.
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.component,
        CONDITION,
        ZenPolicy.Builder()
            .disallowAllSounds()
            .allowAlarms(true)
            .allowMedia(true)
            .allowCalls(ZenPolicy.PEOPLE_TYPE_ANYONE)
            .allowRepeatCallers(true)
            .build(),
        NotificationManager.INTERRUPTION_FILTER_PRIORITY,
        true,
    )

    private fun condition(
        state: Int,
    ) = Condition(CONDITION, NAME, state)

    /** The user can take the permission away at any time. */
    private fun attempt(
        action: () -> Unit,
    ) {
        if (!isAllowed) return
        try {
            action()
        } catch (_: SecurityException) {
            // Taken away just now.
        } catch (_: IllegalArgumentException) {
            // Some devices do not support rules of apps.
        }
    }

    private companion object {
        const val NAME = "ArtNovaX"
        val CONDITION: Uri = Uri.parse("condition://com.simbiri.artnovax/session")
    }
}

/**
 * Ends the silence when the app crashes during a session. If Android stopped
 * the app in another way, the silence ends when the app starts again.
 */
fun preventForgottenSilence(
    context: Context,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    val rule = QuietRule(context)
    rule.stop()

    val handler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        try {
            rule.stop()
        } finally {
            handler?.uncaughtException(thread, error)
        }
    }
}

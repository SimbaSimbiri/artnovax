package com.simbiri.artnovax

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.SessionStore
import com.simbiri.artnovax.catalog.CatalogRepository
import com.simbiri.artnovax.editor.EditorRepository
import com.simbiri.artnovax.focus.FocusRepository
import com.simbiri.artnovax.help.HelpLineRepository
import com.simbiri.artnovax.home.SuggestionRepository
import com.simbiri.artnovax.journey.JourneyRepository
import com.simbiri.artnovax.media.MediaRepository
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.player.RunRepository
import com.simbiri.artnovax.privacy.PrivacyRepository
import com.simbiri.artnovax.reminders.ReminderRepository
import com.simbiri.artnovax.reminders.ReminderScheduler
import com.simbiri.artnovax.reports.ReportRepository
import com.simbiri.artnovax.storage.Vault
import com.simbiri.artnovax.team.TeamRepository
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Where the app keeps files, and what encrypts the private ones. */
class Storage(
    val folder: String,
    val vault: Vault,
)

/**
 * Everything that lives as long as the app. Each platform creates it once,
 * outside of any screen. Without [storage] nothing survives closing the app.
 */
class AppServices(
    engine: HttpClientEngine,
    sessionStore: SessionStore,
    storage: Storage?,
    reminderScheduler: ReminderScheduler,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val client = ApiClient(engine)

    val accounts = AccountRepository(client, sessionStore, scope)
    val catalog = CatalogRepository(client, storage?.folder)
    val media = MediaRepository(client, accounts, storage?.folder)
    val editor = EditorRepository(client, accounts, media)
    val reports = ReportRepository(client, accounts)
    val team = TeamRepository(client, accounts)
    val focus = FocusRepository(storage?.folder, scope)
    val helpLines = HelpLineRepository(client, storage?.folder)
    val runs = RunRepository(client, accounts, storage, scope)
    val journey = JourneyRepository(client, accounts, runs)
    val suggestions = SuggestionRepository(client, accounts)
    val privacy = PrivacyRepository(client, accounts, runs)
    val reminders = ReminderRepository(client, accounts, runs, reminderScheduler, scope)

    init {
        // Files of sessions that are gone would otherwise fill the device.
        scope.launch { media.clean(catalog.usedMedia() + runs.usedMedia()) }
    }
}

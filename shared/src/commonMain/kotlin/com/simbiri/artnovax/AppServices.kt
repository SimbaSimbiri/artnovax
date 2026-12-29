package com.simbiri.artnovax

import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.SessionStore
import com.simbiri.artnovax.catalog.CatalogRepository
import com.simbiri.artnovax.network.ApiClient
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Everything that lives as long as the app. Each platform creates it once,
 * outside of any screen.
 */
class AppServices(
    engine: HttpClientEngine,
    sessionStore: SessionStore,
    /** Where content for offline use is kept, or null to keep nothing. */
    dataFolder: String?,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val client = ApiClient(engine)

    val accounts = AccountRepository(client, sessionStore, scope)
    val catalog = CatalogRepository(client, dataFolder)
}

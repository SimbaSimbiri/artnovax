package com.simbiri.artnovax

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.lifecycle.viewmodel.compose.viewModel
import com.simbiri.artnovax.drawingtest.DrawingTestScreen
import com.simbiri.artnovax.account.Account
import com.simbiri.artnovax.account.AccountState
import com.simbiri.artnovax.account.ui.ProfileScreen
import com.simbiri.artnovax.account.ui.accountScreens
import com.simbiri.artnovax.account.ui.follow
import com.simbiri.artnovax.catalog.CatalogRepository
import com.simbiri.artnovax.catalog.ui.SessionDetailsScreen
import com.simbiri.artnovax.catalog.ui.SessionDetailsViewModel
import com.simbiri.artnovax.catalog.ui.SessionListScreen
import com.simbiri.artnovax.catalog.ui.SessionListViewModel
import com.simbiri.artnovax.home.HomeScreen
import com.simbiri.artnovax.navigation.Destination
import com.simbiri.artnovax.navigation.Route
import com.simbiri.artnovax.player.ui.PlayerScreen
import com.simbiri.artnovax.player.ui.PlayerViewModel
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.journey_placeholder
import com.simbiri.artnovax.theme.ArtNovaXTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The whole app.
 */
@Composable
fun App(
    services: AppServices,
) {
    ArtNovaXTheme {
        val navController = rememberNavController()
        val accounts = services.accounts
        val state by accounts.state.collectAsState()
        val scope = rememberCoroutineScope()

        LaunchedEffect(state) { navController.follow(state) }

        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            NavHost(navController, startDestination = Route.Start) {
                composable<Route.Start> {}
                accountScreens(navController, accounts, account = { (state as? AccountState.SignedIn)?.account }) {
                    (state as? AccountState.SignedOut)?.isExpired == true
                }
                composable<Route.Main> {
                    MainAreas(
                        account = (state as? AccountState.SignedIn)?.account,
                        onConfirmEmail = { navController.navigate(Route.ConfirmEmail) },
                        onLogOut = { scope.launch { accounts.logOut() } },
                        catalog = services.catalog,
                        onOpenSession = { navController.navigate(Route.SessionDetails(it)) },
                        onOpenDrawingTest = { navController.navigate(Route.DrawingTest) },
                    )
                }
                composable<Route.SessionDetails> { entry ->
                    val id = entry.toRoute<Route.SessionDetails>().id
                    SessionDetailsScreen(
                        model = viewModel { SessionDetailsViewModel(services.catalog, services.runs, id) },
                        onStart = { navController.navigate(Route.Player(id)) },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<Route.Player> { entry ->
                    val id = entry.toRoute<Route.Player>().sessionId
                    PlayerScreen(
                        model = viewModel { PlayerViewModel(services.runs, services.catalog, id) },
                        onClose = { navController.popBackStack() },
                    )
                }
                composable<Route.DrawingTest> {
                    DrawingTestScreen(onClose = { navController.popBackStack() })
                }
            }
        }
    }
}

/**
 * Shows a navigation bar on phones and a rail on tablets and desktop windows.
 */
@Composable
private fun MainAreas(
    account: Account?,
    onConfirmEmail: () -> Unit,
    onLogOut: () -> Unit,
    catalog: CatalogRepository,
    onOpenSession: (id: String) -> Unit,
    onOpenDrawingTest: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            Destination.entries.forEach { destination ->
                item(
                    selected = backStackEntry?.destination?.hasRoute(destination.route::class) == true,
                    onClick = {
                        navController.navigate(destination.route) {
                            // Each area keeps its place, and back leads to Home.
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(destination.icon, contentDescription = null) },
                    label = { Text(stringResource(destination.label)) },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        NavHost(navController, startDestination = Route.Home) {
            composable<Route.Home> { HomeScreen() }
            composable<Route.Sessions> {
                SessionListScreen(
                    model = viewModel { SessionListViewModel(catalog) },
                    onOpen = { onOpenSession(it.id) },
                    footer = { TextButton(onClick = onOpenDrawingTest) { Text("Drawing test") } },
                )
            }
            composable<Route.Journey> { Placeholder(Res.string.journey_placeholder) }
            composable<Route.Profile> { account?.let { ProfileScreen(it, onConfirmEmail, onLogOut) } }
        }
    }
}

/** Stands in for areas that later milestones build. */
@Composable
private fun Placeholder(
    text: StringResource,
) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(text),
            modifier = Modifier.padding(24.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

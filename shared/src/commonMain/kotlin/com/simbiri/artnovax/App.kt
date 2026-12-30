package com.simbiri.artnovax

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.simbiri.artnovax.account.AccountState
import com.simbiri.artnovax.account.ui.ProfileScreen
import com.simbiri.artnovax.account.ui.SecurityScreen
import com.simbiri.artnovax.account.ui.SecurityViewModel
import com.simbiri.artnovax.account.ui.accountScreens
import com.simbiri.artnovax.account.ui.follow
import com.simbiri.artnovax.catalog.ui.SessionDetailsScreen
import com.simbiri.artnovax.catalog.ui.SessionDetailsViewModel
import com.simbiri.artnovax.catalog.ui.SessionListScreen
import com.simbiri.artnovax.catalog.ui.SessionListViewModel
import com.simbiri.artnovax.editor.EditorRights
import com.simbiri.artnovax.editor.ui.editorScreens
import com.simbiri.artnovax.help.HelpScreen
import com.simbiri.artnovax.help.HelpViewModel
import com.simbiri.artnovax.home.HomeScreen
import com.simbiri.artnovax.home.HomeViewModel
import com.simbiri.artnovax.journey.ui.JourneyScreen
import com.simbiri.artnovax.journey.ui.JourneyViewModel
import com.simbiri.artnovax.journey.ui.PastRunScreen
import com.simbiri.artnovax.journey.ui.PastRunViewModel
import com.simbiri.artnovax.media.LocalMedia
import com.simbiri.artnovax.navigation.Destination
import com.simbiri.artnovax.navigation.Route
import com.simbiri.artnovax.player.ui.PlayerScreen
import com.simbiri.artnovax.player.ui.PlayerViewModel
import com.simbiri.artnovax.privacy.DeleteAccountScreen
import com.simbiri.artnovax.privacy.DeleteAccountViewModel
import com.simbiri.artnovax.privacy.PrivacyScreen
import com.simbiri.artnovax.privacy.PrivacyViewModel
import com.simbiri.artnovax.reminders.ReminderScreen
import com.simbiri.artnovax.reminders.ReminderSettings
import com.simbiri.artnovax.reminders.ReminderViewModel
import com.simbiri.artnovax.reports.ReportInboxScreen
import com.simbiri.artnovax.reports.ReportInboxViewModel
import com.simbiri.artnovax.reports.SendReportScreen
import com.simbiri.artnovax.reports.SendReportViewModel
import com.simbiri.artnovax.team.canInvite
import com.simbiri.artnovax.team.ui.TeamScreen
import com.simbiri.artnovax.team.ui.TeamViewModel
import com.simbiri.artnovax.theme.ArtNovaXTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The whole app.
 */
@Composable
fun App(
    services: AppServices,
) {
    ArtNovaXTheme {
        CompositionLocalProvider(LocalMedia provides services.media) { Screens(services) }
    }
}

@Composable
private fun Screens(
    services: AppServices,
) {
    val navController = rememberNavController()
    val state by services.accounts.state.collectAsState()
    val scope = rememberCoroutineScope()

    val openHelp = { navController.navigate(Route.Help) { launchSingleTop = true } }

    // Nothing takes the help lines away. The app catches up afterwards.
    val isHelpOpen = navController.currentBackStackEntryAsState().value?.destination?.hasRoute<Route.Help>() == true
    LaunchedEffect(state, isHelpOpen) { if (!isHelpOpen) navController.follow(state) }

    WithMainNavigation(navController) {
        NavHost(navController, startDestination = Route.Start, modifier = Modifier.fillMaxSize()) {
            composable<Route.Start> {}
            accountScreens(
                navController = navController,
                accounts = services.accounts,
                account = { (state as? AccountState.SignedIn)?.account },
                signedOutReason = {
                    (state as? AccountState.SignedOut)?.reason ?: AccountState.SignedOut.Reason.NONE
                },
                onOpenHelp = openHelp,
            )
            composable<Route.Help> {
                HelpScreen(
                    model = viewModel { HelpViewModel(services.helpLines) },
                    onBack = { navController.popBackStack() },
                )
            }
            mainAreas(navController, services, openHelp)
            composable<Route.Profile> {
                (state as? AccountState.SignedIn)?.let {
                    ProfileScreen(
                        account = it.account,
                        onOpenHelp = openHelp,
                        onOpenEditor = if (EditorRights(it.account).canCreate) {
                            { navController.navigate(Route.Editor) }
                        } else {
                            null
                        },
                        onOpenTeam = if (it.account.canInvite) {
                            { navController.navigate(Route.Team) }
                        } else {
                            null
                        },
                        onConfirmEmail = { navController.navigate(Route.ConfirmEmail) },
                        onOpenReminders = { navController.navigate(Route.Reminders) },
                        onOpenSecurity = { navController.navigate(Route.Security) },
                        onOpenPrivacy = { navController.navigate(Route.Privacy) },
                        onLogOut = { scope.launch { services.accounts.logOut() } },
                    )
                }
            }
            sessionScreens(navController, services, openHelp)
            composable<Route.Reports> {
                val account = (state as? AccountState.SignedIn)?.account ?: return@composable
                ReportInboxScreen(
                    model = viewModel { ReportInboxViewModel(services.reports, EditorRights(account).canReview) },
                    onOpenSession = { navController.navigate(Route.EditorSession(it)) },
                    onBack = { navController.popBackStack() },
                )
            }
            editorScreens(navController, services.editor, services.media) { (state as? AccountState.SignedIn)?.account }
            settingsScreens(navController, services)
        }
    }
}

private fun NavGraphBuilder.mainAreas(
    navController: NavHostController,
    services: AppServices,
    onOpenHelp: () -> Unit,
) {
    composable<Route.Home> {
        HomeScreen(
            model = viewModel {
                HomeViewModel(services.suggestions, services.catalog, services.accounts, services.runs)
            },
            onContinue = { navController.navigate(Route.Player(it.session.id)) },
            onOpenSession = { navController.navigate(Route.SessionDetails(it)) },
            onOpenHelp = onOpenHelp,
            onOpenSessions = { navController.openArea(Route.Sessions) },
        )
    }
    composable<Route.Sessions> {
        SessionListScreen(
            model = viewModel { SessionListViewModel(services.catalog) },
            onOpen = { navController.navigate(Route.SessionDetails(it.id)) },
        )
    }
    composable<Route.Journey> {
        JourneyScreen(
            model = viewModel { JourneyViewModel(services.journey) },
            onOpen = { navController.navigate(Route.PastRun(it.id)) },
        )
    }
}

private fun NavGraphBuilder.sessionScreens(
    navController: NavHostController,
    services: AppServices,
    onOpenHelp: () -> Unit,
) {
    composable<Route.SessionDetails> { entry ->
        val id = entry.toRoute<Route.SessionDetails>().id
        SessionDetailsScreen(
            model = viewModel { SessionDetailsViewModel(services.catalog, services.runs, id) },
            onStart = { navController.navigate(Route.Player(id)) },
            onReport = { navController.navigate(Route.SendReport(id)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.SendReport> { entry ->
        val id = entry.toRoute<Route.SendReport>().sessionId
        SendReportScreen(
            model = viewModel { SendReportViewModel(services.reports, id) },
            onOpenHelp = onOpenHelp,
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.Player> { entry ->
        val id = entry.toRoute<Route.Player>().sessionId
        PlayerScreen(
            model = viewModel { PlayerViewModel(services.runs, services.catalog, id) },
            focus = services.focus,
            onOpenHelp = onOpenHelp,
            onClose = { navController.popBackStack() },
        )
    }
    composable<Route.PastRun> { entry ->
        val id = entry.toRoute<Route.PastRun>().id
        PastRunScreen(
            model = viewModel { PastRunViewModel(services.journey, services.runs, id) },
            onBack = { navController.popBackStack() },
        )
    }
}

private fun NavGraphBuilder.settingsScreens(
    navController: NavHostController,
    services: AppServices,
) {
    composable<Route.Privacy> {
        PrivacyScreen(
            model = viewModel { PrivacyViewModel(services.privacy) },
            onDeleteAccount = { navController.navigate(Route.DeleteAccount) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.Security> {
        SecurityScreen(
            model = viewModel { SecurityViewModel(services.accounts) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.Team> {
        TeamScreen(
            model = viewModel { TeamViewModel(services.team) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.Reminders> {
        val model = viewModel { ReminderViewModel(services.reminders) }
        val saved by model.saved.collectAsState()
        val next by model.next.collectAsState()
        ReminderScreen(
            settings = saved?.settings ?: ReminderSettings(),
            next = next,
            onChange = model::change,
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.DeleteAccount> {
        DeleteAccountScreen(
            model = viewModel { DeleteAccountViewModel(services.privacy) },
            onBack = { navController.popBackStack() },
        )
    }
}

/**
 * Shows a navigation bar on phones and a rail on tablets and desktop windows,
 * but only in the main areas. Everything else gets the whole window.
 */
@Composable
private fun WithMainNavigation(
    navController: NavHostController,
    content: @Composable () -> Unit,
) {
    val current = navController.currentBackStackEntryAsState().value?.destination
    val isMainArea = Destination.entries.any { current?.hasRoute(it.route::class) == true }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            Destination.entries.forEach { destination ->
                item(
                    selected = current?.hasRoute(destination.route::class) == true,
                    onClick = { navController.openArea(destination.route) },
                    icon = { Icon(destination.icon, contentDescription = null) },
                    label = { Text(stringResource(destination.label)) },
                )
            }
        },
        layoutType = if (isMainArea) {
            NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
        } else {
            NavigationSuiteType.None
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        content = content,
    )
}

/** Each area keeps its place, and back leads to Home. */
private fun NavHostController.openArea(
    area: Route,
) = navigate(area) {
    popUpTo<Route.Home> { saveState = true }
    launchSingleTop = true
    restoreState = true
}

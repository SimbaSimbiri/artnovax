package com.simbiri.artnovax

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.simbiri.artnovax.drawingtest.ComparisonCanvas
import com.simbiri.artnovax.drawingtest.DrawingTestScreen
import com.simbiri.artnovax.home.HomeScreen
import com.simbiri.artnovax.navigation.Destination
import com.simbiri.artnovax.navigation.Route
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.journey_placeholder
import com.simbiri.artnovax.resources.profile_placeholder
import com.simbiri.artnovax.resources.sessions_placeholder
import com.simbiri.artnovax.theme.ArtNovaXTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The whole app. [comparisonCanvas] is only used by the drawing test.
 */
@Composable
fun App(
    comparisonCanvas: ComparisonCanvas? = null,
) {
    ArtNovaXTheme {
        val navController = rememberNavController()

        Surface(color = MaterialTheme.colorScheme.background) {
            NavHost(navController, startDestination = Route.Main) {
                composable<Route.Main> { MainAreas(onOpenDrawingTest = { navController.navigate(Route.DrawingTest) }) }
                composable<Route.DrawingTest> {
                    DrawingTestScreen(comparisonCanvas, onClose = { navController.popBackStack() })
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
                Placeholder(Res.string.sessions_placeholder) {
                    OutlinedButton(onClick = onOpenDrawingTest) { Text("Drawing test") }
                }
            }
            composable<Route.Journey> { Placeholder(Res.string.journey_placeholder) }
            composable<Route.Profile> { Placeholder(Res.string.profile_placeholder) }
        }
    }
}

/** Stands in for areas that later milestones build. */
@Composable
private fun Placeholder(
    text: StringResource,
    action: @Composable () -> Unit = {},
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
        action()
    }
}

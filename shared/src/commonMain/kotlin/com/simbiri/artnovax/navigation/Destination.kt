package com.simbiri.artnovax.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.destination_home
import com.simbiri.artnovax.resources.destination_journey
import com.simbiri.artnovax.resources.destination_profile
import com.simbiri.artnovax.resources.destination_sessions
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource

/** Routes of the main areas. */
sealed interface Route {
    @Serializable
    data object Home : Route

    @Serializable
    data object Sessions : Route

    @Serializable
    data object Journey : Route

    @Serializable
    data object Profile : Route
}

/** The areas shown in the navigation bar or rail, in order. */
enum class Destination(
    val route: Route,
    val label: StringResource,
    val icon: ImageVector,
) {
    HOME(Route.Home, Res.string.destination_home, Icons.Outlined.Home),
    SESSIONS(Route.Sessions, Res.string.destination_sessions, Icons.Outlined.Create),
    JOURNEY(Route.Journey, Res.string.destination_journey, Icons.Outlined.DateRange),
    PROFILE(Route.Profile, Res.string.destination_profile, Icons.Outlined.Person),
}

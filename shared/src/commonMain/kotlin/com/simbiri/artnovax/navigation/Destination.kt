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

/** Places in the app. */
sealed interface Route {
    /** Empty, until the app knows whether the user is signed in. */
    @Serializable
    data object Start : Route

    @Serializable
    data object Welcome : Route

    @Serializable
    data object SignUp : Route

    @Serializable
    data class LogIn(val emailAddress: String = "") : Route

    @Serializable
    data class ResetPassword(val emailAddress: String = "") : Route

    @Serializable
    data object ConfirmEmail : Route

    /** Open to everyone, also without an account. */
    @Serializable
    data object Help : Route

    @Serializable
    data class SessionDetails(val id: String) : Route

    @Serializable
    data class Player(val sessionId: String) : Route

    @Serializable
    data class PastRun(val id: String) : Route

    /** Sessions that the user creates or reviews. */
    @Serializable
    data object Editor : Route

    @Serializable
    data class EditorSession(val id: String) : Route

    /** A new session when [id] is null. */
    @Serializable
    data class EditorInfo(val id: String? = null) : Route

    /** A new step when [stepId] is null. */
    @Serializable
    data class EditorStep(val sessionId: String, val stepId: String? = null) : Route

    /** Inviting staff. */
    @Serializable
    data object Team : Route

    /** For the cover when [stepId] is null. */
    @Serializable
    data class EditorMedia(
        val sessionId: String,
        val stepId: String?,
        val isPicture: Boolean,
        val isOutline: Boolean = false,
    ) : Route

    @Serializable
    data class SendReport(val sessionId: String) : Route

    /** What users reported, for authors and reviewers. */
    @Serializable
    data object Reports : Route

    @Serializable
    data object Security : Route

    @Serializable
    data object Privacy : Route

    @Serializable
    data object Reminders : Route

    @Serializable
    data object DeleteAccount : Route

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

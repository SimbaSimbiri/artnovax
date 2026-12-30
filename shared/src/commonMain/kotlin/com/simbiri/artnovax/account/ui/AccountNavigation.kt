package com.simbiri.artnovax.account.ui

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.simbiri.artnovax.account.Account
import com.simbiri.artnovax.account.AccountRepository
import com.simbiri.artnovax.account.AccountState
import com.simbiri.artnovax.navigation.Route

/** The screens for getting in, and for confirming an email address. */
fun NavGraphBuilder.accountScreens(
    navController: NavHostController,
    accounts: AccountRepository,
    account: () -> Account?,
    signedOutReason: () -> AccountState.SignedOut.Reason,
    onOpenHelp: () -> Unit,
) {
    // Replaces the form, which has done its part.
    val logInInstead = { emailAddress: String ->
        navController.navigate(Route.LogIn(emailAddress)) { popUpTo<Route.Welcome>() }
    }

    composable<Route.Welcome> {
        WelcomeScreen(
            reason = signedOutReason(),
            onSignUp = { navController.navigate(Route.SignUp) },
            onLogIn = { navController.navigate(Route.LogIn()) },
            onOpenHelp = onOpenHelp,
        )
    }
    composable<Route.SignUp> {
        SignUpScreen(viewModel { SignUpViewModel(accounts) }, logInInstead, onBack = { navController.popBackStack() })
    }
    composable<Route.LogIn> { entry ->
        val route = entry.toRoute<Route.LogIn>()
        LogInScreen(
            model = viewModel { LogInViewModel(accounts, route.emailAddress) },
            onForgotPassword = { navController.navigate(Route.ResetPassword(it)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.ResetPassword> { entry ->
        val route = entry.toRoute<Route.ResetPassword>()
        ResetPasswordScreen(
            model = viewModel { ResetPasswordViewModel(accounts, route.emailAddress) },
            onNeedsLogIn = logInInstead,
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.ConfirmEmail> {
        ConfirmEmailScreen(
            model = viewModel { ConfirmEmailViewModel(accounts) },
            emailAddress = account()?.emailAddress.orEmpty(),
            isVerified = account()?.isEmailVerified == true,
            onDone = {
                // Opened from the profile, or right after logging in.
                if (!navController.popBackStack<Route.Profile>(inclusive = false)) navController.replaceAll(Route.Home)
            },
        )
    }
}

/**
 * Brings the user in or out when the account changes. Does nothing when the
 * right part of the app is already open, for example after turning the screen.
 */
internal fun NavHostController.follow(
    state: AccountState,
) {
    val isOutside = currentDestination.isOutside()

    when (state) {
        AccountState.Unknown -> Unit
        is AccountState.SignedOut ->
            if (!isOutside || currentDestination?.hasRoute<Route.Start>() == true) replaceAll(Route.Welcome)
        is AccountState.SignedIn ->
            if (isOutside) {
                val mustConfirm = state.isFresh && state.account.isEmailVerified == false
                replaceAll(if (mustConfirm) Route.ConfirmEmail else Route.Home)
            }
    }
}

private fun NavDestination?.isOutside(): Boolean =
    this == null || hasRoute<Route.Start>() || hasRoute<Route.Welcome>() || hasRoute<Route.SignUp>() ||
        hasRoute<Route.LogIn>() || hasRoute<Route.ResetPassword>()

private fun NavHostController.replaceAll(
    route: Route,
) = navigate(route) {
    popUpTo(graph.id) { inclusive = true }
    launchSingleTop = true
}

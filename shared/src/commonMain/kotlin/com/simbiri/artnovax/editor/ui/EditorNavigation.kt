package com.simbiri.artnovax.editor.ui

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.simbiri.artnovax.account.Account
import com.simbiri.artnovax.editor.EditorRepository
import com.simbiri.artnovax.editor.EditorRights
import com.simbiri.artnovax.navigation.Route

/** The screens for those who create and review sessions. */
fun NavGraphBuilder.editorScreens(
    navController: NavHostController,
    repository: EditorRepository,
    account: () -> Account?,
) {
    composable<Route.Editor> {
        val rights = EditorRights(account() ?: return@composable)
        EditorListScreen(
            model = viewModel { EditorListViewModel(repository, rights) },
            onOpen = { navController.navigate(Route.EditorSession(it.id)) },
            onCreate = { navController.navigate(Route.EditorInfo()) },
            onOpenReports = { navController.navigate(Route.Reports) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.EditorSession> { entry ->
        val id = entry.toRoute<Route.EditorSession>().id
        val rights = EditorRights(account() ?: return@composable)
        EditorSessionScreen(
            model = viewModel { EditorSessionViewModel(repository, rights, id) },
            onEditInfo = { navController.navigate(Route.EditorInfo(id)) },
            onAddStep = { navController.navigate(Route.EditorStep(id)) },
            onEditStep = { navController.navigate(Route.EditorStep(id, it.id)) },
            onRevised = { navController.openInstead(it) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.EditorInfo> { entry ->
        val id = entry.toRoute<Route.EditorInfo>().id
        SessionInfoScreen(
            model = viewModel { SessionInfoViewModel(repository, id) },
            isNew = id == null,
            onSaved = { createdId ->
                if (createdId == null) navController.popBackStack() else navController.openInstead(createdId)
            },
            onBack = { navController.popBackStack() },
        )
    }
    composable<Route.EditorStep> { entry ->
        val route = entry.toRoute<Route.EditorStep>()
        StepScreen(
            model = viewModel { StepViewModel(repository, route.sessionId, route.stepId) },
            isNew = route.stepId == null,
            onSaved = { navController.popBackStack() },
            onBack = { navController.popBackStack() },
        )
    }
}

/** Back then leads to the list. */
private fun NavHostController.openInstead(
    sessionId: String,
) = navigate(Route.EditorSession(sessionId)) { popUpTo<Route.Editor>() }

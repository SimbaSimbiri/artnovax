package com.simbiri.artnovax.team.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.account.ui.EmailField
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.account.ui.FormScreen
import com.simbiri.artnovax.account.ui.FormText
import com.simbiri.artnovax.account.ui.SubmitButton
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.NothingToShow
import com.simbiri.artnovax.catalog.ui.SavedCopyNote
import com.simbiri.artnovax.common.Question
import com.simbiri.artnovax.resources.*
import com.simbiri.artnovax.team.Invitation
import com.simbiri.artnovax.team.TeamRole
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Composable
fun TeamScreen(
    model: TeamViewModel,
    onBack: () -> Unit,
) {
    LaunchedEffect(model) { model.load() }

    FormScreen(stringResource(Res.string.team), onBack) {
        FormText(stringResource(Res.string.team_text))
        EmailField(
            state = model.emailAddress,
            mistake = if (model.showsMistakes && !model.isEmailValid) stringResource(Res.string.mistake_email) else null,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TeamRole.entries.forEach { role ->
                FilterChip(
                    selected = model.role == role,
                    onClick = { model.role = role },
                    label = { Text(stringResource(role.label)) },
                )
            }
        }
        if (model.role.isAdministrator) FormMessage(Res.string.team_administrator_note, isError = false)
        FormMessage(model.error)
        model.invited?.let {
            Text(
                text = stringResource(Res.string.team_invited, it),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.primary,
            )
        }
        SubmitButton(Res.string.team_invite, model.isBusy, onClick = model::invite)

        Text(
            text = stringResource(Res.string.team_open_invitations),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        val invitations = model.invitations
        when {
            invitations == null -> NothingToShow(model.loading, onRetry = model::load)
            invitations.isEmpty() && model.loading == Loading.DONE -> FormText(stringResource(Res.string.team_none))
            else -> SavedCopyNote(model.loading, onRetry = model::load)
        }
        invitations.orEmpty().forEach { InvitationRow(it, onWithdraw = { model.withdraw(it) }) }
    }
}

@Composable
private fun InvitationRow(
    invitation: Invitation,
    onWithdraw: () -> Unit,
) {
    var isAsking by remember { mutableStateOf(false) }
    val days = invitation.daysLeft(Clock.System.now())

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
            Text(invitation.emailAddress, style = MaterialTheme.typography.titleMedium)
            Text(
                text = listOfNotNull(
                    invitation.role?.let { stringResource(it.label) },
                    pluralStringResource(Res.plurals.team_days_left, days, days),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { isAsking = true }) { Text(stringResource(Res.string.team_withdraw)) }
        }
    }
    if (isAsking) {
        Question(
            title = stringResource(Res.string.team_withdraw_question),
            text = Res.string.team_withdraw_text,
            confirm = Res.string.team_withdraw,
            onConfirm = onWithdraw,
            onClose = { isAsking = false },
        )
    }
}

private val TeamRole.label: StringResource
    get() = when (this) {
        TeamRole.PSYCHOLOGIST -> Res.string.role_psychologist
        TeamRole.POST_MODERATOR -> Res.string.role_post_moderator
        TeamRole.EVENTS_MODERATOR -> Res.string.role_events_moderator
        TeamRole.ADMIN_EXEC -> Res.string.role_administrator
        TeamRole.DEV -> Res.string.role_developer
    }

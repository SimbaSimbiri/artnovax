package com.simbiri.artnovax.team.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.account.AccountRules
import com.simbiri.artnovax.account.ui.FormViewModel
import com.simbiri.artnovax.account.ui.string
import com.simbiri.artnovax.account.ui.trimmed
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.toLoading
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.network.isNotFound
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.team_has_account
import com.simbiri.artnovax.team.Invitation
import com.simbiri.artnovax.team.TeamRepository
import com.simbiri.artnovax.team.TeamRole
import kotlinx.coroutines.launch

class TeamViewModel(
    private val repository: TeamRepository,
) : FormViewModel() {
    val emailAddress = TextFieldState()
    var role by mutableStateOf(TeamRole.PSYCHOLOGIST)

    /** Null until they were loaded for the first time. */
    var invitations by mutableStateOf<List<Invitation>?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set

    /** Who was just invited. */
    var invited by mutableStateOf<String?>(null)
        private set

    val isEmailValid get() = AccountRules.isEmailAddress(emailAddress.string)

    fun load() {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING
        viewModelScope.launch { reload() }
    }

    fun invite() {
        invited = null
        send(isEmailValid) {
            val address = emailAddress.trimmed
            val isInvited = repository.invite(address, role).isSuccessOrShown {
                if (it.code == "CONFLICT") Res.string.team_has_account else null
            }
            if (isInvited) {
                invited = address
                emailAddress.clearText()
                reload()
            }
        }
    }

    fun withdraw(invitation: Invitation) {
        invited = null
        send {
            val result = repository.withdraw(invitation.id)
            // Used or withdrawn by someone else in the meantime.
            if (result.isNotFound() || result.isSuccessOrShown()) reload()
        }
    }

    private suspend fun reload() {
        val result = repository.loadInvitations()
        if (result is ApiResult.Success) invitations = result.data
        loading = result.toLoading()
    }
}

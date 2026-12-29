package com.simbiri.artnovax.privacy

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.account.ui.FormViewModel
import com.simbiri.artnovax.account.ui.string
import com.simbiri.artnovax.catalog.Caution
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.toLoading
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.error_password
import kotlinx.coroutines.launch

class PrivacyViewModel(
    private val privacy: PrivacyRepository,
) : ViewModel() {
    /** Null until the server has told. */
    var choices by mutableStateOf<PrivacyChoices?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set

    /** The last change did not reach the server and was taken back. */
    var hasUnsavedChange by mutableStateOf(false)
        private set
    private var isSaving = false

    /** What the server knows. */
    private var saved: PrivacyChoices? = null

    var download by mutableStateOf<Loading?>(null)
        private set

    init {
        load()
    }

    fun load() {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING
        viewModelScope.launch {
            val result = privacy.load()
            if (result is ApiResult.Success) {
                choices = result.data
                saved = result.data
            }
            loading = result.toLoading()
        }
    }

    fun setPersonalized(isAllowed: Boolean) = change { copy(isPersonalized = isAllowed) }

    fun toggleAvoided(caution: Caution) = change {
        copy(avoided = if (caution.name in avoided) avoided - caution.name else avoided + caution.name)
    }

    /** Shows the change at once. Changes made while saving are saved next. */
    private fun change(
        change: PrivacyChoices.() -> PrivacyChoices,
    ) {
        choices = choices?.change()
        hasUnsavedChange = false
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            saveChanges()
            isSaving = false
        }
    }

    private suspend fun saveChanges() {
        while (choices != saved) {
            val wanted = choices ?: return
            val before = saved ?: return
            val result = when {
                wanted.isPersonalized != before.isPersonalized -> privacy.setPersonalized(wanted.isPersonalized)
                else -> ApiResult.Success(Unit)
            }.let { if (it is ApiResult.Success && wanted.avoided != before.avoided) privacy.setAvoided(wanted.avoided) else it }

            if (result is ApiResult.Failure) {
                // Shows what is really the case.
                choices = before
                hasUnsavedChange = true
                return
            }
            saved = wanted
        }
    }

    fun download(
        onReady: (String) -> Unit,
    ) {
        if (download == Loading.RUNNING) return
        download = Loading.RUNNING
        viewModelScope.launch {
            val result = privacy.export()
            download = if (result is ApiResult.Success) null else result.toLoading()
            if (result is ApiResult.Success) onReady(result.data)
        }
    }

    fun onSaved(isSaved: Boolean) {
        download = if (isSaved) Loading.DONE else Loading.FAILED
    }
}

class DeleteAccountViewModel(
    private val privacy: PrivacyRepository,
) : FormViewModel() {
    val password = TextFieldState()
    var plan by mutableStateOf<DeletionPlan?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set

    init {
        load()
    }

    fun load() {
        if (loading == Loading.RUNNING) return
        loading = Loading.RUNNING
        viewModelScope.launch {
            val result = privacy.deletionPlan()
            if (result is ApiResult.Success) plan = result.data
            loading = result.toLoading()
        }
    }

    /** The app returns to the start by itself afterwards. */
    fun delete() = send(isValid = password.text.isNotEmpty()) {
        privacy.deleteAccount(password.string).isSuccessOrShown {
            if (it.code == "CURRENT_PASSWORD_NOT_VERIFIED") Res.string.error_password else null
        }
    }
}

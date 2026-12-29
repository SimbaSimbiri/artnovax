package com.simbiri.artnovax.account.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.error_offline
import com.simbiri.artnovax.resources.error_server
import com.simbiri.artnovax.resources.error_too_many_requests
import com.simbiri.artnovax.resources.error_try_again
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/** A form that sends one request at a time and shows what went wrong. */
abstract class FormViewModel : ViewModel() {
    var isBusy by mutableStateOf(false)
        private set
    var error by mutableStateOf<StringResource?>(null)
        protected set

    /** Mistakes only show after the first try, not while typing. */
    var showsMistakes by mutableStateOf(false)
        protected set

    /** Ignored while another request runs, for example after a double tap. */
    protected fun send(
        isValid: Boolean = true,
        request: suspend () -> Unit,
    ) {
        if (isBusy) return
        error = null
        showsMistakes = !isValid
        if (!isValid) return

        isBusy = true
        viewModelScope.launch {
            try {
                request()
            } finally {
                isBusy = false
            }
        }
    }

    /** Returns true for a success. Otherwise shows the error. */
    protected fun ApiResult<*>.isSuccessOrShown(
        messageFor: (ApiError.Rejected) -> StringResource? = { null },
    ): Boolean {
        error = when (this) {
            is ApiResult.Success -> null
            is ApiResult.Failure -> when (val cause = error) {
                ApiError.Offline -> Res.string.error_offline
                ApiError.TooManyRequests -> Res.string.error_too_many_requests
                ApiError.Server -> Res.string.error_server
                ApiError.Unauthorized -> Res.string.error_try_again
                is ApiError.Rejected -> messageFor(cause) ?: Res.string.error_try_again
            }
        }
        return this is ApiResult.Success
    }
}

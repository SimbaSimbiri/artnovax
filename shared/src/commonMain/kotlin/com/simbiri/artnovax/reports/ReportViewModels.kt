package com.simbiri.artnovax.reports

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.simbiri.artnovax.account.ui.FormViewModel
import com.simbiri.artnovax.account.ui.trimmed
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.toLoading
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.report_already_sent
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SendReportViewModel(
    private val repository: ReportRepository,
    private val sessionId: String,
) : FormViewModel() {
    var reason by mutableStateOf<ReportReason?>(null)
    val details = TextFieldState()

    /** Null until the report was sent. */
    var sent by mutableStateOf<SentReport?>(null)
        private set

    fun submit() {
        val chosen = reason
        send(chosen != null) {
            if (chosen == null) return@send
            val result = repository.send(sessionId, chosen, details.trimmed.ifEmpty { null })
            val isSent = result.isSuccessOrShown {
                if (it.code == "DUPLICATE_RESOURCE") Res.string.report_already_sent else null
            }
            if (isSent && result is ApiResult.Success) sent = result.data
        }
    }
}

class ReportInboxViewModel(
    private val repository: ReportRepository,
    /** Authors only read, so that nobody dismisses complaints about their own work. */
    val canClose: Boolean,
) : FormViewModel() {
    var status by mutableStateOf(ReportStatus.OPEN)
        private set

    /** Null until they were loaded for the chosen [status]. */
    var reports by mutableStateOf<List<Report>?>(null)
        private set
    var loading by mutableStateOf(Loading.DONE)
        private set
    private var job: Job? = null

    fun show(status: ReportStatus) {
        if (this.status == status) return
        this.status = status
        reports = null
        load()
    }

    fun load() {
        job?.cancel()
        loading = Loading.RUNNING
        job = viewModelScope.launch { reload() }
    }

    fun close(
        report: Report,
        decision: ReportStatus,
    ) = send {
        val result = repository.close(report.id, decision)
        // Someone else was faster, or the reporter deleted the account.
        val code = ((result as? ApiResult.Failure)?.error as? ApiError.Rejected)?.code
        if (code == "CONFLICT" || code == "NOT_FOUND" || result.isSuccessOrShown()) load()
    }

    private suspend fun reload() {
        val result = repository.load(status)
        if (result is ApiResult.Success) reports = result.data
        loading = result.toLoading()
    }
}

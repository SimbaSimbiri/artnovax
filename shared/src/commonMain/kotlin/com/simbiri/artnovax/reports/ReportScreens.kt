package com.simbiri.artnovax.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.account.ui.FormScreen
import com.simbiri.artnovax.account.ui.FormText
import com.simbiri.artnovax.account.ui.SubmitButton
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.NothingToShow
import com.simbiri.artnovax.catalog.ui.SavedCopyNote
import com.simbiri.artnovax.common.Question
import com.simbiri.artnovax.journey.ui.dateText
import com.simbiri.artnovax.resources.*
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun SendReportScreen(
    model: SendReportViewModel,
    onOpenHelp: () -> Unit,
    onBack: () -> Unit,
) = FormScreen(stringResource(Res.string.report), onBack) {
    val sent = model.sent

    if (sent != null) {
        FormMessage(Res.string.report_sent, isError = false)
        if (sent.supportSuggested) FormText(stringResource(Res.string.report_support))
        OutlinedButton(onClick = onOpenHelp) { Text(stringResource(Res.string.help)) }
        SubmitButton(Res.string.back, isBusy = false, onClick = onBack)
        return@FormScreen
    }

    FormText(stringResource(Res.string.report_text))
    OutlinedButton(onClick = onOpenHelp) { Text(stringResource(Res.string.help)) }
    Column(Modifier.selectableGroup()) {
        ReportReason.entries.forEach { reason ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(model.reason == reason, role = Role.RadioButton) { model.reason = reason },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(model.reason == reason, onClick = null)
                Text(stringResource(reason.label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    OutlinedTextField(
        state = model.details,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(Res.string.report_details)) },
        supportingText = { Text(stringResource(Res.string.report_details_hint)) },
        inputTransformation = InputTransformation.maxLengthTrim(ReportRepository.MAX_DETAILS_LENGTH),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 8),
    )
    if (model.showsMistakes && model.reason == null) FormMessage(Res.string.report_needs_reason)
    FormMessage(model.error)
    SubmitButton(Res.string.report_send, model.isBusy, onClick = model::submit)
}

@Composable
fun ReportInboxScreen(
    model: ReportInboxViewModel,
    onOpenSession: (sessionId: String) -> Unit,
    onBack: () -> Unit,
) {
    // Also when coming back from a session.
    LaunchedEffect(model) { model.load() }

    FormScreen(stringResource(Res.string.reports), onBack) {
        FormText(stringResource(if (model.canClose) Res.string.reports_text else Res.string.reports_text_author))
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportStatus.entries.forEach { status ->
                FilterChip(
                    selected = model.status == status,
                    onClick = { model.show(status) },
                    label = { Text(stringResource(status.label)) },
                )
            }
        }
        FormMessage(model.error)
        val reports = model.reports
        when {
            reports == null -> NothingToShow(model.loading, onRetry = model::load)
            reports.isEmpty() && model.loading == Loading.DONE -> FormText(stringResource(Res.string.reports_none))
            else -> SavedCopyNote(model.loading, onRetry = model::load)
        }
        reports.orEmpty().forEach { report ->
            ReportCard(
                report = report,
                canClose = model.canClose && model.status == ReportStatus.OPEN && !model.isBusy,
                onOpenSession = { onOpenSession(report.therapySessionId) },
                onClose = { model.close(report, it) },
            )
        }
    }
}

@Composable
private fun ReportCard(
    report: Report,
    canClose: Boolean,
    onOpenSession: () -> Unit,
    onClose: (ReportStatus) -> Unit,
) {
    var decision by remember { mutableStateOf<ReportStatus?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
            val date = report.createdAt.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
            Text(report.sessionTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(report.knownReason.label), style = MaterialTheme.typography.labelLarge)
            report.details?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Text(
                text = dateText(date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow {
                TextButton(onClick = onOpenSession) { Text(stringResource(Res.string.report_open_session)) }
                if (canClose) {
                    TextButton(onClick = { decision = ReportStatus.RESOLVED }) {
                        Text(stringResource(Res.string.report_resolve))
                    }
                    TextButton(onClick = { decision = ReportStatus.DISMISSED }) {
                        Text(stringResource(Res.string.report_dismiss))
                    }
                }
            }
        }
    }
    decision?.let {
        val isResolved = it == ReportStatus.RESOLVED
        Question(
            title = stringResource(Res.string.report_close_question),
            text = if (isResolved) Res.string.report_resolve_text else Res.string.report_dismiss_text,
            confirm = Res.string.report_close,
            onConfirm = { onClose(it) },
            onClose = { decision = null },
        )
    }
}

private val ReportReason.label: StringResource
    get() = when (this) {
        ReportReason.UPSETTING -> Res.string.report_reason_upsetting
        ReportReason.CULTURALLY_INSENSITIVE -> Res.string.report_reason_culture
        ReportReason.INACCURATE -> Res.string.report_reason_inaccurate
        ReportReason.TECHNICAL_PROBLEM -> Res.string.report_reason_technical
        ReportReason.OTHER -> Res.string.report_reason_other
    }

private val ReportStatus.label: StringResource
    get() = when (this) {
        ReportStatus.OPEN -> Res.string.reports_open
        ReportStatus.RESOLVED -> Res.string.reports_resolved
        ReportStatus.DISMISSED -> Res.string.reports_dismissed
    }

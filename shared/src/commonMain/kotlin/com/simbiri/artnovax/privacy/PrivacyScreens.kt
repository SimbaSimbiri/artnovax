package com.simbiri.artnovax.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.account.ui.FormMessage
import com.simbiri.artnovax.account.ui.FormScreen
import com.simbiri.artnovax.account.ui.FormText
import com.simbiri.artnovax.account.ui.PasswordField
import com.simbiri.artnovax.account.ui.SubmitButton
import com.simbiri.artnovax.catalog.Caution
import com.simbiri.artnovax.catalog.ui.Loading
import com.simbiri.artnovax.catalog.ui.NothingToShow
import com.simbiri.artnovax.catalog.ui.label
import com.simbiri.artnovax.resources.*
import com.simbiri.artnovax.storage.rememberFileSaver
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun PrivacyScreen(
    model: PrivacyViewModel,
    onDeleteAccount: () -> Unit,
    onBack: () -> Unit,
) {
    val saver = rememberFileSaver(model::onSaved)

    FormScreen(stringResource(Res.string.privacy), onBack) {
        val choices = model.choices
        if (choices == null) {
            NothingToShow(model.loading, onRetry = model::load)
        } else {
            if (model.hasUnsavedChange) FormMessage(Res.string.privacy_not_saved)
            Section(Res.string.privacy_suggestions)
            Choice(
                text = Res.string.privacy_personalize,
                isChosen = choices.isPersonalized,
                role = Role.Switch,
                onChange = model::setPersonalized,
            )
            FormText(stringResource(Res.string.privacy_personalize_text))

            Section(Res.string.privacy_avoid)
            FormText(stringResource(Res.string.privacy_avoid_text))
            Column {
                // "Other" says nothing that a user could decide about.
                (Caution.entries - Caution.OTHER).forEach { caution ->
                    Choice(
                        text = caution.label,
                        isChosen = caution.name in choices.avoided,
                        role = Role.Checkbox,
                        onChange = { model.toggleAvoided(caution) },
                    )
                }
            }
        }

        HorizontalDivider()
        Section(Res.string.privacy_data)
        FormText(stringResource(Res.string.privacy_data_text))
        OutlinedButton(
            onClick = { model.download { saver.save("artnovax-data.json", it) } },
            enabled = model.download != Loading.RUNNING,
        ) { Text(stringResource(Res.string.privacy_download)) }
        when (model.download) {
            Loading.DONE -> FormMessage(Res.string.privacy_downloaded, isError = false)
            Loading.OFFLINE -> FormMessage(Res.string.error_offline)
            Loading.FAILED, Loading.GONE -> FormMessage(Res.string.error_try_again)
            Loading.RUNNING, null -> Unit
        }

        HorizontalDivider()
        PolicyLink()
        TextButton(onClick = onDeleteAccount) {
            Text(stringResource(Res.string.delete_account), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun DeleteAccountScreen(
    model: DeleteAccountViewModel,
    onBack: () -> Unit,
) {
    FormScreen(stringResource(Res.string.delete_account), onBack) {
        val plan = model.plan
        when {
            plan == null -> NothingToShow(model.loading, onRetry = model::load)
            !plan.canDelete -> {
                FormText(stringResource(Res.string.delete_account_blocked))
                plan.blockingCommunities.forEach { FormText("• ${it.name}") }
            }
            else -> {
                FormText(stringResource(Res.string.delete_account_text))
                if (plan.deletedCommunities.isNotEmpty()) {
                    FormText(stringResource(Res.string.delete_account_communities))
                    plan.deletedCommunities.forEach { FormText("• ${it.name}") }
                }
                PasswordField(
                    state = model.password,
                    isNew = false,
                    hint = stringResource(Res.string.delete_account_password),
                    mistake = if (model.showsMistakes && model.password.text.isEmpty()) {
                        stringResource(Res.string.mistake_required)
                    } else {
                        null
                    },
                    // Not sent with the Enter key, because this cannot be undone.
                    onDone = {},
                )
                FormMessage(model.error)
                SubmitButton(Res.string.delete_account_forever, model.isBusy, onClick = { model.delete() })
            }
        }
    }
}

@Composable
private fun Section(
    title: StringResource,
) = Text(
    text = stringResource(title),
    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleLarge,
)

/** The whole row reacts, not only the small switch. */
@Composable
internal fun Choice(
    text: StringResource,
    isChosen: Boolean,
    role: Role,
    onChange: (Boolean) -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(isChosen, role = role, onValueChange = onChange),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (role == Role.Checkbox) Checkbox(isChosen, onCheckedChange = null)
    Text(stringResource(text), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    if (role == Role.Switch) Switch(isChosen, onCheckedChange = null)
}

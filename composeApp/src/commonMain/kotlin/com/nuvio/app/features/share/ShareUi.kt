package com.nuvio.app.features.share

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.core.ui.NuvioToastController
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Where the owner makes and stops codes; it sits behind the addons' own lock. */
internal fun LazyListScope.shareCodesContent() {
    if (!ShareRepository.isAvailable) return
    item(key = "share_codes") {
        val state by remember {
            ShareRepository.ensureLoaded()
            ShareRepository.state
        }.collectAsStateWithLifecycle()
        var name by remember { mutableStateOf("") }
        var entering by remember { mutableStateOf(false) }
        NuvioSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(Res.string.share_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                ShareChoice(entering) {
                    entering = it
                    ShareRepository.forgetProblem()
                }
                if (entering) {
                    HaveCode(state)
                    return@Column
                }
                Text(
                    text = stringResource(Res.string.share_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(Res.string.share_each),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.given.forEach { given -> GivenCodeRow(given, enabled = !state.isBusy) }
                NuvioInputField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    placeholder = stringResource(Res.string.share_name),
                )
                ShareProblemText(state.problem)
                NuvioPrimaryButton(
                    text = stringResource(if (state.isBusy) Res.string.share_busy else Res.string.share_make),
                    enabled = !state.isBusy,
                    onClick = {
                        ShareRepository.give(name)
                        name = ""
                    },
                )
            }
        }
    }
}

/** Two halves of one pill: give a code, or use one. */
@Composable
private fun ShareChoice(entering: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.background)
            .padding(4.dp),
    ) {
        listOf(false to Res.string.share_choice_give, true to Res.string.share_choice_have).forEach { (value, label) ->
            val selected = entering == value
            Text(
                text = stringResource(label),
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab) { onChange(value) }
                    .padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HaveCode(state: ShareState) {
    var code by remember { mutableStateOf("") }
    Text(
        text = stringResource(Res.string.share_have_description),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val entered = state.enteredCode
    if (entered != null) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.share_inside, spacedShareCode(entered)),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(enabled = !state.isBusy, onClick = ShareRepository::leave) {
                Text(stringResource(Res.string.share_leave), color = MaterialTheme.colorScheme.error)
            }
        }
        return
    }
    NuvioInputField(
        value = code,
        onValueChange = {
            code = it.uppercase().take(9)
            ShareRepository.forgetProblem()
        },
        placeholder = "XXXX-XXXX",
    )
    ShareProblemText(state.problem)
    NuvioPrimaryButton(
        text = stringResource(if (state.isBusy) Res.string.share_busy else Res.string.share_open),
        enabled = !state.isBusy && tidyShareCode(code) != null,
        onClick = { ShareRepository.join(code) },
    )
}

@Composable
private fun GivenCodeRow(given: GivenCode, enabled: Boolean) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val copied = stringResource(Res.string.share_copied)
    val code = spacedShareCode(given.code)
    Column {
        if (given.name.isNotBlank()) {
            Text(
                text = given.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        NuvioToastController.show(copied)
                    },
                ) { Text(stringResource(Res.string.share_copy)) }
                TextButton(enabled = enabled, onClick = { ShareRepository.stop(given.code) }) {
                    Text(stringResource(Res.string.share_stop), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** On the front door: a friend types the code and the app opens. */
@Composable
internal fun ShareCodeEntry(onOpened: () -> Unit, modifier: Modifier = Modifier) {
    if (!ShareRepository.isAvailable) return
    val state by remember {
        ShareRepository.ensureLoaded()
        ShareRepository.state
    }.collectAsStateWithLifecycle()
    var isOpen by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!isOpen) {
            NuvioPrimaryButton(text = stringResource(Res.string.share_enter), onClick = { isOpen = true })
        } else {
            NuvioInputField(
                value = code,
                onValueChange = {
                    code = it.uppercase().take(9)
                    ShareRepository.forgetProblem()
                },
                placeholder = "XXXX-XXXX",
            )
            ShareProblemText(state.problem)
            NuvioPrimaryButton(
                text = stringResource(if (state.isBusy) Res.string.share_busy else Res.string.share_open),
                enabled = !state.isBusy && tidyShareCode(code) != null,
                onClick = { ShareRepository.enter(code, onOpened) },
            )
        }
    }
}

@Composable
private fun ShareProblemText(problem: ShareProblem?) {
    val message = when (problem) {
        null -> return
        ShareProblem.NoAddons -> Res.string.share_error_no_addons
        ShareProblem.HomeAddons -> Res.string.share_error_home
        ShareProblem.OtherDevice -> Res.string.share_error_other
        ShareProblem.Full -> Res.string.share_error_full
        ShareProblem.Failed -> Res.string.share_error_failed
        ShareProblem.WrongCode -> Res.string.share_error_wrong
        ShareProblem.NoConnection -> Res.string.share_error_connection
    }
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

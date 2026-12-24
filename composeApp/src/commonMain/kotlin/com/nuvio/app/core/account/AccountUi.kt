package com.nuvio.app.core.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioStatusModal
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.features.reviews.LineButton
import com.nuvio.app.features.watched.WatchedClock
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun rememberAccountState(): AccountState {
    val state by remember {
        AccountRepository.ensureLoaded()
        AccountRepository.state
    }.collectAsStateWithLifecycle()
    return state
}

/** A name and a password: a new account, or the way back into one. */
@Composable
internal fun AccountForm(isNew: Boolean, modifier: Modifier = Modifier) {
    val state = rememberAccountState()
    var name by remember(isNew) { mutableStateOf("") }
    var password by remember(isNew) { mutableStateOf("") }
    var isShown by remember(isNew) { mutableStateOf(false) }
    DisposableEffect(isNew) { onDispose(AccountRepository::forgetProblem) }

    fun setName(value: String) {
        name = value.take(ACCOUNT_NAME_MAX)
        if (isNew) AccountRepository.checkName(name) else AccountRepository.forgetProblem()
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NuvioInputField(
            value = name,
            onValueChange = ::setName,
            placeholder = stringResource(Res.string.account_name),
        )
        if (isNew) NameHint(name, state, onPick = ::setName)
        NuvioInputField(
            value = password,
            onValueChange = {
                password = it
                AccountRepository.forgetTrouble()
            },
            placeholder = stringResource(Res.string.account_password),
            visualTransformation = if (isShown) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            trailingContent = {
                IconButton(onClick = { isShown = !isShown }) {
                    Icon(
                        imageVector = if (isShown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(Res.string.account_show_password),
                    )
                }
            },
        )
        if (isNew) Hint(stringResource(Res.string.account_password_help))
        AccountProblemText(state.problem)
        val isReady = foldAccountName(name) != null && tidyPassword(password).length >= ACCOUNT_PASSWORD_MIN &&
            !(isNew && state.nameCheck == NameCheck.Taken)
        NuvioPrimaryButton(
            text = stringResource(
                when {
                    state.isBusy -> Res.string.account_busy
                    isNew -> Res.string.account_make
                    else -> Res.string.account_enter
                },
            ),
            enabled = isReady && !state.isBusy,
            onClick = { if (isNew) AccountRepository.create(name, password) else AccountRepository.enter(name, password) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameHint(name: String, state: AccountState, onPick: (String) -> Unit) {
    when {
        name.isBlank() -> Hint(stringResource(Res.string.account_name_help))
        foldAccountName(name) == null -> Hint(stringResource(Res.string.account_name_help), MaterialTheme.colorScheme.error)
        state.nameCheck == NameCheck.Free -> Hint(stringResource(Res.string.account_name_free), Color(0xFF5FBF8A))
        state.nameCheck == NameCheck.Taken -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hint(stringResource(Res.string.account_name_taken), MaterialTheme.colorScheme.error)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.suggestions.forEach { free ->
                    Text(
                        text = free,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(role = Role.Button) { onPick(free) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        else -> Hint(stringResource(Res.string.account_name_help))
    }
}

@Composable
private fun Hint(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text = text, modifier = Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun AccountProblemText(problem: AccountProblem?) {
    val message = when (problem) {
        null -> return
        AccountProblem.NameTaken -> Res.string.account_name_taken
        AccountProblem.WrongPassword -> Res.string.account_error_wrong
        AccountProblem.TooManyTries -> Res.string.account_error_wait
        AccountProblem.Full -> Res.string.account_error_full
        AccountProblem.NoConnection -> Res.string.account_error_connection
        AccountProblem.NotSaved -> Res.string.account_error_not_saved
        AccountProblem.Gone -> Res.string.account_error_gone
        AccountProblem.TooManyDevices -> Res.string.account_error_devices
        AccountProblem.SentAway -> Res.string.account_error_sent_away
    }
    Text(
        text = stringResource(message),
        modifier = Modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

private enum class DoorStep { Choose, New, Enter }

/** The front door's ways in; [more] stands under them while nothing is chosen yet. */
@Composable
internal fun AccountDoor(modifier: Modifier = Modifier, more: @Composable () -> Unit) {
    var step by remember { mutableStateOf(DoorStep.Choose) }
    PlatformBackHandler(enabled = step != DoorStep.Choose) { step = DoorStep.Choose }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (step == DoorStep.Choose) {
            NuvioPrimaryButton(text = stringResource(Res.string.account_enter_long), onClick = { step = DoorStep.Enter })
            LineButton(text = stringResource(Res.string.account_new), onClick = { step = DoorStep.New })
            more()
        } else {
            Text(
                text = stringResource(if (step == DoorStep.New) Res.string.account_new else Res.string.account_enter_long),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            AccountForm(isNew = step == DoorStep.New)
            TextButton(onClick = { step = DoorStep.Choose }) { Text(stringResource(Res.string.account_back)) }
        }
    }
}

/** The account in the settings: who is signed in and when it was last saved, or a way to keep what is here. */
@Composable
internal fun AccountCard() {
    if (!AccountRepository.isAvailable) return
    val state = rememberAccountState()
    var isMaking by remember { mutableStateOf(false) }
    var isAsking by remember { mutableStateOf(false) }
    NuvioSurfaceCard {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val name = state.name
            Text(
                text = name ?: stringResource(Res.string.account_keep_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            when {
                name != null -> {
                    Hint(savedText(state.savedAtEpochMs))
                    if (state.devices > 0) Hint(stringResource(Res.string.account_devices, state.devices))
                    AccountProblemText(state.problem)
                    if (state.devices > 1) {
                        TextButton(enabled = !state.isBusy, onClick = AccountRepository::leaveOthers) {
                            Text(text = stringResource(Res.string.account_leave_others))
                        }
                    }
                    TextButton(enabled = !state.isBusy, onClick = { isAsking = true }) {
                        Text(text = stringResource(Res.string.account_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                isMaking -> AccountForm(isNew = true)
                else -> {
                    Hint(stringResource(Res.string.account_keep_help))
                    AccountProblemText(state.problem)
                    NuvioPrimaryButton(text = stringResource(Res.string.account_new), onClick = { isMaking = true })
                }
            }
        }
    }
    NuvioStatusModal(
        title = stringResource(Res.string.account_delete),
        message = stringResource(Res.string.account_delete_message),
        isVisible = isAsking,
        destructive = true,
        confirmText = stringResource(Res.string.account_delete),
        dismissText = stringResource(Res.string.action_cancel),
        onConfirm = {
            isAsking = false
            AccountRepository.delete()
        },
        onDismiss = { isAsking = false },
    )
}

@Composable
private fun savedText(savedAt: Long): String {
    val minutes = ((WatchedClock.nowEpochMs() - savedAt) / 60_000L).coerceAtLeast(0L).toInt()
    return when {
        minutes < 2 -> stringResource(Res.string.account_saved_now)
        minutes < 60 -> stringResource(Res.string.account_saved_minutes, minutes)
        minutes < 24 * 60 -> stringResource(Res.string.account_saved_hours, minutes / 60)
        else -> stringResource(Res.string.account_saved_days, minutes / (24 * 60))
    }
}

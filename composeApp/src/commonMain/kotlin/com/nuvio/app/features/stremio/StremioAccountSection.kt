package com.nuvio.app.features.stremio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioSurfaceCard
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_cancel
import nuvio.composeapp.generated.resources.addons_lock_stremio
import nuvio.composeapp.generated.resources.stremio_code
import nuvio.composeapp.generated.resources.stremio_connected
import nuvio.composeapp.generated.resources.stremio_description
import nuvio.composeapp.generated.resources.stremio_error_expired
import nuvio.composeapp.generated.resources.stremio_error_import
import nuvio.composeapp.generated.resources.stremio_error_session
import nuvio.composeapp.generated.resources.stremio_error_sign_in
import nuvio.composeapp.generated.resources.stremio_import_again
import nuvio.composeapp.generated.resources.stremio_import_result
import nuvio.composeapp.generated.resources.stremio_import_skipped
import nuvio.composeapp.generated.resources.stremio_importing
import nuvio.composeapp.generated.resources.stremio_open_page
import nuvio.composeapp.generated.resources.stremio_sign_in
import nuvio.composeapp.generated.resources.stremio_sign_out
import nuvio.composeapp.generated.resources.stremio_starting
import nuvio.composeapp.generated.resources.stremio_title
import nuvio.composeapp.generated.resources.stremio_waiting
import org.jetbrains.compose.resources.stringResource

/** The Stremio card on the account page. */
@Composable
internal fun StremioAccountCard() {
    val state by remember {
        StremioAccountRepository.ensureLoaded()
        StremioAccountRepository.state
    }.collectAsStateWithLifecycle()

    NuvioSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(Res.string.stremio_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            if (state.isSignedIn) {
                Text(
                    text = state.email ?: stringResource(Res.string.stremio_connected),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                state.lastImport?.let { result ->
                    StremioNote(stringResource(Res.string.stremio_import_result, result.addons, result.titles))
                    if (result.addonsLocked) StremioNote(stringResource(Res.string.addons_lock_stremio))
                    if (result.skippedAddons > 0) {
                        StremioNote(stringResource(Res.string.stremio_import_skipped, result.skippedAddons))
                    }
                }
                StremioProblemText(state.problem)
                NuvioPrimaryButton(
                    text = stringResource(
                        if (state.isImporting) Res.string.stremio_importing else Res.string.stremio_import_again,
                    ),
                    enabled = !state.isImporting,
                    onClick = StremioAccountRepository::import,
                )
                TextButton(onClick = StremioAccountRepository::signOut) {
                    Text(stringResource(Res.string.stremio_sign_out))
                }
            } else {
                StremioNote(stringResource(Res.string.stremio_description))
                StremioSignIn(state)
            }
        }
    }
}

/** The button, then the code and the way to Stremio's own page while it waits. */
@Composable
internal fun StremioSignIn(state: StremioAccountState, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val link = state.link
        if (link == null) {
            NuvioPrimaryButton(
                text = stringResource(if (state.isStarting) Res.string.stremio_starting else Res.string.stremio_sign_in),
                enabled = !state.isStarting,
                onClick = StremioAccountRepository::startSignIn,
            )
        } else {
            Text(
                text = stringResource(Res.string.stremio_code, link.code),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            NuvioPrimaryButton(
                text = stringResource(Res.string.stremio_open_page),
                onClick = { runCatching { uriHandler.openUri(link.link) } },
            )
            StremioNote(stringResource(Res.string.stremio_waiting))
            TextButton(onClick = StremioAccountRepository::cancelSignIn) {
                Text(stringResource(Res.string.action_cancel))
            }
        }
        StremioProblemText(state.problem)
    }
}

@Composable
private fun StremioNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun StremioProblemText(problem: StremioProblem?) {
    val message = when (problem) {
        null -> return
        StremioProblem.SignIn -> Res.string.stremio_error_sign_in
        StremioProblem.Expired -> Res.string.stremio_error_expired
        StremioProblem.Import -> Res.string.stremio_error_import
        StremioProblem.SessionGone -> Res.string.stremio_error_session
    }
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

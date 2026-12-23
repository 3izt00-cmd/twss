package com.nuvio.app.features.stremio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioSurfaceCard
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.addons_lock_stremio
import nuvio.composeapp.generated.resources.stremio_connected
import nuvio.composeapp.generated.resources.stremio_error_import
import nuvio.composeapp.generated.resources.stremio_import_again
import nuvio.composeapp.generated.resources.stremio_import_result
import nuvio.composeapp.generated.resources.stremio_import_skipped
import nuvio.composeapp.generated.resources.stremio_importing
import nuvio.composeapp.generated.resources.stremio_sign_out
import nuvio.composeapp.generated.resources.stremio_title
import org.jetbrains.compose.resources.stringResource

/** For those who signed in before the app stopped offering it: their account, and the way out. */
@Composable
internal fun StremioAccountCard() {
    val state by remember {
        StremioAccountRepository.ensureLoaded()
        StremioAccountRepository.state
    }.collectAsStateWithLifecycle()
    if (!state.isSignedIn) return

    NuvioSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(Res.string.stremio_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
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
        }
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
        StremioProblem.Import -> Res.string.stremio_error_import
        else -> return
    }
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

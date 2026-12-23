package com.nuvio.app.features.reviews

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.core.ui.rememberFilePicker
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** The row at the top of the library. */
@Composable
internal fun LetterboxdWatchlistRow(modifier: Modifier = Modifier) {
    val state by remember {
        LetterboxdWatchlistRepository.ensureLoaded()
        LetterboxdWatchlistRepository.state
    }.collectAsStateWithLifecycle()
    var isOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(Res.string.letterboxd_watchlist),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(if (state.hasList) Res.string.letterboxd_watchlist_refresh_hint else Res.string.letterboxd_watchlist_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(onClick = { isOpen = true }, shape = RoundedCornerShape(13.dp)) {
            Text(stringResource(if (state.hasList) Res.string.letterboxd_watchlist_refresh else Res.string.letterboxd_watchlist_link))
        }
    }
    if (isOpen) LetterboxdWatchlistSheet(onDismiss = { isOpen = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LetterboxdWatchlistSheet(onDismiss: () -> Unit) {
    val state by LetterboxdWatchlistRepository.state.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) } }
    NuvioModalBottomSheet(onDismissRequest = close, sheetState = sheetState) {
        val choose = rememberFilePicker(LetterboxdWatchlistRepository::open)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = nuvioSafeBottomPadding(16.dp)),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(Res.string.letterboxd_watchlist),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            when {
                state.added != null -> Finished(state, close)
                state.rows.isEmpty() -> Start(state.isWrongFile, choose)
                else -> Films(state, choose)
            }
        }
    }
}

@Composable
private fun Start(isWrongFile: Boolean, choose: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Words(stringResource(Res.string.letterboxd_import_first))
    NuvioPrimaryButton(
        text = stringResource(Res.string.letterboxd_import_open),
        modifier = Modifier.fillMaxWidth(),
        onClick = { runCatching { uriHandler.openUri("https://letterboxd.com/settings/data/") } },
    )
    Words(stringResource(Res.string.letterboxd_import_then))
    if (isWrongFile) {
        Text(
            text = stringResource(Res.string.letterboxd_import_wrong),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    LineButton(stringResource(Res.string.letterboxd_import_choose), choose)
}

@Composable
private fun Films(state: WatchlistState, choose: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (state.isLooking) {
                stringResource(Res.string.letterboxd_import_looking, state.checked, state.rows.size)
            } else {
                stringResource(Res.string.letterboxd_import_found, state.ready, state.rows.size)
            },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(enabled = !state.isAdding, onClick = choose) { Text(stringResource(Res.string.letterboxd_import_other)) }
    }
    if (state.isLooking) {
        LinearProgressIndicator(progress = { state.checked.toFloat() / state.rows.size }, modifier = Modifier.fillMaxWidth())
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(state.rows, key = { it.film.key }) { row -> FilmRow(row) }
    }
    NuvioPrimaryButton(
        text = stringResource(Res.string.letterboxd_import_add, state.ready),
        modifier = Modifier.fillMaxWidth(),
        enabled = !state.isLooking && !state.isAdding && state.ready > 0,
        onClick = LetterboxdWatchlistRepository::addToLibrary,
    )
}

@Composable
private fun FilmRow(row: WatchlistRow) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = row.found?.poster,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 46.dp, height = 69.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.background),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.film.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (row.isChecked && row.found == null) stringResource(Res.string.letterboxd_import_missing) else row.film.year.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (row.found != null) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Finished(state: WatchlistState, close: () -> Unit) {
    Words(stringResource(Res.string.letterboxd_import_done, state.added ?: 0))
    if (state.ready < state.rows.size) Words(stringResource(Res.string.letterboxd_import_left_out, state.rows.size - state.ready))
    NuvioPrimaryButton(
        text = stringResource(Res.string.letterboxd_import_close),
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            close()
            LetterboxdWatchlistRepository.startOver()
        },
    )
}

@Composable
private fun Words(text: String) =
    Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)

@Composable
internal fun LineButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
    ) { Text(text = text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
}

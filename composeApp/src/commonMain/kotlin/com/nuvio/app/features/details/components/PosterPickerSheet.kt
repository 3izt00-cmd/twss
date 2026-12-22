package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nuvio.app.core.poster.CustomPosterFallbackInterceptor
import com.nuvio.app.core.poster.PosterChoiceRepository
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.PosterOptionsService
import com.nuvio.app.features.details.posterChoiceKey
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_save
import nuvio.composeapp.generated.resources.poster_picker_link
import nuvio.composeapp.generated.resources.poster_picker_original
import nuvio.composeapp.generated.resources.poster_picker_title
import nuvio.composeapp.generated.resources.poster_picker_tmdb_hint
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PosterPickerSheet(
    meta: MetaDetails,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val key = remember(meta.id, meta.imdbId) { meta.posterChoiceKey() }
    val choices by PosterChoiceRepository.choices.collectAsStateWithLifecycle()
    val ownPosters = remember(meta) { PosterOptionsService.ownPosters(meta) }
    var options by remember(key) { mutableStateOf(ownPosters) }
    var loading by remember(key) { mutableStateOf(true) }
    var link by remember(key) { mutableStateOf("") }
    val chosen = choices[key]?.url
    val shown = remember(options, chosen) { (listOfNotNull(chosen) + options).distinct() }
    val hasTmdbKey = remember { TmdbSettingsRepository.effectiveApiKey().isNotBlank() }

    LaunchedEffect(key) {
        options = PosterOptionsService.load(meta)
        loading = false
    }

    val close: () -> Unit = {
        scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) }
    }
    val choose: (String) -> Unit = { url ->
        PosterChoiceRepository.choose(key = key, url = url, originals = ownPosters)
        close()
    }

    NuvioModalBottomSheet(onDismissRequest = close, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = nuvioSafeBottomPadding(16.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.poster_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 100.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = shown, key = { it }) { url ->
                    PosterOption(
                        url = url,
                        selected = url == (chosen ?: meta.poster),
                        onClick = { choose(url) },
                    )
                }
                if (loading) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                            NuvioLoadingIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
            if (!hasTmdbKey) {
                Text(
                    text = stringResource(Res.string.poster_picker_tmdb_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val pasted = link.trim()
            NuvioInputField(
                value = link,
                onValueChange = { link = it },
                placeholder = stringResource(Res.string.poster_picker_link),
                trailingContent = {
                    TextButton(
                        enabled = pasted.startsWith("https://"),
                        onClick = { choose(pasted) },
                    ) {
                        Text(stringResource(Res.string.action_save))
                    }
                },
            )
            if (chosen != null) {
                TextButton(
                    onClick = {
                        PosterChoiceRepository.reset(key)
                        close()
                    },
                ) {
                    Text(stringResource(Res.string.poster_picker_original))
                }
            }
        }
    }
}

@Composable
private fun PosterOption(url: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val context = LocalPlatformContext.current
    val request = remember(url, context) {
        ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKeyExtras(mapOf(CustomPosterFallbackInterceptor.KEEP_POSTER_KEY to "1"))
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onClick),
        contentScale = ContentScale.Crop,
    )
}

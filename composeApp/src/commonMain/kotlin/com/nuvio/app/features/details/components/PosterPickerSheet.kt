package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Switch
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
import com.nuvio.app.features.details.posterAsBackground
import com.nuvio.app.features.details.posterChoiceKey
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_save
import nuvio.composeapp.generated.resources.poster_picker_background_original
import nuvio.composeapp.generated.resources.poster_picker_background_title
import nuvio.composeapp.generated.resources.poster_picker_link
import nuvio.composeapp.generated.resources.poster_picker_tab_background
import nuvio.composeapp.generated.resources.poster_picker_tab_poster
import nuvio.composeapp.generated.resources.poster_picker_together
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
    val backgroundKey = remember(key) { PosterChoiceRepository.backgroundKey(key) }
    val ownPosters = remember(meta) { PosterOptionsService.ownPosters(meta) }
    val ownBackgrounds = remember(meta) { PosterOptionsService.ownBackgrounds(meta) }
    var forBackground by remember(key) { mutableStateOf(false) }
    var posters by remember(key) { mutableStateOf(ownPosters) }
    var backgrounds by remember(key) { mutableStateOf(ownBackgrounds) }
    var postersLoading by remember(key) { mutableStateOf(true) }
    var backgroundsLoading by remember(key) { mutableStateOf(true) }
    var link by remember(key) { mutableStateOf("") }
    val chosenPoster = choices[key]?.url
    val chosenBackground = choices[backgroundKey]?.url
    val chosen = if (forBackground) chosenBackground else chosenPoster
    val options = if (forBackground) backgrounds else posters
    val loading = if (forBackground) backgroundsLoading else postersLoading
    // One picture for both, until a background is picked on its own.
    var together by remember(key) {
        mutableStateOf(
            if (chosenPoster == null) chosenBackground == null
            else chosenBackground == posterAsBackground(chosenPoster),
        )
    }
    val shown = remember(options, chosen) { (listOfNotNull(chosen) + options).distinct() }
    val hasTmdbKey = remember { TmdbSettingsRepository.effectiveApiKey().isNotBlank() }

    LaunchedEffect(key) {
        launch {
            posters = PosterOptionsService.load(meta)
            postersLoading = false
        }
        launch {
            backgrounds = PosterOptionsService.loadBackgrounds(meta)
            backgroundsLoading = false
        }
    }

    val close: () -> Unit = {
        scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) }
    }
    val useAsBackground: (String) -> Unit = { url ->
        PosterChoiceRepository.choose(
            key = backgroundKey,
            url = posterAsBackground(url),
            originals = ownBackgrounds,
        )
    }
    val choose: (String) -> Unit = { url ->
        if (forBackground) {
            PosterChoiceRepository.choose(key = backgroundKey, url = url, originals = ownBackgrounds)
        } else {
            PosterChoiceRepository.choose(key = key, url = url, originals = ownPosters)
            if (together) useAsBackground(url)
        }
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
                text = stringResource(
                    if (forBackground) Res.string.poster_picker_background_title else Res.string.poster_picker_title,
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerTab(stringResource(Res.string.poster_picker_tab_poster), selected = !forBackground) {
                    forBackground = false
                }
                PickerTab(stringResource(Res.string.poster_picker_tab_background), selected = forBackground) {
                    forBackground = true
                }
            }
            if (!forBackground) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.poster_picker_together),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = together,
                        onCheckedChange = { value ->
                            together = value
                            if (chosenPoster != null) {
                                if (value) useAsBackground(chosenPoster) else PosterChoiceRepository.reset(backgroundKey)
                            }
                        },
                    )
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (forBackground) 150.dp else 100.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = shown, key = { it }) { url ->
                    PosterOption(
                        url = url,
                        wide = forBackground,
                        selected = url == (chosen ?: if (forBackground) meta.background else meta.poster),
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
                        if (forBackground) {
                            PosterChoiceRepository.reset(backgroundKey)
                        } else {
                            PosterChoiceRepository.reset(key)
                            if (together) PosterChoiceRepository.reset(backgroundKey)
                        }
                        close()
                    },
                ) {
                    Text(
                        stringResource(
                            if (forBackground) Res.string.poster_picker_background_original
                            else Res.string.poster_picker_original,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PosterOption(url: String, wide: Boolean, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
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
            .aspectRatio(if (wide) 16f / 9f else 2f / 3f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onClick),
        contentScale = ContentScale.Crop,
    )
}

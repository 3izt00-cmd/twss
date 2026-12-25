package com.nuvio.app.features.house

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.poster.PosterChoiceRepository
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.home.PosterShape
import com.nuvio.app.features.home.components.CollectionFolderCard
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_save
import nuvio.composeapp.generated.resources.poster_picker_link
import nuvio.composeapp.generated.resources.tile_picture_all
import nuvio.composeapp.generated.resources.tile_picture_original
import nuvio.composeapp.generated.resources.tile_picture_title
import org.jetbrains.compose.resources.stringResource

/** Every row of tiles; one that is pressed shows the pictures it can wear. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TilePictureSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val rows by CollectionRepository.collections.collectAsStateWithLifecycle()
    var opened by remember { mutableStateOf<CollectionFolder?>(null) }
    // Kept here so that the list is where it was after a picture is picked.
    val place = rememberLazyGridState()

    NuvioModalBottomSheet(
        onDismissRequest = { scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) } },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = nuvioSafeBottomPadding(16.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val folder = opened
            Text(
                text = folder?.title ?: stringResource(Res.string.tile_picture_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (folder == null) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 100.dp),
                    state = place,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rows.forEach { row ->
                        item(key = "title:${row.id}", span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = row.title,
                                modifier = Modifier.padding(top = 12.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        items(items = row.folders, key = { "${row.id}/${it.id}" }) { tile ->
                            CollectionFolderCard(folder = tile, fillsWidth = true, animateGifs = false, onClick = { opened = tile })
                        }
                    }
                }
            } else {
                TextButton(onClick = { opened = null }) { Text(stringResource(Res.string.tile_picture_all)) }
                TilePictures(folder, Modifier.weight(1f, fill = false)) { opened = null }
            }
        }
    }
}

@Composable
private fun TilePictures(folder: CollectionFolder, modifier: Modifier, onPicked: () -> Unit) {
    val key = HouseAddon.tileKey(folder.id)
    val choices by PosterChoiceRepository.choices.collectAsStateWithLifecycle()
    val chosen = choices[key]?.url
    var pictures by remember(folder.id) { mutableStateOf<List<String>?>(null) }
    var link by remember(folder.id) { mutableStateOf("") }
    LaunchedEffect(folder.id) { pictures = HouseAddon.picturesOf(folder.id) }

    // The tile's own picture is always the first one, and the way back to it.
    val own = folder.coverImageUrl.orEmpty()
    val shown = remember(pictures, chosen, own) { tilePictures(own, chosen, pictures.orEmpty()) }
    val pick: (String) -> Unit = { url ->
        if (url == own) PosterChoiceRepository.reset(key) else PosterChoiceRepository.choose(key = key, url = url, originals = emptyList())
        onPicked()
    }
    val isWide = folder.posterShape == PosterShape.Landscape
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = if (isWide) 150.dp else 100.dp),
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(items = shown, key = { it }) { url ->
            val shape = RoundedCornerShape(18.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .border(3.dp, if (url == (chosen ?: own)) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
                        .clickable { pick(url) }
                        .padding(5.dp),
                ) {
                    CollectionFolderCard(folder = folder.copy(hideTitle = true), fillsWidth = true, animateGifs = false, pictureUrl = url)
                }
                if (url == own) {
                    Text(
                        text = stringResource(Res.string.tile_picture_original),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (pictures == null) {
            item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    NuvioLoadingIndicator(modifier = Modifier.size(28.dp))
                }
            }
        }
        item(key = "link", span = { GridItemSpan(maxLineSpan) }) {
            val pasted = link.trim()
            NuvioInputField(
                value = link,
                onValueChange = { link = it },
                placeholder = stringResource(Res.string.poster_picker_link),
                trailingContent = {
                    TextButton(enabled = pasted.startsWith("https://"), onClick = { pick(pasted) }) {
                        Text(stringResource(Res.string.action_save))
                    }
                },
            )
        }
    }
}

/** Own first, then what was picked if it is none of the ready ones, then the rest, each once. */
internal fun tilePictures(own: String, chosen: String?, ready: List<String>): List<String> {
    // The server names the pictures in one language and the tiles in the app's.
    fun same(url: String) = url.replace("/addon/en/", "/addon/ar/")
    return (listOf(own) + listOfNotNull(chosen) + ready).filter { it.isNotBlank() }.distinctBy(::same)
}

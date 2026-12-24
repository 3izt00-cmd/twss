package com.nuvio.app.features.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioScreenHeader
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.core.ui.remoteStartsHereOnce
import com.nuvio.app.core.ui.rememberPosterCardStyleUiState
import com.nuvio.app.features.home.components.CollectionFolderCard
import com.nuvio.app.features.home.components.posterGridColumnCountForWidth
import com.nuvio.app.navigation.LocalUseNativeNavigation

/** A tile that holds tiles: "Sagas" opens on the sagas, and each of those on its films. */
@Composable
internal fun FolderShelfScreen(folder: CollectionFolder, onBack: () -> Unit, onFolderClick: (CollectionFolder) -> Unit) {
    val style = rememberPosterCardStyleUiState()
    val hasStarted = rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!LocalUseNativeNavigation.current) {
            NuvioScreenHeader(title = folder.title, modifier = Modifier.padding(horizontal = 16.dp), onBack = onBack)
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val tileWidth = style.widthDp * style.folderSize / 100
            val columns = remember(maxWidth, tileWidth) { posterGridColumnCountForWidth(maxWidth, tileWidth) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize().remoteStartsHereOnce(hasStarted),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = nuvioSafeBottomPadding(18.dp)),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(folder.folders, key = { it.id }) { inside ->
                    CollectionFolderCard(folder = inside, fillsWidth = true, onClick = { onFolderClick(inside) })
                }
            }
        }
    }
}

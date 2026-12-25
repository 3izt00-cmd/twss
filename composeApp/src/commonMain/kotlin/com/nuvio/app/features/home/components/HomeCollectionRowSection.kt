package com.nuvio.app.features.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import com.nuvio.app.core.ui.parseHexColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioCardDepthSurface
import com.nuvio.app.core.ui.LocalScreenActive
import com.nuvio.app.core.ui.NuvioShelfSection
import com.nuvio.app.core.ui.PosterLandscapeAspectRatio
import com.nuvio.app.core.ui.landscapePosterWidth
import com.nuvio.app.core.ui.nuvioCardDepth
import com.nuvio.app.core.ui.posterCardClickable
import com.nuvio.app.core.ui.rememberPosterCardStyleUiState
import com.nuvio.app.core.ui.cardPicture
import com.nuvio.app.core.ui.LocalIsTelevision
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.core.poster.PosterChoiceRepository
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.house.HouseAddon
import com.nuvio.app.features.home.PosterShape

@Composable
fun HomeCollectionRowSection(
    collection: Collection,
    modifier: Modifier = Modifier,
    sectionPadding: Dp? = null,
    animateGifs: Boolean = true,
    onFolderClick: ((collectionId: String, folderId: String) -> Unit)? = null,
) {
    if (collection.folders.isEmpty()) return

    if (sectionPadding != null) {
        HomeCollectionRowSectionContent(
            collection = collection,
            modifier = modifier.fillMaxWidth(),
            sectionPadding = sectionPadding,
            animateGifs = animateGifs,
            onFolderClick = onFolderClick,
        )
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            HomeCollectionRowSectionContent(
                collection = collection,
                modifier = Modifier.fillMaxWidth(),
                sectionPadding = homeSectionHorizontalPaddingForWidth(maxWidth.value),
                animateGifs = animateGifs,
                onFolderClick = onFolderClick,
            )
        }
    }
}

@Composable
private fun HomeCollectionRowSectionContent(
    collection: Collection,
    modifier: Modifier,
    sectionPadding: Dp,
    animateGifs: Boolean,
    onFolderClick: ((collectionId: String, folderId: String) -> Unit)?,
) {
    NuvioShelfSection(
        title = collection.title,
        entries = collection.folders,
        modifier = modifier,
        headerHorizontalPadding = sectionPadding,
        rowContentPadding = PaddingValues(horizontal = sectionPadding),
        key = { folder -> "collection_${collection.id}_folder_${folder.id}" },
    ) { folder ->
        CollectionFolderCard(
            folder = folder,
            animateGifs = animateGifs,
            onClick = onFolderClick?.let { { it(collection.id, folder.id) } },
        )
    }
}

@Composable
internal fun CollectionFolderCard(
    folder: CollectionFolder,
    modifier: Modifier = Modifier,
    animateGifs: Boolean = true,
    onClick: (() -> Unit)? = null,
    /** In a grid the card takes the width it is given. */
    fillsWidth: Boolean = false,
    /** To see the card with another picture than its own. */
    pictureUrl: String? = null,
) {
    val posterCardStyle = rememberPosterCardStyleUiState()
    // A folder's picture is made for its own shape: a wide card would cut a face or a platform's logo.
    val shape = folder.posterShape
    val cardWidth: Dp
    val aspectRatio: Float

    when (shape) {
        PosterShape.Poster -> {
            cardWidth = posterCardStyle.widthDp.dp
            aspectRatio = 0.675f
        }
        PosterShape.Landscape -> {
            cardWidth = landscapePosterWidth(posterCardStyle.widthDp)
            aspectRatio = PosterLandscapeAspectRatio
        }
        PosterShape.Square -> {
            cardWidth = posterCardStyle.widthDp.dp
            aspectRatio = 1f
        }
    }

    Column(
        modifier = if (fillsWidth) modifier.fillMaxWidth() else modifier.width(cardWidth * (posterCardStyle.folderSize / 100f)),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val shapeCorner = RoundedCornerShape(posterCardStyle.cornerRadiusDp.dp)
        val choices by remember {
            PosterChoiceRepository.ensureLoaded()
            PosterChoiceRepository.choices
        }.collectAsStateWithLifecycle()
        val imageUrl = pictureUrl ?: choices[HouseAddon.tileKey(folder.id)]?.url ?: collectionFolderCardImageUrl(folder)
        val tint = remember(folder.tint) { folder.tint?.let(::parseHexColor)?.let { Color(0xFF000000 or it.toLong()) } }
        val isScene = folder.note != null
        // A name on its own colour: only the wide drawings are made without a ground.
        val isWordmark = !isScene && tint != null && ("/cover/wide/" in imageUrl.orEmpty() || "/cover/logo/" in imageUrl.orEmpty())
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .nuvioCardDepth(
                    shape = shapeCorner,
                    surface = NuvioCardDepthSurface.Posters,
                ),
            shape = shapeCorner,
            colors = CardDefaults.cardColors(
                containerColor = if (isWordmark) tint ?: Color.Black else MaterialTheme.colorScheme.surface,
            ),
            border = when {
                isScene -> BorderStroke(1.5.dp, tint ?: MaterialTheme.colorScheme.primary)
                // A black tile would be lost on a black page.
                folder.posterShape == PosterShape.Landscape -> BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                else -> null
            },
            elevation = CardDefaults.cardElevation(
                defaultElevation = 0.dp,
            ),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !imageUrl.isNullOrBlank() -> {
                        CollectionCardRemoteImage(
                            imageUrl = cardPicture(imageUrl, LocalIsTelevision.current) ?: imageUrl,
                            contentDescription = folder.title,
                            modifier = if (isWordmark) Modifier.fillMaxSize(0.66f) else Modifier.fillMaxSize(),
                            contentScale = if (isWordmark) ContentScale.Fit else ContentScale.Crop,
                            animateIfPossible = animateGifs &&
                                isAnimatedCollectionFolderImage(folder, imageUrl) &&
                                LocalScreenActive.current,
                        )
                    }
                    !folder.coverEmoji.isNullOrBlank() -> {
                        Text(
                            text = folder.coverEmoji,
                            fontSize = 36.sp,
                        )
                    }
                    else -> {
                        Text(
                            text = folder.title.take(2).uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                val sign = folder.titleLogoUrl?.takeIf { isScene && it.isNotBlank() }
                when {
                    sign != null -> SceneSign(sign, folder.title)
                    folder.note != null -> SceneName(folder.title, folder.note, tint ?: MaterialTheme.colorScheme.primary)
                }

                if (onClick != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // It lies over the name, which a screen reader then cannot reach.
                            .semantics { contentDescription = folder.title }
                            .posterCardClickable(onClick = onClick, onLongClick = null),
                    )
                }
            }
        }

        if (!folder.hideTitle && !isScene) {
            Text(
                text = folder.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A studio's own sign over its scene, in place of its name. */
@Composable
private fun SceneSign(url: String, title: String) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
        PatientImage(url, title, Modifier.fillMaxWidth(0.72f).fillMaxHeight(0.36f), ContentScale.Fit)
    }
}

/** The folder's name over the foot of its scene, with a line of its colour beside it. */
@Composable
private fun SceneName(title: String, note: String, tint: Color) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(sceneShade),
        contentAlignment = Alignment.BottomStart,
    ) {
        // The letters follow the tile, whose size is the person's choice.
        val unit = maxWidth.value / 100f
        val isWide = maxWidth > maxHeight
        val density = LocalDensity.current
        val size = with(density) { (unit * if (isWide) 8f else 12.5f).dp.toSp() }
        val small = with(density) { (unit * if (isWide) 5f else 7.4f).dp.toSp() }
        Row(
            modifier = Modifier.padding(horizontal = (unit * 7).dp, vertical = (unit * 8).dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy((unit * 5).dp),
        ) {
            Box(Modifier.width(2.5.dp).fillMaxHeight().background(tint, RoundedCornerShape(2.dp)))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = size, lineHeight = size * 1.2f),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note.isNotEmpty()) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = small, lineHeight = small * 1.35f),
                        // Lighter than the edge, so that it can be read over a dark scene.
                        color = lerp(tint, Color.White, 0.35f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private val sceneShade = Brush.verticalGradient(0.42f to Color.Transparent, 0.8f to Color(0xD9000000), 1f to Color(0xF2000000))

private fun collectionFolderCardImageUrl(folder: CollectionFolder): String? {
    return if (folder.mobileFocusGifEnabled) {
        firstNonBlank(folder.focusGifUrl, folder.coverImageUrl)
    } else {
        firstNonBlank(folder.coverImageUrl)
    }
}

private fun firstNonBlank(vararg candidates: String?): String? {
    return candidates.firstOrNull { !it.isNullOrBlank() }?.trim()
}

private fun isAnimatedCollectionFolderImage(
    folder: CollectionFolder,
    imageUrl: String,
): Boolean {
    val gifUrl = firstNonBlank(folder.focusGifUrl) ?: return false
    return folder.mobileFocusGifEnabled && imageUrl == gifUrl
}

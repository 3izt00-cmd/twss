package com.nuvio.app.features.details.components

import com.nuvio.app.core.ui.meltsInto
import com.nuvio.app.core.ui.LocalIsTelevision
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.nuvio.app.core.ui.SignCorner
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nuvio.app.core.format.extractReleaseYearForDisplay
import com.nuvio.app.core.ui.ArtworkBackdrop
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.featherArtwork
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.shownBackground
import com.nuvio.app.features.details.formatRuntimeForDisplay
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.detail_logo_content_description
import nuvio.composeapp.generated.resources.details_season_count
import nuvio.composeapp.generated.resources.details_director
import nuvio.composeapp.generated.resources.details_writer
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.nuvio.app.core.ui.LocalVerticalBarPadding

@Composable
fun TabletDetailBackdrop(
    meta: MetaDetails,
    cinematic: Boolean,
    backdropImage: ImageBitmap?,
    scrollOffsetPx: () -> Float,
    heroHeightPx: () -> Int,
    heroTrailerSourceUrl: String?,
    heroTrailerSourceAudioUrl: String?,
    heroTrailerReady: Boolean,
    heroTrailerPlayWhenReady: () -> Boolean,
    heroTrailerMuted: Boolean,
    heroGradientColor: Color?,
    onBackdropLoaded: (Painter, ImageBitmap?) -> Unit,
    onHeroTrailerReady: () -> Unit,
    onHeroTrailerFinished: () -> Unit,
) {
    val backgroundColor = heroGradientColor ?: MaterialTheme.colorScheme.background
    val scrollProgress = {
        val heroHeight = heroHeightPx()
        if (heroHeight <= 0) 0f else (scrollOffsetPx() / (heroHeight * 0.75f)).coerceIn(0f, 1f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (cinematic) {
            ArtworkBackdrop(
                image = backdropImage,
                alignment = TabletArtworkBackdropAlignment,
            )
        }
        BackdropArtwork(
            meta = meta,
            gradientColor = backgroundColor,
            cinematic = cinematic,
            modifier = if (cinematic) {
                Modifier.graphicsLayer { alpha = 1f - scrollProgress() }
            } else {
                Modifier
            },
            heroTrailerSourceUrl = heroTrailerSourceUrl,
            heroTrailerSourceAudioUrl = heroTrailerSourceAudioUrl,
            heroTrailerReady = heroTrailerReady,
            heroTrailerPlayWhenReady = heroTrailerPlayWhenReady,
            heroTrailerMuted = heroTrailerMuted,
            onBackdropLoaded = onBackdropLoaded,
            onHeroTrailerReady = onHeroTrailerReady,
            onHeroTrailerFinished = onHeroTrailerFinished,
        )
        if (!cinematic) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = scrollProgress() * 0.86f }
                    .background(backgroundColor),
            )
        }
    }
}

@Composable
private fun BackdropArtwork(
    meta: MetaDetails,
    gradientColor: Color,
    cinematic: Boolean = false,
    modifier: Modifier = Modifier,
    heroTrailerSourceUrl: String? = null,
    heroTrailerSourceAudioUrl: String? = null,
    heroTrailerReady: Boolean = false,
    heroTrailerPlayWhenReady: () -> Boolean = { false },
    heroTrailerMuted: Boolean = true,
    onBackdropLoaded: (Painter, ImageBitmap?) -> Unit = { _, _ -> },
    onHeroTrailerReady: () -> Unit = {},
    onHeroTrailerFinished: () -> Unit = {},
) {
    val colorScheme = MaterialTheme.colorScheme
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fillsScreen = LocalIsTelevision.current
    val trailerAlpha by animateFloatAsState(
        targetValue = if (heroTrailerReady) 1f else 0f,
        animationSpec = tween(durationMillis = NuvioTokens.Motion.sheetEnterMillis),
        label = "tablet_detail_hero_trailer_alpha",
    )
    val artworkModifier = Modifier
        .fillMaxSize()

    // A header in the picture's own shape, sixteen by nine; it melts into the page towards the words.
    // On a television the picture is the whole screen, only darker under the words.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(if (cinematic) Modifier else Modifier.background(gradientColor)),
    ) {
        val pictureWidth = if (maxWidth > maxHeight) maxWidth * 0.7f else maxWidth
      Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .then(if (fillsScreen) Modifier.fillMaxSize() else Modifier.width(pictureWidth).aspectRatio(16f / 9f))
            .then(
                when {
                    fillsScreen -> Modifier.shadedForWords(gradientColor, isRtl)
                    !cinematic -> Modifier.meltsInto(gradientColor, sideways = maxWidth > maxHeight, isRtl = isRtl)
                    maxWidth > maxHeight -> Modifier.featherArtwork { headerStartFade(size.width, isRtl) }
                    else -> Modifier.featherArtwork()
                },
            ),
      ) {
        val imageUrl = meta.shownBackground()
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = meta.name,
                modifier = artworkModifier,
                alignment = BiasAlignment(0f, BackdropVerticalBias),
                contentScale = ContentScale.Crop,
                onSuccess = { state ->
                    onBackdropLoaded(state.painter, loadedBackdropImageBitmap(state.result))
                },
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                colorScheme.background,
                                colorScheme.surfaceVariant.copy(alpha = 0.48f),
                            ),
                        ),
                    ),
            )
        }

        if (heroTrailerSourceUrl != null) {
            HeroTrailerPlayerSurface(
                sourceUrl = heroTrailerSourceUrl,
                sourceAudioUrl = heroTrailerSourceAudioUrl,
                playWhenReady = heroTrailerPlayWhenReady(),
                muted = heroTrailerMuted,
                modifier = artworkModifier.graphicsLayer {
                    alpha = trailerAlpha
                },
                onReady = onHeroTrailerReady,
                onEnded = onHeroTrailerFinished,
                onError = onHeroTrailerFinished,
            )
        }
      }
    }
}

/** The page's colour under the words, at their side and at the bottom; the rest of the picture stays clear. */
private fun Modifier.shadedForWords(page: Color, isRtl: Boolean): Modifier = drawWithContent {
    drawContent()
    drawRect(
        Brush.horizontalGradient(
            0.00f to page.copy(alpha = 0.72f),
            0.35f to page.copy(alpha = 0.50f),
            0.70f to page.copy(alpha = 0f),
            startX = if (isRtl) size.width else 0f,
            endX = if (isRtl) 0f else size.width,
        ),
    )
    drawRect(
        Brush.verticalGradient(
            0.35f to page.copy(alpha = 0f),
            0.70f to page.copy(alpha = 0.45f),
            1.00f to page.copy(alpha = 0.88f),
        ),
    )
}

private fun headerStartFade(width: Float, isRtl: Boolean): Brush = Brush.horizontalGradient(
    colorStops = arrayOf(
        0.00f to Color.Transparent,
        0.18f to Color.Black.copy(alpha = 0.25f),
        0.40f to Color.Black.copy(alpha = 0.85f),
        0.52f to Color.Black,
        1.00f to Color.Black,
    ),
    startX = if (isRtl) width else 0f,
    endX = if (isRtl) 0f else width,
)

@Composable
fun TabletDetailHero(
    meta: MetaDetails,
    showOverview: Boolean,
    showOverallRatings: Boolean,
    isMdbListActive: Boolean,
    ratingOrder: List<String> = emptyList(),
    horizontalPadding: Dp,
    heroTrailerSourceUrl: String?,
    heroTrailerReady: Boolean,
    heroTrailerMuted: Boolean,
    onHeroTrailerMuteToggle: () -> Unit,
    onHeightChanged: (Int) -> Unit,
    actions: (@Composable () -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val space = NuvioTokens.Space
    val trailerAlpha by animateFloatAsState(
        targetValue = if (heroTrailerReady) 1f else 0f,
        animationSpec = tween(durationMillis = NuvioTokens.Motion.sheetEnterMillis),
        label = "tablet_detail_hero_controls_alpha",
    )
    var logoLoadError by remember(meta.id, meta.logo) { mutableStateOf(false) }
    val logoUrl = meta.logo?.takeIf { it.isNotBlank() }
    val isTelevision = LocalIsTelevision.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TabletHeroHeight)
            .onSizeChanged { onHeightChanged(it.height) },
    ) {
        if (isTelevision) {
            // The name in the left corner whatever the language, clear of the words.
            Box(
                modifier = Modifier
                    .align(AbsoluteAlignment.TopLeft)
                    .padding(LocalVerticalBarPadding.current)
                    .absolutePadding(left = horizontalPadding, top = space.s28),
            ) {
                HeroName(
                    meta = meta,
                    logoUrl = logoUrl.takeIf { !logoLoadError },
                    onLogoError = { logoLoadError = true },
                    logoModifier = Modifier.widthIn(max = 280.dp).height(96.dp),
                    alignment = AbsoluteAlignment.TopLeft,
                    maxLines = 2,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(LocalVerticalBarPadding.current)
                .widthIn(max = 860.dp)
                .padding(
                    start = horizontalPadding,
                    end = space.s32,
                    top = TabletHeroTopInset,
                    bottom = space.s40,
                ),
            horizontalArrangement = Arrangement.spacedBy(space.s28),
            verticalAlignment = Alignment.Bottom,
        ) {
          ChosenPoster(meta, width = 170.dp)
          Column(modifier = Modifier.weight(1f)) {
            if (!isTelevision) {
                HeroName(
                    meta = meta,
                    logoUrl = logoUrl.takeIf { !logoLoadError },
                    onLogoError = { logoLoadError = true },
                    logoModifier = Modifier.widthIn(max = 560.dp).height(120.dp),
                    alignment = Alignment.CenterStart,
                    maxLines = 3,
                )
            }
            if (showOverview) {
                Spacer(modifier = Modifier.height(space.s20))
                TabletHeroMetaRow(meta = meta, showImdbRating = showOverallRatings && !isMdbListActive)
                AnimatedVisibility(
                    visible = isMdbListActive && meta.externalRatings.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(space.s12))
                        DetailRatingsRow(
                            ratings = meta.externalRatings,
                            modifier = Modifier.widthIn(max = 520.dp),
                            ratingOrder = ratingOrder,
                        )
                    }
                }
            }
            if (meta.genres.isNotEmpty()) {
                Spacer(modifier = Modifier.height(space.s12))
                Text(
                    text = meta.genres.take(4).joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = NuvioTokens.Type.bodyMd,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = NuvioTokens.LetterSpacing.none,
                    ),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showOverview) {
                val credit = when {
                    meta.director.isNotEmpty() -> stringResource(Res.string.details_director) to meta.director
                    meta.writer.isNotEmpty() -> stringResource(Res.string.details_writer) to meta.writer
                    else -> null
                }
                credit?.let { (label, names) ->
                    Spacer(modifier = Modifier.height(space.s8))
                    MetaLabelValueRow(label = label, value = names.joinToString(", "))
                }
            }
            meta.description?.takeIf { showOverview && it.isNotBlank() }?.let { synopsis ->
                Spacer(modifier = Modifier.height(space.s16))
                ExpandableDescription(
                    text = synopsis,
                    collapsedMaxLines = 4,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = NuvioTokens.Type.bodyLg,
                        lineHeight = NuvioTokens.LineHeight.bodyLg,
                        letterSpacing = NuvioTokens.LetterSpacing.none,
                    ),
                )
            }
            if (actions != null) {
                Spacer(modifier = Modifier.height(space.s28))
                actions()
            }
          }
        }

        if (heroTrailerSourceUrl != null) {
            Surface(
                onClick = onHeroTrailerMuteToggle,
                enabled = heroTrailerReady,
                modifier = Modifier
                    .align(if (isTelevision) AbsoluteAlignment.TopRight else Alignment.TopEnd)
                    .padding(LocalVerticalBarPadding.current)
                    .padding(
                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + space.s8,
                        end = horizontalPadding,
                    )
                    .size(40.dp)
                    .graphicsLayer { alpha = trailerAlpha },
                shape = SignCorner,
                color = colorScheme.surfaceVariant.copy(alpha = 0.82f),
                contentColor = colorScheme.onSurface,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (heroTrailerMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** The title's own lettering, or its name in words when it has none. */
@Composable
private fun HeroName(
    meta: MetaDetails,
    logoUrl: String?,
    onLogoError: () -> Unit,
    logoModifier: Modifier,
    alignment: Alignment,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    if (logoUrl != null) {
        AsyncImage(
            model = logoUrl,
            contentDescription = stringResource(Res.string.detail_logo_content_description, meta.name),
            modifier = logoModifier,
            alignment = alignment,
            contentScale = ContentScale.Fit,
            onError = { onLogoError() },
        )
        return
    }
    Text(
        text = meta.name,
        modifier = modifier,
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = NuvioTokens.Type.displayMd,
            lineHeight = NuvioTokens.LineHeight.displayMd,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = NuvioTokens.LetterSpacing.none,
        ),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun TabletHeroMetaRow(meta: MetaDetails, showImdbRating: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    val seasonCount = remember(meta.videos) {
        meta.videos.mapNotNull { it.season }.filter { it > 0 }.toSet().size
    }
    val metaItems = buildList {
        meta.releaseInfo?.let(::extractReleaseYearForDisplay)?.let { add(it.toString()) }
        if (seasonCount > 0) add(pluralStringResource(Res.plurals.details_season_count, seasonCount, seasonCount))
        formatRuntimeForDisplay(meta.runtime)?.let(::add)
    }
    val validImdbRating = meta.imdbRating
        ?.takeIf { showImdbRating }
        ?.toDoubleOrNull()
        ?.takeIf { it > 0.0 }
        ?.let(::formatOneDecimal)
    val ratingMedia = remember(meta) { meta.ratingReference() }
    val ratingState by rememberRatingState(ratingMedia)
    val itemStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = NuvioTokens.Type.bodyLg,
        fontWeight = FontWeight.Bold,
        letterSpacing = NuvioTokens.LetterSpacing.none,
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s16),
    ) {
        metaItems.forEach { item ->
            Text(
                text = item,
                style = itemStyle,
                color = colorScheme.onBackground,
                maxLines = 1,
            )
        }
        meta.ageRating?.takeIf { it.isNotBlank() }?.let { rating ->
            DetailHeroMetaBadge(text = rating)
        }
        if (validImdbRating != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ImdbRatingSourceLabel(storeTextStyle = itemStyle)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = validImdbRating,
                    style = itemStyle,
                    color = ImdbYellow,
                )
            }
        }
        if (ratingState.isAvailable) {
            DetailRating(
                media = ratingMedia,
                title = meta.name,
                state = ratingState,
            )
        }
    }
}

private val TabletHeroHeight = 660.dp
private val TabletHeroTopInset = 96.dp
private const val BackdropVerticalBias = -0.6f

internal val TabletArtworkBackdropAlignment: Alignment = BiasAlignment(0f, BackdropVerticalBias)

package com.nuvio.app.features.details.components

import com.nuvio.app.core.ui.touchOnly
import androidx.compose.material.icons.rounded.Edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.poster.PosterChoiceRepository
import com.nuvio.app.features.details.posterChoiceKey
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.focusedAlignment
import com.nuvio.app.core.ui.rememberBackdropFocusState
import com.nuvio.app.core.ui.revealAlpha
import com.nuvio.app.core.ui.featherArtwork
import com.nuvio.app.core.ui.heroStretchHeight
import com.nuvio.app.core.ui.heroStretchZoom
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.shownBackground
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import com.nuvio.app.core.ui.LocalVerticalBarPadding
import com.nuvio.app.core.ui.verticalBarWidth

@Composable
fun DetailHero(
    meta: MetaDetails,
    isTablet: Boolean = false,
    scrollOffset: () -> Int = { 0 },
    stretchPx: () -> Float = { 0f },
    contentMaxWidth: Dp = 560.dp,
    onHeightChanged: (Int) -> Unit = {},
    heroTrailerSourceUrl: String? = null,
    heroTrailerSourceAudioUrl: String? = null,
    heroTrailerReady: Boolean = false,
    heroTrailerPlayWhenReady: () -> Boolean = { false },
    heroTrailerMuted: Boolean = true,
    heroGradientColor: Color? = null,
    cinematicBackground: Boolean = false,
    onBackdropLoaded: (Painter, ImageBitmap?) -> Unit = { _, _ -> },
    onHeroTrailerMuteToggle: () -> Unit = {},
    onHeroTrailerReady: () -> Unit = {},
    onHeroTrailerEnded: () -> Unit = {},
    onHeroTrailerError: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
    ) {
        val heroHeight = detailHeroHeight(maxWidth - verticalBarWidth(), isTablet)
        // On a phone the picture keeps its own shape, as a header; the poster row stands below it.
        val pictureHeight = if (isTablet) heroHeight else detailPictureHeight(maxWidth - verticalBarWidth())
        val pictureZoom = if (isTablet) 1.08f else 1f
        val trailerAlpha by animateFloatAsState(
            targetValue = if (heroTrailerReady) 1f else 0f,
            animationSpec = tween(durationMillis = 300),
            label = "detail_hero_trailer_alpha",
        )
        val muteIconSize = if (isTablet) 20.dp else 22.dp
        val heroChromeTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
            8.dp +
            ((40.dp - muteIconSize) / 2)
        val bottomGradientColor = heroGradientColor ?: MaterialTheme.colorScheme.background
        var logoLoadError by remember(meta.id, meta.logo) {
            mutableStateOf(false)
        }
        val logoUrl = meta.logo?.takeIf { it.isNotBlank() }

        val heroBaseHeightPx = with(LocalDensity.current) { heroHeight.roundToPx() }
        LaunchedEffect(heroBaseHeightPx) { onHeightChanged(heroBaseHeightPx) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heroStretchHeight(heroHeight, stretchPx)
                .graphicsLayer {
                    clip = true
                }
                .then(if (cinematicBackground) Modifier else Modifier.background(bottomGradientColor)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .heroStretchHeight(pictureHeight, stretchPx)
                        .then(if (cinematicBackground) Modifier.featherArtwork() else Modifier),
                ) {
                    val imageUrl = meta.shownBackground()
                    if (imageUrl != null) {
                        val backdropFocus = rememberBackdropFocusState(imageUrl)
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = meta.name,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(pictureHeight)
                                .heroStretchZoom(stretchPx)
                                .graphicsLayer {
                                    alpha = backdropFocus.revealAlpha
                                    translationY = scrollOffset() * 0.5f
                                    scaleX = pictureZoom
                                    scaleY = pictureZoom
                                },
                            alignment = backdropFocus.focusedAlignment(
                                if (isTablet) Alignment.TopCenter else Alignment.Center,
                            ),
                            contentScale = ContentScale.Crop,
                            onSuccess = { state ->
                                backdropFocus.onImageLoaded(state.result.image)
                                onBackdropLoaded(
                                    state.painter,
                                    loadedBackdropImageBitmap(state.result),
                                )
                            },
                            onError = { backdropFocus.onImageFailed() },
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface),
                        )
                    }
                    if (heroTrailerSourceUrl != null) {
                        HeroTrailerPlayerSurface(
                            sourceUrl = heroTrailerSourceUrl,
                            sourceAudioUrl = heroTrailerSourceAudioUrl,
                            playWhenReady = heroTrailerPlayWhenReady(),
                            muted = heroTrailerMuted,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(pictureHeight)
                                .heroStretchZoom(stretchPx)
                                .graphicsLayer {
                                    alpha = trailerAlpha
                                    translationY = scrollOffset() * 0.5f
                                    scaleX = pictureZoom
                                    scaleY = pictureZoom
                                },
                            onReady = onHeroTrailerReady,
                            onEnded = onHeroTrailerEnded,
                            onError = onHeroTrailerError,
                        )
                    }
                }
                if (heroTrailerSourceUrl != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .touchOnly()
                            .clickable(
                                enabled = heroTrailerReady,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onHeroTrailerMuteToggle,
                            ),
                    )
                    AnimatedContent(
                        targetState = heroTrailerMuted,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(LocalVerticalBarPadding.current)
                            .padding(
                                top = heroChromeTopPadding,
                                end = if (isTablet) 32.dp else 22.dp,
                            )
                            .graphicsLayer {
                                alpha = trailerAlpha * 0.72f
                            },
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(120)) + scaleIn(
                                initialScale = 0.82f,
                                animationSpec = tween(160),
                            )) togetherWith (fadeOut(animationSpec = tween(90)) + scaleOut(
                                targetScale = 1.12f,
                                animationSpec = tween(100),
                            ))
                        },
                        label = "detail_hero_trailer_mute_icon",
                    ) { muted ->
                        Icon(
                            imageVector = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(muteIconSize),
                        )
                    }
                }

                if (!cinematicBackground) {
                    // The picture melts into the one page colour behind the words.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .heroStretchHeight(pictureHeight, stretchPx)
                            .background(
                                Brush.verticalGradient(
                                    colorStops = if (isTablet) {
                                        arrayOf(
                                            0.00f to bottomGradientColor.copy(alpha = 0.20f),
                                            0.30f to bottomGradientColor.copy(alpha = 0.10f),
                                            0.55f to bottomGradientColor.copy(alpha = 0.45f),
                                            0.78f to bottomGradientColor.copy(alpha = 0.90f),
                                            0.92f to bottomGradientColor,
                                            1.00f to bottomGradientColor,
                                        )
                                    } else {
                                        arrayOf(
                                            0.00f to bottomGradientColor.copy(alpha = 0.30f),
                                            0.28f to Color.Transparent,
                                            0.62f to Color.Transparent,
                                            1.00f to bottomGradientColor,
                                        )
                                    },
                                ),
                            ),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(LocalVerticalBarPadding.current)
                        .padding(horizontal = if (isTablet) 32.dp else 18.dp)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isTablet) 28.dp else 16.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val posterChoices by remember {
                        PosterChoiceRepository.ensureLoaded()
                        PosterChoiceRepository.choices
                    }.collectAsStateWithLifecycle()
                    var showPosterPicker by remember(meta.id) { mutableStateOf(false) }
                    val poster = posterChoices[meta.posterChoiceKey()]?.url ?: meta.poster
                    poster?.takeIf { it.isNotBlank() }?.let { posterUrl ->
                        Box(
                            modifier = Modifier
                                .width(if (isTablet) 140.dp else 112.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    onClickLabel = stringResource(Res.string.poster_picker_title),
                                    onClick = { showPosterPicker = true },
                                ),
                        ) {
                            AsyncImage(
                                model = posterUrl,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(24.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                    .padding(5.dp),
                            )
                        }
                    }
                    if (showPosterPicker) {
                        PosterPickerSheet(meta = meta, onDismiss = { showPosterPicker = false })
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        if (logoUrl != null && !logoLoadError) {
                            AsyncImage(
                                model = logoUrl,
                                contentDescription = stringResource(Res.string.detail_logo_content_description, meta.name),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 360.dp)
                                    .height(if (isTablet) 96.dp else 84.dp),
                                alignment = Alignment.CenterStart,
                                contentScale = ContentScale.Fit,
                                onError = { logoLoadError = true },
                            )
                        } else {
                            Text(
                                text = meta.name,
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (meta.genres.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = meta.genres.take(3).joinToString(" \u2022 "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun detailHeroHeight(maxWidth: Dp, isTablet: Boolean): Dp =
    if (!isTablet) {
        detailPictureHeight(maxWidth) + 128.dp
    } else {
        (maxWidth * 0.42f).coerceIn(300.dp, 420.dp)
    }

/** Backgrounds are drawn wide, sixteen by nine. */
private fun detailPictureHeight(maxWidth: Dp): Dp = (maxWidth * (9f / 16f)).coerceAtMost(420.dp)

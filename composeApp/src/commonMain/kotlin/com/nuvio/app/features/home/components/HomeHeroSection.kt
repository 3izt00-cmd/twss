package com.nuvio.app.features.home.components

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.nuvio.app.core.ui.meltsInto
import com.nuvio.app.core.ui.LocalIsTelevision
import com.nuvio.app.core.ui.touchOnly
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.clipToBounds
import com.nuvio.app.core.ui.BubbleTail
import com.nuvio.app.core.ui.OfficePlayIcon
import com.nuvio.app.core.ui.SmileSign
import com.nuvio.app.core.ui.SpeechBubbleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.focusedAlignment
import com.nuvio.app.core.ui.rememberBackdropFocusState
import com.nuvio.app.core.ui.revealAlpha
import com.nuvio.app.core.ui.heroStretchHeight
import com.nuvio.app.core.ui.ScreenActivityEffect
import com.nuvio.app.core.ui.centeredVerticalBarPadding
import com.nuvio.app.core.ui.withVerticalBar
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private const val HERO_BACKGROUND_PARALLAX = 0.055f
private const val HERO_BACKGROUND_SCALE = 1.14f
private const val HERO_CONTENT_PARALLAX = 0.18f
private const val HERO_MAX_PAGE_MARKS = 12
private val HERO_TABLET_MENU_SPACE = 64.dp
private const val HERO_OVERVIEW_LINES = 2
private val HERO_BUTTON_HEIGHT = 54.dp
private const val HERO_SWIPE_THRESHOLD_FRACTION = 0.16f
private const val HERO_SWIPE_VELOCITY_THRESHOLD = 300f
private const val HERO_AUTO_SCROLL_INTERVAL_MS = 8_000L
private const val MOBILE_HERO_VIEWPORT_RATIO = 0.82f
private const val MOBILE_HERO_MIN_HEIGHT_DP = 360f
private const val MOBILE_HERO_MAX_HEIGHT_DP = 760f

internal data class HomeHeroLayout(
    val isTablet: Boolean,
    val heroHeight: Dp,
    val contentMaxWidth: Dp,
    val contentWidthFraction: Float,
    val contentHorizontalPadding: Dp,
    val contentVerticalPadding: Dp,
    val bottomFadeHeight: Dp,
    val logoWidthFraction: Float,
)

@Composable
fun HomeHeroSection(
    items: List<MetaPreview>,
    modifier: Modifier = Modifier,
    viewportHeight: Dp? = null,
    mobileBelowSectionHeightHint: Dp? = null,
    listState: LazyListState? = null,
    stretchPx: () -> Float = { 0f },
    showImdbRating: Boolean = true,
    showMdbListRatings: Boolean = false,
    ratingOrder: List<String> = emptyList(),
    onItemClick: ((MetaPreview) -> Unit)? = null,
) {
    if (items.isEmpty()) return

    val pagerState = key(items.size) {
        rememberPagerState(
            initialPage = if (items.size > 1) {
                Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2) % items.size
            } else {
                0
            },
            pageCount = { if (items.size > 1) Int.MAX_VALUE else 1 },
        )
    }
    val coroutineScope = rememberCoroutineScope()
    val autoScrollPage = pagerState.settledPage
    val isTelevision = LocalIsTelevision.current

    LaunchedEffect(pagerState) {
        pagerState.scrollToPage(pagerState.currentPage)
    }

    ScreenActivityEffect(pagerState) { active ->
        if (!active) {
            pagerState.stopScroll(MutatePriority.PreventUserInput)
            pagerState.scrollToPage(pagerState.currentPage)
        }
    }

    ScreenActivityEffect(autoScrollPage, items.size) { active ->
        if (!active || items.size <= 1) return@ScreenActivityEffect
        delay(HERO_AUTO_SCROLL_INTERVAL_MS)
        while (pagerState.isScrollInProgress) {
            delay(100L)
        }

        val nextPage = pagerState.currentPage + 1
        if (isTelevision) pagerState.scrollToPage(nextPage) else pagerState.animateScrollToPage(nextPage)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .homeHeroPagerGesture(
                pagerState = pagerState,
                itemCount = items.size,
                coroutineScope = coroutineScope,
            )
            .clip(RoundedCornerShape(0.dp)),
    ) {
        val layout = homeHeroLayout(
            maxWidthDp = maxWidth.value,
            viewportHeightDp = viewportHeight?.value,
            mobileBelowSectionHeightHintDp = mobileBelowSectionHeightHint?.value,
        ).forScreen()
        val heroWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val currentPage = pagerState.currentPage
        // The neighbours stay ready beside the current page. How far each one has moved is read
        // while drawing, so a swipe moves layers without rebuilding the page on every frame.
        val layers = remember(currentPage, items.size) {
            // Nothing is swiped on a television, so only the next one waits there.
            (if (isTelevision) listOf(currentPage + 1, currentPage) else listOf(currentPage - 1, currentPage + 1, currentPage))
                .filter { it in 0 until pagerState.pageCount }
                .map { page -> HeroPageLayer(page = page, itemIndex = page % items.size) }
        }
        val currentItem = items[currentPage % items.size]

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heroStretchHeight(layout.heroHeight, stretchPx),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = false,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.01f },
            ) {
                Box(modifier = Modifier.fillMaxSize())
            }

            val openCurrent = Modifier.touchOnly().clickable(
                enabled = onItemClick != null,
                onClickLabel = stringResource(Res.string.home_view_details),
            ) {
                onItemClick?.invoke(currentItem)
            }
            val picture: @Composable (Modifier) -> Unit = { pictureModifier ->
                HeroPicture(
                    items = items,
                    layers = layers,
                    pagerState = pagerState,
                    isTablet = layout.isTablet,
                    widthPx = heroWidthPx,
                    modifier = pictureModifier.then(openCurrent),
                )
            }
            val words: @Composable (Modifier) -> Unit = { wordsModifier ->
                Box(
                    modifier = wordsModifier.then(openCurrent),
                    contentAlignment = if (layout.isTablet) Alignment.BottomStart else Alignment.BottomCenter,
                ) {
                    layers.forEach { layer ->
                        val item = items[layer.itemIndex]
                        key(layer.page) {
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        val offset = heroPageOffset(pagerState, layer.page)
                                        alpha = heroPageVisibility(offset)
                                        translationX = -offset * heroWidthPx * HERO_CONTENT_PARALLAX
                                    }
                                    .then(
                                        if (layer.page == currentPage) Modifier else Modifier.clearAndSetSemantics {},
                                    ),
                            ) {
                                HeroContentBlock(
                                    item = item,
                                    layout = layout,
                                    showImdbRating = showImdbRating,
                                    showMdbListRatings = showMdbListRatings,
                                    ratingOrder = ratingOrder,
                                )
                            }
                        }
                    }
                }
            }
            val controls: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onItemClick != null) {
                        HeroDetailsButton(onClick = { onItemClick(currentItem) })
                    }
                    if (items.size > 1) {
                        HeroPageMarks(
                            itemCount = items.size,
                            activeIndex = currentPage % items.size,
                            onSelect = { index ->
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        heroPageForItem(pagerState.currentPage, index, items.size),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            // The whole picture goes from edge to edge and melts into the page, where the words are.
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val page = MaterialTheme.colorScheme.background
            if (layout.isTablet) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HeroPicture(
                        items = items,
                        layers = layers,
                        pagerState = pagerState,
                        isTablet = true,
                        widthPx = heroWidthPx,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxHeight()
                            .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                            .meltsInto(page, sideways = true, isRtl = isRtl)
                            .then(openCurrent),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxHeight()
                            .fillMaxWidth(0.46f)
                            .statusBarsPadding()
                            .padding(PaddingValues(start = layout.contentHorizontalPadding).withVerticalBar())
                            .padding(top = HERO_TABLET_MENU_SPACE, bottom = layout.contentVerticalPadding),
                    ) {
                        words(Modifier.fillMaxWidth().weight(1f).clipToBounds())
                        Spacer(modifier = Modifier.height(12.dp))
                        controls()
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    picture(Modifier.fillMaxSize().sinksInto(page))
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(vertical = layout.contentVerticalPadding)
                            .padding(centeredVerticalBarPadding(layout.contentHorizontalPadding)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        words(Modifier.fillMaxWidth().widthIn(max = layout.contentMaxWidth))
                        if (items.size > 1) {
                            HeroDots(
                                itemCount = items.size,
                                activeIndex = currentPage % items.size,
                                modifier = Modifier.padding(top = 18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroPicture(
    items: List<MetaPreview>,
    layers: List<HeroPageLayer>,
    pagerState: PagerState,
    isTablet: Boolean,
    widthPx: Float,
    modifier: Modifier,
) {
    // Looking for the best crop costs a television too much, and there the picture is not cropped.
    val isTelevision = LocalIsTelevision.current
    Box(
        modifier = modifier
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        layers.forEach { layer ->
            key(layer.page) {
                val imageUrl = items[layer.itemIndex].banner ?: items[layer.itemIndex].poster
                val backdropFocus = if (isTelevision) null else rememberBackdropFocusState(imageUrl)
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val offset = heroPageOffset(pagerState, layer.page)
                            alpha = heroPageVisibility(offset) * (backdropFocus?.revealAlpha ?: 1f)
                            translationX = -offset * widthPx * HERO_BACKGROUND_PARALLAX
                            // Whole while it stands still; only a moving picture grows to cover its own shift.
                            val growth = 1f + (HERO_BACKGROUND_SCALE - 1f) * abs(offset).coerceIn(0f, 1f)
                            scaleX = growth
                            scaleY = growth
                        },
                    alignment = (if (isTablet) Alignment.TopCenter else Alignment.Center)
                        .let { backdropFocus?.focusedAlignment(it) ?: it },
                    contentScale = ContentScale.Crop,
                    onSuccess = { state -> backdropFocus?.onImageLoaded(state.result.image) },
                    onError = { backdropFocus?.onImageFailed() },
                )
            }
        }
    }
}

/** The speech bubble button from the sign. */
@Composable
private fun HeroDetailsButton(onClick: () -> Unit) {
    val bubble = remember { SpeechBubbleShape(BubbleTail.Bottom, radius = 14.dp) }
    val content = MaterialTheme.colorScheme.onPrimary
    Row(
        modifier = Modifier
            .height(HERO_BUTTON_HEIGHT)
            .clip(bubble)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 22.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OfficePlayIcon(content)
        Text(
            text = stringResource(Res.string.home_view_details),
            style = MaterialTheme.typography.titleSmall,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun HeroPageMarks(
    itemCount: Int,
    activeIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(itemCount) { index ->
            if (index == activeIndex) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = (index + 1).toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            } else if (itemCount <= HERO_MAX_PAGE_MARKS) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onSelect(index) },
                )
            }
        }
    }
}

/** Where the page stands among the others; the picture itself is what gets swiped. */
@Composable
private fun HeroDots(itemCount: Int, activeIndex: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(itemCount.coerceAtMost(HERO_MAX_PAGE_MARKS)) { index ->
            val isActive = index == activeIndex.coerceAtMost(HERO_MAX_PAGE_MARKS - 1)
            val width by animateDpAsState(if (isActive) 28.dp else 8.dp)
            Box(
                modifier = Modifier
                    .size(width = width, height = 8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = if (isActive) 1f else 0.45f)),
            )
        }
    }
}

/** The picture fills the screen from the top and darkens slowly, so the words read on any picture. */
private fun Modifier.sinksInto(page: Color): Modifier = drawWithContent {
    drawContent()
    drawRect(
        Brush.verticalGradient(
            0.00f to page.copy(alpha = 0.30f),
            0.14f to page.copy(alpha = 0f),
            0.40f to page.copy(alpha = 0.06f),
            0.62f to page.copy(alpha = 0.62f),
            0.80f to page.copy(alpha = 0.92f),
            1.00f to page,
        ),
    )
}

private data class HeroPageLayer(
    val page: Int,
    val itemIndex: Int,
)

private fun heroPageVisibility(offset: Float): Float = (1f - abs(offset)).coerceIn(0f, 1f)

private fun heroPageOffset(
    pagerState: PagerState,
    page: Int,
): Float = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction

internal fun heroPageForItem(currentPage: Int, itemIndex: Int, itemCount: Int): Int {
    val page = currentPage.toLong() - currentPage % itemCount + itemIndex
    return listOf(page - itemCount, page, page + itemCount)
        .filter { it in 0L until Int.MAX_VALUE.toLong() }
        .minBy { abs(it - currentPage) }
        .toInt()
}

@Composable
fun HomeHeroReservedSpace(
    modifier: Modifier = Modifier,
    viewportHeight: Dp? = null,
    mobileBelowSectionHeightHint: Dp? = null,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp)),
    ) {
        val layout = homeHeroLayout(
            maxWidthDp = maxWidth.value,
            viewportHeightDp = viewportHeight?.value,
            mobileBelowSectionHeightHintDp = mobileBelowSectionHeightHint?.value,
        ).forScreen()

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(layout.heroHeight),
        )
    }
}

@Composable
private fun HeroContentBlock(
    item: MetaPreview,
    layout: HomeHeroLayout,
    showImdbRating: Boolean,
    showMdbListRatings: Boolean,
    ratingOrder: List<String>,
) {
    var logoLoadError by remember(item.type, item.id, item.logo) {
        mutableStateOf(false)
    }
    val logoUrl = item.logo?.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (layout.isTablet) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        if (logoUrl != null && !logoLoadError) {
            AsyncImage(
                model = logoUrl,
                contentDescription = item.name,
                modifier = Modifier
                    .fillMaxWidth(layout.logoWidthFraction)
                    .aspectRatio(2.6f),
                alignment = if (layout.isTablet) Alignment.CenterStart else Alignment.Center,
                contentScale = ContentScale.Fit,
                onError = { logoLoadError = true },
            )
        } else {
            Text(
                text = item.name,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Black,
                textAlign = if (layout.isTablet) TextAlign.Start else TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        HomeHeroMetaRows(
            item = item,
            isTablet = layout.isTablet,
            showImdbRating = showImdbRating,
            showMdbListRatings = showMdbListRatings,
            ratingOrder = ratingOrder,
        )
        item.description?.trim()?.takeIf { !layout.isTablet && it.isNotEmpty() }?.let { overview ->
            Text(
                text = overview,
                modifier = Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.66f),
                textAlign = TextAlign.Center,
                maxLines = HERO_OVERVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun HomeHeroLayout.forScreen(): HomeHeroLayout =
    if (LocalIsTelevision.current) copy(heroHeight = 470.dp) else this

internal fun homeHeroLayout(
    maxWidthDp: Float,
    viewportHeightDp: Float? = null,
    mobileBelowSectionHeightHintDp: Float? = null,
): HomeHeroLayout =
    when {
        maxWidthDp >= 1200f -> HomeHeroLayout(
            isTablet = true,
            heroHeight = (maxWidthDp * 0.42f).dp.coerceIn(360.dp, 440.dp),
            contentMaxWidth = 640.dp,
            contentWidthFraction = 0.56f,
            contentHorizontalPadding = 56.dp,
            contentVerticalPadding = 22.dp,
            bottomFadeHeight = 190.dp,
            logoWidthFraction = 0.58f,
        )
        maxWidthDp >= 840f -> HomeHeroLayout(
            isTablet = true,
            heroHeight = (maxWidthDp * 0.46f).dp.coerceIn(340.dp, 420.dp),
            contentMaxWidth = 560.dp,
            contentWidthFraction = 0.62f,
            contentHorizontalPadding = 40.dp,
            contentVerticalPadding = 20.dp,
            bottomFadeHeight = 180.dp,
            logoWidthFraction = 0.56f,
        )
        maxWidthDp >= 600f -> HomeHeroLayout(
            isTablet = true,
            heroHeight = (maxWidthDp * 0.58f).dp.coerceIn(320.dp, 380.dp),
            contentMaxWidth = 520.dp,
            contentWidthFraction = 0.72f,
            contentHorizontalPadding = 32.dp,
            contentVerticalPadding = 18.dp,
            bottomFadeHeight = 170.dp,
            logoWidthFraction = 0.54f,
        )
        else -> HomeHeroLayout(
            isTablet = false,
            heroHeight = mobileHeroHeight(
                maxWidthDp = maxWidthDp,
                viewportHeightDp = viewportHeightDp,
                mobileBelowSectionHeightHintDp = mobileBelowSectionHeightHintDp,
            ),
            contentMaxWidth = 480.dp,
            contentWidthFraction = 1f,
            contentHorizontalPadding = 24.dp,
            contentVerticalPadding = 16.dp,
            bottomFadeHeight = 220.dp,
            logoWidthFraction = 0.62f,
        )
    }

private fun mobileHeroHeight(
    maxWidthDp: Float,
    viewportHeightDp: Float?,
    mobileBelowSectionHeightHintDp: Float?,
): Dp {
    val viewportDrivenHeight = viewportHeightDp?.let { (it * MOBILE_HERO_VIEWPORT_RATIO).dp }
    val widthFallbackHeight = (maxWidthDp * 1.16f).dp
    val baseHeight = if (mobileBelowSectionHeightHintDp == null) {
        viewportDrivenHeight?.coerceAtMost(widthFallbackHeight) ?: widthFallbackHeight
    } else {
        viewportDrivenHeight ?: widthFallbackHeight
    }

    val maxAllowedFromViewportDp = if (viewportHeightDp != null && mobileBelowSectionHeightHintDp != null) {
        viewportHeightDp - mobileBelowSectionHeightHintDp
    } else {
        null
    }
    val cappedHeight = if (maxAllowedFromViewportDp != null) {
        val maxAllowedFromViewport = maxAllowedFromViewportDp.dp
        baseHeight.coerceAtMost(maxAllowedFromViewport)
    } else {
        baseHeight
    }
    val minHeight = if (maxAllowedFromViewportDp != null) {
        minOf(MOBILE_HERO_MIN_HEIGHT_DP, maxAllowedFromViewportDp.coerceAtLeast(0f)).dp
    } else {
        MOBILE_HERO_MIN_HEIGHT_DP.dp
    }

    return cappedHeight.coerceIn(minHeight, MOBILE_HERO_MAX_HEIGHT_DP.dp)
}

private fun Modifier.homeHeroPagerGesture(
    pagerState: PagerState,
    itemCount: Int,
    coroutineScope: CoroutineScope,
): Modifier {
    if (itemCount <= 1) return this

    return pointerInput(pagerState, itemCount) {
        awaitEachGesture {
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            val widthPx = size.width.toFloat().takeIf { it > 0f } ?: return@awaitEachGesture
            val velocityTracker = VelocityTracker().apply {
                addPosition(down.uptimeMillis, down.position)
            }
            val startPage = pagerState.currentPage
            var totalDx = 0f
            var totalDy = 0f
            var dragging = false

            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                velocityTracker.addPosition(change.uptimeMillis, change.position)

                if (!change.pressed) {
                    if (dragging) {
                        val targetPage = resolveHeroTargetPage(
                            startPage = startPage,
                            pageCount = pagerState.pageCount,
                            totalDx = totalDx,
                            velocityX = velocityTracker.calculateVelocity().x,
                            widthPx = widthPx,
                        )
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(targetPage)
                        }
                    }
                    break
                }

                val delta = change.position - change.previousPosition
                totalDx += delta.x
                totalDy += delta.y

                if (!dragging) {
                    val horizontalDrag =
                        abs(totalDx) > viewConfiguration.touchSlop && abs(totalDx) > abs(totalDy)
                    val verticalDrag =
                        abs(totalDy) > viewConfiguration.touchSlop && abs(totalDy) > abs(totalDx)

                    when {
                        verticalDrag -> break
                        horizontalDrag -> dragging = true
                        else -> continue
                    }
                }

                pagerState.dispatchRawDelta(-delta.x)
                change.consume()
            }
        }
    }
}

private fun resolveHeroTargetPage(
    startPage: Int,
    pageCount: Int,
    totalDx: Float,
    velocityX: Float,
    widthPx: Float,
): Int {
    val thresholdPassed = abs(totalDx) > widthPx * HERO_SWIPE_THRESHOLD_FRACTION ||
        abs(velocityX) > HERO_SWIPE_VELOCITY_THRESHOLD
    if (!thresholdPassed) return startPage

    val currentPage = startPage.coerceIn(0, pageCount - 1)
    return when {
        totalDx > 0f -> (currentPage - 1).coerceAtLeast(0)
        totalDx < 0f -> (currentPage + 1).coerceAtMost(pageCount - 1)
        else -> currentPage
    }
}

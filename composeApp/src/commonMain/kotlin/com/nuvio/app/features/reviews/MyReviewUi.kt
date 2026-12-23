package com.nuvio.app.features.reviews

import nuvio.composeapp.generated.resources.social_top_add
import nuvio.composeapp.generated.resources.social_top_in
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import com.nuvio.app.features.social.SocialRepository
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.takesRemote
import com.nuvio.app.core.ui.LocalIsTelevision
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.format.formatReleaseDateForDisplay
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtonStyle
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.components.RatingStars
import com.nuvio.app.features.social.SocialTitleCard
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_delete
import nuvio.composeapp.generated.resources.action_save
import nuvio.composeapp.generated.resources.my_review_empty
import nuvio.composeapp.generated.resources.my_review_like
import nuvio.composeapp.generated.resources.my_review_placeholder
import nuvio.composeapp.generated.resources.my_review_title
import nuvio.composeapp.generated.resources.my_reviews_none
import nuvio.composeapp.generated.resources.my_reviews_title
import org.jetbrains.compose.resources.stringResource

/** The viewer's own review on a title page, and under it what friends thought. */
@Composable
internal fun MyReviewCard(meta: MetaDetails, modifier: Modifier = Modifier) {
    // A television keeps the page for the film; these open on their own from the button by "play".
    if (LocalIsTelevision.current) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OwnReviewCard(meta)
        SocialTitleCard(meta)
    }
}

/** On a television: the review, Letterboxd and the top four, in a list of their own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyReviewButton(meta: MetaDetails, modifier: Modifier = Modifier) {
    var isOpen by remember(meta.id) { mutableStateOf(false) }
    Text(
        text = stringResource(Res.string.my_review_title),
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { isOpen = true }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (!isOpen) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val top by remember {
        SocialRepository.ensureLoaded()
        SocialRepository.state
    }.collectAsStateWithLifecycle()
    NuvioModalBottomSheet(
        onDismissRequest = { scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = { isOpen = false }) } },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .takesRemote()
                .padding(horizontal = 24.dp)
                .padding(bottom = nuvioSafeBottomPadding(20.dp)),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OwnReviewCard(meta)
            NuvioPrimaryButton(
                text = stringResource(
                    if (top.top.any { it.isFor(meta.id, meta.type) }) Res.string.social_top_in else Res.string.social_top_add,
                ),
                onClick = {
                    SocialRepository.toggleTop(
                        MyReview(id = meta.id, type = meta.type, name = meta.name, poster = meta.poster, releaseInfo = meta.releaseInfo),
                    )
                },
            )
        }
    }
}

/** The viewer's own stars and words. Tapping it opens the editor. */
@Composable
private fun OwnReviewCard(meta: MetaDetails, modifier: Modifier = Modifier) {
    val reviews by remember {
        MyReviewsRepository.ensureLoaded()
        MyReviewsRepository.reviews
    }.collectAsStateWithLifecycle()
    val review = remember(reviews, meta.id, meta.type) { reviews.firstOrNull { it.isFor(meta.id, meta.type) } }
    var editing by remember(meta.id) { mutableStateOf(false) }

    // Films are rated on Letterboxd; it has no place for most series, so those keep a review here.
    if (meta.isOnLetterboxd) {
        LetterboxdCard(meta = meta, modifier = modifier)
        return
    }

    NuvioSurfaceCard(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { editing = true },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.my_review_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (review == null) {
            Text(
                text = stringResource(Res.string.my_review_empty),
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ReviewMarks(review = review, modifier = Modifier.padding(top = 8.dp))
            if (review.text.isNotBlank()) {
                Text(
                    text = review.text,
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    if (editing) {
        MyReviewEditorSheet(meta = meta, review = review, onDismiss = { editing = false })
    }
}

/** Everything the viewer has reviewed, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyReviewsSheet(onOpen: (MyReview) -> Unit, onDismiss: () -> Unit) {
    val reviews by remember {
        MyReviewsRepository.ensureLoaded()
        MyReviewsRepository.reviews
    }.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) }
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
                text = stringResource(Res.string.my_reviews_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (reviews.isEmpty()) {
                Text(
                    text = stringResource(Res.string.my_reviews_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items = reviews, key = { "${it.type}:${it.id}" }) { review ->
                    ReviewRow(
                        review = review,
                        onClick = {
                            onDismiss()
                            onOpen(review)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(review: MyReview, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = review.poster,
            contentDescription = null,
            modifier = Modifier.width(64.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = review.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ReviewMarks(review = review)
            if (review.text.isNotBlank()) {
                Text(
                    text = review.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun ReviewMarks(review: MyReview, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (review.rating > 0) SmallStars(rating = review.rating)
        if (review.liked) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = stringResource(Res.string.my_review_like),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
            )
        }
        if (review.date.isNotBlank()) {
            Text(
                text = formatReleaseDateForDisplay(review.date),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SmallStars(rating: Int, starSize: Dp = 18.dp) {
    Row {
        repeat(rating / 2) {
            Icon(Icons.Rounded.Star, null, Modifier.size(starSize), MaterialTheme.colorScheme.primary)
        }
        if (rating % 2 == 1) {
            Icon(Icons.Rounded.StarHalf, null, Modifier.size(starSize), MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyReviewEditorSheet(meta: MetaDetails, review: MyReview?, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var rating by rememberSaveable(meta.id) { mutableIntStateOf(review?.rating ?: 0) }
    var liked by rememberSaveable(meta.id) { mutableStateOf(review?.liked ?: false) }
    var text by rememberSaveable(meta.id) { mutableStateOf(review?.text.orEmpty()) }
    val close: () -> Unit = {
        scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) }
    }

    NuvioModalBottomSheet(onDismissRequest = close, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = nuvioSafeBottomPadding(16.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = meta.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RatingStars(value = rating, onValueChange = { rating = it }, starSize = 40.dp)
                IconButton(onClick = { liked = !liked }) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(Res.string.my_review_like),
                            tint = if (liked) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 10,
                shape = RoundedCornerShape(12.dp),
                placeholder = { Text(stringResource(Res.string.my_review_placeholder)) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (review != null) {
                    DialogButton(
                        text = stringResource(Res.string.action_delete),
                        onClick = {
                            MyReviewsRepository.delete(meta.id, meta.type)
                            close()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                DialogButton(
                    text = stringResource(Res.string.action_save),
                    onClick = {
                        MyReviewsRepository.save(meta = meta, rating = rating, liked = liked, text = text)
                        close()
                    },
                    modifier = Modifier.weight(1f),
                    style = DialogButtonStyle.Primary,
                    enabled = rating > 0 || liked || text.isNotBlank(),
                )
            }
        }
    }
}

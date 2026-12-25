package com.nuvio.app.features.social

import com.nuvio.app.features.tmdb.TmdbMetadataService
import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.reviews.MyReview
import com.nuvio.app.features.reviews.MyReviewsRepository
import com.nuvio.app.features.reviews.ReviewMarks
import com.nuvio.app.features.reviews.isFor
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private const val NEWEST_SHOWN = 60
private const val TALKS_SHOWN = 8
private const val LOOK_AGAIN_MS = 61_000L

internal sealed interface SocialView {
    data object Everyone : SocialView
    data object PickTop : SocialView
    data class One(val name: String) : SocialView
    data class Chat(val name: String) : SocialView
}

/** Friends, their reviews and the top four. [onOpen] is absent where a title cannot be opened from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SocialSheet(
    onOpen: ((MyReview) -> Unit)?,
    start: SocialView = SocialView.Everyone,
    onDismiss: () -> Unit,
) {
    val state = rememberSocialState()
    var view by remember { mutableStateOf(start) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val open: ((MyReview) -> Unit)? = onOpen?.let { action ->
        { title ->
            onDismiss()
            action(title)
        }
    }

    NuvioModalBottomSheet(
        onDismissRequest = { scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) } },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = nuvioSafeBottomPadding(16.dp)),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val shown = view
            when {
                shown is SocialView.PickTop -> {
                    Heading(
                        stringResource(Res.string.social_pick_top),
                        onBack = { if (start == SocialView.PickTop) onDismiss() else view = SocialView.Everyone },
                    )
                    TopPicker(state)
                }
                state.name == null -> {
                    Heading(stringResource(Res.string.social_title))
                    EnterForm(state)
                }
                shown is SocialView.One -> {
                    val friend = state.friends.firstOrNull { it.name == shown.name }
                    if (friend == null) {
                        LaunchedEffect(Unit) { view = SocialView.Everyone }
                    } else {
                        FriendPage(state, friend, open, onChat = { view = SocialView.Chat(friend.name) }, onBack = { view = SocialView.Everyone })
                    }
                }
                shown is SocialView.Chat -> {
                    if (state.friends.none { it.name == shown.name }) {
                        LaunchedEffect(Unit) { view = SocialView.Everyone }
                    } else {
                        Heading("@${shown.name}", onBack = { view = SocialView.One(shown.name) })
                        ChatPage(shown.name)
                    }
                }
                else -> Everyone(state, open, onView = { view = it })
            }
        }
    }
}

@Composable
internal fun rememberSocialState(): SocialState {
    val state by remember {
        SocialRepository.ensureLoaded()
        SocialRepository.state
    }.collectAsStateWithLifecycle()
    // Whoever keeps the page open sees the answers come in.
    LaunchedEffect(state.name) {
        while (true) {
            SocialRepository.refresh()
            delay(LOOK_AGAIN_MS)
        }
    }
    return state
}

@Composable
private fun Everyone(state: SocialState, onOpen: ((MyReview) -> Unit)?, onView: (SocialView) -> Unit) {
    val newest = remember(state.friends) {
        state.friends.flatMap { friend -> friend.page?.reviews.orEmpty().map { friend.name to it } }
            .distinctBy { (name, review) -> Triple(name, review.type, review.id) }
            .sortedByDescending { it.second.date }
            .take(NEWEST_SHOWN)
    }
    val talks = remember(state.talk) { state.talk.titles(TALKS_SHOWN) }
    val chats by SocialChat.state.collectAsStateWithLifecycle()
    var typed by remember { mutableStateOf("") }
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(key = "me") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Initial(state.name.orEmpty(), 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "@${state.name}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Note(stringResource(Res.string.social_give_name))
                    }
                    TextButton(onClick = SocialRepository::leave) { Text(stringResource(Res.string.social_leave)) }
                }
                TopFour(
                    titles = state.top,
                    label = stringResource(Res.string.social_my_top),
                    onTitle = onOpen,
                    onEmpty = { onView(SocialView.PickTop) },
                    onRemove = SocialRepository::toggleTop,
                )
            }
        }
        item(key = "add") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NuvioInputField(
                    value = typed,
                    onValueChange = {
                        typed = it.take(24)
                        SocialRepository.forgetProblem()
                    },
                    placeholder = stringResource(Res.string.social_friend_name),
                    trailingContent = {
                        TextButton(
                            enabled = !state.isBusy && typed.trim().length >= 2,
                            onClick = {
                                SocialRepository.ask(typed)
                                typed = ""
                            },
                        ) { Text(stringResource(Res.string.social_add)) }
                    },
                )
                ProblemText(state.problem)
            }
        }
        items(state.asked, key = { "asked:$it" }) { name ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.social_wants_you, name),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(enabled = !state.isBusy, onClick = { SocialRepository.ask(name) }) {
                    Text(stringResource(Res.string.social_accept))
                }
                TextButton(enabled = !state.isBusy, onClick = { SocialRepository.remove(name) }) {
                    Text(stringResource(Res.string.social_decline), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (state.friends.isEmpty()) {
            item(key = "none") { Note(stringResource(Res.string.social_no_friends)) }
        } else {
            item(key = "friends") { Heading(stringResource(Res.string.social_friends)) }
            items(state.friends, key = { "friend:${it.name}" }) { friend ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onView(SocialView.One(friend.name)) }
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Initial(friend.name, 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "@${friend.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Note(stringResource(Res.string.social_review_count, friend.page?.reviews?.size ?: 0))
                    }
                    UnreadMark(chats.unreadFrom(friend.name))
                    IconButton(onClick = { onView(SocialView.Chat(friend.name)) }) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = stringResource(Res.string.social_chat),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        item(key = "watched") { WatchedSwitch(state) }
        if (talks.isNotEmpty()) {
            item(key = "talks") { Heading(stringResource(Res.string.social_talks)) }
            items(talks, key = { "talk:${it.type}:${it.id}" }) { title ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TitleReview(title, by = null, onOpen = onOpen)
                    Talk(state, title)
                }
            }
        }
        if (newest.isNotEmpty()) {
            item(key = "newest") { Heading(stringResource(Res.string.social_newest)) }
            items(newest, key = { "new:${it.first}:${it.second.type}:${it.second.id}" }) { (name, review) ->
                TalkedReview(state, review, by = name, onOpen = onOpen)
            }
        }
    }
}

@Composable
private fun FriendPage(state: SocialState, friend: Friend, onOpen: ((MyReview) -> Unit)?, onChat: () -> Unit, onBack: () -> Unit) {
    val chats by SocialChat.state.collectAsStateWithLifecycle()
    Heading("@${friend.name}", onBack = onBack)
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val page = friend.page ?: SocialPage()
        item(key = "chat") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NuvioPrimaryButton(text = stringResource(Res.string.social_chat), onClick = onChat, modifier = Modifier.weight(1f))
                UnreadMark(chats.unreadFrom(friend.name))
            }
        }
        if (page.top.isNotEmpty()) {
            item(key = "top") { TopFour(page.top, stringResource(Res.string.social_top), onTitle = onOpen) }
        }
        item(key = "watched") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Heading(stringResource(Res.string.social_watched))
                if (page.watched.isEmpty()) Note(stringResource(Res.string.social_watched_hidden)) else WatchedRow(page.watched, onOpen)
            }
        }
        item(key = "ratings") { Heading(stringResource(Res.string.social_ratings)) }
        if (page.reviews.isEmpty()) {
            item(key = "none") { Note(stringResource(Res.string.social_no_reviews)) }
        }
        // An older version can have sent the same film twice; two rows with one key close the app.
        items(page.reviews.distinctBy { it.type to it.id }, key = { "${it.type}:${it.id}" }) { TalkedReview(state, it, by = null, onOpen = onOpen) }
        item(key = "remove") {
            TextButton(
                onClick = {
                    SocialRepository.remove(friend.name)
                    onBack()
                },
            ) { Text(stringResource(Res.string.social_remove), color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun EnterForm(state: SocialState) {
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Note(stringResource(Res.string.social_intro))
    NuvioInputField(
        value = name,
        onValueChange = {
            name = it.take(20)
            SocialRepository.forgetProblem()
        },
        placeholder = stringResource(Res.string.social_name),
    )
    NuvioInputField(
        value = password,
        onValueChange = {
            password = it
            SocialRepository.forgetProblem()
        },
        placeholder = stringResource(Res.string.social_password),
    )
    Note(stringResource(Res.string.social_password_help))
    ProblemText(state.problem)
    val isNameFine = name.trim().let { it.length >= 2 && it.all { letter -> letter.isLetterOrDigit() || letter == '_' } }
    NuvioPrimaryButton(
        text = stringResource(if (state.isBusy) Res.string.social_busy else Res.string.social_enter),
        enabled = !state.isBusy && isNameFine && password.trim().length >= SocialRepository.PASSWORD_LENGTH,
        onClick = { SocialRepository.enter(name, password) },
    )
}

/** Anything saved or reviewed can go in; a title page has a button for the rest. */
@Composable
private fun TopPicker(state: SocialState) {
    val library by remember {
        LibraryRepository.ensureLoaded()
        LibraryRepository.uiState
    }.collectAsStateWithLifecycle()
    val reviews by MyReviewsRepository.reviews.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    val found by produceState(emptyList<MyReview>(), search) {
        value = emptyList()
        if (search.trim().length < 2) return@produceState
        delay(350)
        value = TmdbMetadataService.searchTitles(search.trim())
    }
    val titles = remember(library.items, reviews, search, found) {
        (state.top + reviews + library.items.map { MyReview(id = it.id, type = it.type, name = it.name, poster = it.poster, releaseInfo = it.releaseInfo) })
            .distinctBy { it.type to it.id }
            .filter { it.name.contains(search.trim(), ignoreCase = true) } + found
    }.distinctBy { it.type to it.id }
    Note(stringResource(Res.string.social_pick_help))
    NuvioInputField(value = search, onValueChange = { search = it }, placeholder = stringResource(Res.string.social_search))
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(titles.chunked(SocialRepository.TOP_SIZE)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { title ->
                    Poster(
                        title = title,
                        modifier = Modifier.weight(1f),
                        isPicked = state.top.any { it.isFor(title.id, title.type) },
                        onClick = { SocialRepository.toggleTop(title) },
                    )
                }
                repeat(SocialRepository.TOP_SIZE - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun TopFour(
    titles: List<MyReview>,
    label: String?,
    onTitle: ((MyReview) -> Unit)?,
    onEmpty: (() -> Unit)? = null,
    onRemove: ((MyReview) -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (label != null) Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(SocialRepository.TOP_SIZE) { index ->
                val title = titles.getOrNull(index)
                Box(Modifier.weight(1f)) {
                    if (title != null) {
                        Poster(title, Modifier.fillMaxWidth(), onClick = onTitle?.let { open -> { open(title) } })
                        if (onRemove != null) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.social_top_remove),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable { onRemove(title) }
                                    .padding(4.dp)
                                    .size(14.dp),
                            )
                        }
                    } else if (onEmpty != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(onClick = onEmpty),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(Res.string.social_pick_top),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Poster(title: MyReview, modifier: Modifier, isPicked: Boolean = false, onClick: (() -> Unit)?) {
    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title.name,
            modifier = Modifier.padding(6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        AsyncImage(
            model = title.poster,
            contentDescription = title.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        if (isPicked) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)))
    }
}

/** A friend's review, and under it the way to answer. */
@Composable
private fun TalkedReview(state: SocialState, review: MyReview, by: String?, onOpen: ((MyReview) -> Unit)?) {
    val said = remember(state.talk, review.id, review.name) { state.talk.about(review).size }
    var isOpen by remember(review.id) { mutableStateOf(false) }
    Column {
        TitleReview(review, by = by, onOpen = onOpen)
        TextButton(onClick = { isOpen = !isOpen }) {
            Text(if (said == 0) stringResource(Res.string.social_comment) else stringResource(Res.string.social_comments, said))
        }
        if (isOpen) Talk(state, review)
    }
}

@Composable
private fun TitleReview(review: MyReview, by: String?, onOpen: ((MyReview) -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(if (onOpen != null) Modifier.clickable { onOpen(review) } else Modifier),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Poster(review, Modifier.width(64.dp), onClick = null)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (by != null) {
                Text(
                    text = "@$by",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = review.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ReviewMarks(review)
            if (review.text.isNotBlank()) {
                Text(
                    text = review.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** On a title page: what friends thought of it, and the button that puts it in the top four. */
@Composable
internal fun SocialTitleCard(meta: MetaDetails, modifier: Modifier = Modifier) {
    if (!SocialRepository.isAvailable) return
    val state = rememberSocialState()
    val year = meta.releaseInfo?.take(4)
    val about = remember(state.friends, meta.id, meta.type, meta.name) {
        state.friends.mapNotNull { friend ->
            friend.page?.reviews?.firstOrNull { it.isAbout(meta.id, meta.type, meta.name, year) }?.let { friend.name to it }
        }
    }
    val isInTop = state.top.any { it.isFor(meta.id, meta.type) }
    NuvioSurfaceCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(if (state.name == null) Res.string.social_my_top else Res.string.social_friends_said),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(
                    onClick = {
                        SocialRepository.toggleTop(
                            MyReview(id = meta.id, type = meta.type, name = meta.name, poster = meta.poster, releaseInfo = meta.releaseInfo),
                        )
                    },
                ) { Text(stringResource(if (isInTop) Res.string.social_top_in else Res.string.social_top_add)) }
            }
            if (about.isEmpty() && state.name != null) Note(stringResource(Res.string.social_nobody_said))
            about.forEach { (name, review) ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Initial(name, 34.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "@$name",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ReviewMarks(review)
                        if (review.text.isNotBlank()) Note(review.text)
                    }
                }
            }
            Talk(
                state = state,
                title = MyReview(id = meta.id, type = meta.type, name = meta.name, poster = meta.poster, releaseInfo = meta.releaseInfo),
            )
        }
    }
}

@Composable
private fun Heading(text: String, onBack: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(Res.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Text(text = text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Note(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Initial(name: String, size: Dp) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.take(1).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ProblemText(problem: SocialProblem?) {
    val message = when (problem) {
        null -> return
        SocialProblem.NameTaken -> Res.string.social_error_taken
        SocialProblem.NobodyByThatName -> Res.string.social_error_nobody
        SocialProblem.Full -> Res.string.social_error_full
        SocialProblem.NoConnection -> Res.string.social_error_connection
    }
    Text(text = stringResource(message), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

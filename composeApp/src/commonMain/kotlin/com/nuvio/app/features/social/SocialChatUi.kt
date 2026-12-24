package com.nuvio.app.features.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.format.formatLocalDateTime
import com.nuvio.app.core.ui.NuvioInputField
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private const val LONGEST_MESSAGE = 1000
private const val LISTEN_EVERY_MS = 4_000L

/** The messages with one friend, the newest at the bottom, over the field to write in. */
@Composable
internal fun ColumnScope.ChatPage(friend: String) {
    val state by SocialChat.state.collectAsStateWithLifecycle()
    val notes = state.notes[friend]
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var typed by remember(friend) { mutableStateOf("") }
    var picked by remember(friend) { mutableStateOf<String?>(null) }
    var isSending by remember(friend) { mutableStateOf(false) }
    var hasFailed by remember(friend) { mutableStateOf(false) }
    var isReached by remember(friend) { mutableStateOf(true) }

    DisposableEffect(friend) {
        SocialChat.opened(friend)
        onDispose { SocialChat.closed(friend) }
    }
    LaunchedEffect(friend) {
        while (true) {
            // Reading marks it as seen, so only while it really is on the screen.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) isReached = SocialChat.read(friend)
            delay(LISTEN_EVERY_MS)
        }
    }
    val newest = notes?.lastOrNull()
    LaunchedEffect(newest?.id) {
        // Whoever scrolled up to read is left there, unless the new one is their own.
        if (newest != null && (newest.by != friend || list.firstVisibleItemIndex <= 2)) list.scrollToItem(0)
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 220.dp, max = 620.dp),
        state = list,
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
    ) {
        items(notes.orEmpty().asReversed(), key = { it.id }) { note ->
            Bubble(
                note = note,
                isMine = note.by != friend,
                isPicked = picked == note.id,
                onPick = { picked = note.id.takeIf { it != picked } },
                onDelete = {
                    picked = null
                    scope.launch { hasFailed = !SocialChat.delete(friend, note.id) }
                },
            )
        }
        if (notes != null && notes.isEmpty()) {
            item(key = "none") {
                Text(
                    text = stringResource(Res.string.social_chat_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (hasFailed || !isReached) {
        Text(
            text = stringResource(Res.string.social_error_connection),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    NuvioInputField(
        value = typed,
        onValueChange = {
            typed = it.take(LONGEST_MESSAGE)
            hasFailed = false
        },
        placeholder = stringResource(Res.string.social_chat_write),
        trailingContent = {
            TextButton(
                enabled = !isSending && typed.isNotBlank(),
                onClick = {
                    val text = typed.trim()
                    isSending = true
                    scope.launch {
                        val isSent = SocialChat.send(friend, text)
                        // What was typed meanwhile stays.
                        if (isSent && typed.trim() == text) typed = ""
                        hasFailed = !isSent
                        isSending = false
                    }
                },
            ) { Text(stringResource(Res.string.social_send)) }
        },
    )
}

@Composable
private fun Bubble(note: ChatNote, isMine: Boolean, isPicked: Boolean, onPick: () -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = note.text,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (isMine) colors.primary else colors.surfaceVariant)
                .clickable(onClick = onPick)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = if (isMine) colors.onPrimary else colors.onSurface,
        )
        if (isPicked) {
            Text(
                text = formatLocalDateTime(note.at),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            if (isMine) {
                TextButton(onClick = onDelete) { Text(stringResource(Res.string.social_unsay), color = colors.error) }
            }
        }
    }
}

/** How many messages wait, or nothing at all. */
@Composable
internal fun UnreadMark(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onError,
            fontWeight = FontWeight.Bold,
        )
    }
}

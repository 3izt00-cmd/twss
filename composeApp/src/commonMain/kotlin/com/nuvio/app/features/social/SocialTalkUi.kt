package com.nuvio.app.features.social

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.format.formatLocalDateTime
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.core.ui.OfficeSwitch
import com.nuvio.app.features.reviews.MyReview
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private const val LONGEST_NOTE = 1000

/** What the viewer and the friends say about a title, with the answers under each note. */
@Composable
internal fun Talk(state: SocialState, title: MyReview, modifier: Modifier = Modifier) {
    val me = state.name ?: return
    val threads = remember(state.talk, title.id, title.type, title.name) { state.talk.about(title).threads() }
    var answering by remember(title.id) { mutableStateOf<TalkNote?>(null) }
    var typed by remember(title.id) { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var hasFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        threads.forEach { thread ->
            NoteRow(thread.first, isMine = thread.first.by == me, onAnswer = { answering = thread.first })
            thread.answers.forEach { note ->
                NoteRow(note, isMine = note.by == me, onAnswer = { answering = note }, modifier = Modifier.padding(start = 28.dp))
            }
        }
        answering?.let { note ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.social_answering, note.by),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(onClick = { answering = null }) { Text(stringResource(Res.string.social_answer_cancel)) }
            }
        }
        NuvioInputField(
            value = typed,
            onValueChange = {
                typed = it.take(LONGEST_NOTE)
                hasFailed = false
            },
            placeholder = stringResource(Res.string.social_write),
            trailingContent = {
                TextButton(
                    enabled = !isSending && typed.isNotBlank(),
                    onClick = {
                        isSending = true
                        scope.launch {
                            val isSent = SocialRepository.say(title, typed.trim(), answering?.id)
                            if (isSent) {
                                typed = ""
                                answering = null
                            }
                            hasFailed = !isSent
                            isSending = false
                        }
                    },
                ) { Text(stringResource(Res.string.social_send)) }
            },
        )
        if (hasFailed) {
            Text(
                text = stringResource(Res.string.social_error_connection),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun NoteRow(note: TalkNote, isMine: Boolean, onAnswer: () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Initial(note.by, 32.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "@${note.by}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = formatLocalDateTime(note.at),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(text = note.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NoteAction(stringResource(Res.string.social_answer), onAnswer)
                if (isMine) NoteAction(stringResource(Res.string.social_unsay)) { scope.launch { SocialRepository.unsay(note.id) } }
            }
        }
    }
}

@Composable
private fun NoteAction(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
    )
}

/** Nobody sees what the viewer watches before the viewer says so here. */
@Composable
internal fun WatchedSwitch(state: SocialState) {
    NuvioSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(Res.string.social_share_watched),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(Res.string.social_share_watched_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OfficeSwitch(checked = state.sharesWatched, onCheckedChange = SocialRepository::shareWatched)
        }
    }
}

@Composable
internal fun WatchedRow(titles: List<WatchedLately>, onOpen: ((MyReview) -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        titles.forEach { title ->
            val asTitle = MyReview(id = title.id, type = title.type, name = title.name, poster = title.poster)
            Column(Modifier.width(96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Poster(asTitle, Modifier.fillMaxWidth(), onClick = onOpen?.let { open -> { open(asTitle) } })
                Text(
                    text = title.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (title.season != null && title.episode != null) {
                    Text(
                        text = stringResource(Res.string.compose_player_episode_code_full, title.season, title.episode),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

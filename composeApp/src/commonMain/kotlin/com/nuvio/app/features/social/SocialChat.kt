package com.nuvio.app.features.social

import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.features.addons.RawHttpResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.social_chat_new
import org.jetbrains.compose.resources.getString

/** A private message between two friends. */
@Serializable
data class ChatNote(val id: String, val by: String, val text: String, val at: Long)

@Serializable
data class ChatLine(val friend: String, val last: ChatNote, val unread: Int = 0)

@Serializable
private data class ChatsAnswer(val chats: List<ChatLine> = emptyList())

@Serializable
private data class ChatAnswer(val notes: List<ChatNote> = emptyList())

@Serializable
private data class ChatBody(val text: String)

internal data class ChatState(
    /** The newest first. */
    val lines: List<ChatLine> = emptyList(),
    /** What was said with each friend, oldest first; absent until that chat was opened. */
    val notes: Map<String, List<ChatNote>> = emptyMap(),
) {
    val unread: Int get() = lines.sumOf { it.unread }
    fun unreadFrom(friend: String): Int = lines.firstOrNull { it.friend == friend }?.unread ?: 0
}

/** The chats to tell about: something came in that was not told yet. */
internal fun List<ChatLine>.toTell(told: Map<String, Long>, open: String?): List<ChatLine> =
    filter { it.unread > 0 && it.friend != open && it.last.by == it.friend && it.last.at > (told[it.friend] ?: 0L) }

/** Messages stay on the server; this keeps what the open pages show. */
internal object SocialChat {
    private const val LOOK_EVERY_MS = 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state.asStateFlow()

    /** One at a time, so an answer from before a message was sent never hides that message. */
    private val turn = Mutex()
    private val told = mutableMapOf<String, Long>()
    private var watching: Job? = null
    private var open: String? = null

    /** Tells about new messages while the main pages are on the screen. */
    fun watch() {
        if (watching?.isActive == true) return
        watching = scope.launch {
            while (true) {
                refresh()
                delay(LOOK_EVERY_MS)
            }
        }
    }

    fun rest() {
        watching?.cancel()
        watching = null
    }

    suspend fun refresh() = turn.withLock {
        val lines = SocialRepository.asMe("GET", "/social/chat").read<ChatsAnswer>()?.chats ?: return@withLock
        _state.update { it.copy(lines = lines) }
        lines.toTell(told, open).forEach { line ->
            told[line.friend] = line.last.at
            NuvioToastController.show(getString(Res.string.social_chat_new, line.friend))
        }
    }

    fun opened(friend: String) {
        open = friend
    }

    fun closed(friend: String) {
        if (open == friend) open = null
    }

    /** False when it did not get through. */
    suspend fun read(friend: String): Boolean = turn.withLock { readNow(friend) }

    suspend fun send(friend: String, text: String): Boolean = turn.withLock {
        val sent = SocialRepository.asMe("POST", path(friend), json.encodeToString(ChatBody(text))).read<ChatNote>()
            ?: return@withLock false
        show(friend, _state.value.notes[friend].orEmpty() + sent)
        true
    }

    suspend fun delete(friend: String, id: String): Boolean = turn.withLock {
        val answer = SocialRepository.asMe("DELETE", path(friend) + "/" + id)
        if (answer?.status != 200) return@withLock false
        show(friend, _state.value.notes[friend].orEmpty().filterNot { it.id == id })
        true
    }

    fun clear() {
        told.clear()
        open = null
        _state.value = ChatState()
    }

    private suspend fun readNow(friend: String): Boolean {
        val notes = SocialRepository.asMe("GET", path(friend)).read<ChatAnswer>()?.notes ?: return false
        show(friend, notes)
        return true
    }

    private fun show(friend: String, notes: List<ChatNote>) {
        val last = notes.lastOrNull()
        if (last != null) told[friend] = last.at
        _state.update { now ->
            now.copy(
                notes = now.notes + (friend to notes),
                lines = (listOfNotNull(last?.let { ChatLine(friend, it) }) + now.lines.filterNot { it.friend == friend })
                    .sortedByDescending { it.last.at },
            )
        }
    }

    private fun path(friend: String) = "/social/chat/" + friend.percentEncoded()

    private inline fun <reified T> RawHttpResponse?.read(): T? =
        this?.takeIf { it.status == 200 }?.let { runCatching { json.decodeFromString<T>(it.body) }.getOrNull() }
}

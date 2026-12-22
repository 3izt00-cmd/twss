package com.nuvio.app.features.reviews

import com.nuvio.app.features.addons.httpGetTextWithHeaders
import com.nuvio.app.features.watched.WatchedClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class LetterboxdAccount(val member: String, val entries: List<LetterboxdEntry> = emptyList())

internal data class LetterboxdState(
    val member: String? = null,
    val entries: List<LetterboxdEntry> = emptyList(),
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
)

/**
 * Letterboxd gives personal projects no way to write to an account, so rating happens on its own
 * page. This reads a member's public feed to show those ratings back in the app. The feed holds only
 * the latest films, so what was read before is kept.
 */
internal object LetterboxdRepository {
    private const val FRESH_MS = 60_000L
    private const val MAX_KEPT = 2_000
    private val headers = mapOf(
        "Accept" to "application/rss+xml, application/xml;q=0.9, */*;q=0.8",
        "User-Agent" to "TWSS/1.1 (https://github.com/3izt00-cmd/twss)",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(LetterboxdState())
    val state: StateFlow<LetterboxdState> = _state.asStateFlow()

    private var hasLoaded = false
    private var readAtEpochMs = 0L
    private var reading: Job? = null

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        LetterboxdStorage.load()
            ?.let { payload -> runCatching { json.decodeFromString<LetterboxdAccount>(payload) }.getOrNull() }
            ?.let { account -> _state.value = LetterboxdState(member = account.member, entries = account.entries) }
    }

    fun connect(member: String) {
        ensureLoaded()
        reading?.cancel()
        _state.value = LetterboxdState(member = member)
        store()
        readAtEpochMs = 0L
        refresh()
    }

    fun disconnect() {
        clearLocalState()
        LetterboxdStorage.save(null)
    }

    fun refresh() {
        ensureLoaded()
        val member = _state.value.member ?: return
        val now = WatchedClock.nowEpochMs()
        if (reading?.isActive == true || now - readAtEpochMs in 0 until FRESH_MS) return
        readAtEpochMs = now
        _state.update { it.copy(isLoading = true) }
        reading = scope.launch {
            val fresh = try {
                parseLetterboxdFeed(httpGetTextWithHeaders("https://letterboxd.com/$member/rss/", headers))
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                null
            }
            _state.update { current ->
                if (fresh == null) {
                    current.copy(isLoading = false, hasFailed = true)
                } else {
                    // The newest entry of a film wins, so a changed rating replaces the old one.
                    val all = (fresh + current.entries).distinctBy { it.tmdbId ?: "${it.title}|${it.year}" }
                    current.copy(entries = all.take(MAX_KEPT), isLoading = false, hasFailed = false)
                }
            }
            if (fresh != null) store()
        }
    }

    fun clearLocalState() {
        reading?.cancel()
        hasLoaded = false
        readAtEpochMs = 0L
        _state.value = LetterboxdState()
    }

    private fun store() {
        val current = _state.value
        LetterboxdStorage.save(current.member?.let { json.encodeToString(LetterboxdAccount(it, current.entries)) })
    }
}

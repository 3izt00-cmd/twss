package com.nuvio.app.features.reviews

import com.nuvio.app.features.library.LibraryItem
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.tmdb.FilmFinder
import com.nuvio.app.features.tracking.TrackingListStatus
import com.nuvio.app.features.watched.WatchedClock
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** What a film of the list turned out to be, kept so a newer file only looks up what is new. */
@Serializable
internal data class FoundFilm(val id: String, val poster: String? = null)

@Serializable
private data class WatchlistRecord(val found: Map<String, FoundFilm> = emptyMap(), val added: Set<String> = emptySet())

internal data class WatchlistRow(val film: WatchlistFilm, val found: FoundFilm? = null, val isChecked: Boolean = false)

internal data class WatchlistState(
    val rows: List<WatchlistRow> = emptyList(),
    /** Set once the films are in the library: how many of them were new there. */
    val added: Int? = null,
    val isAdding: Boolean = false,
    val isWrongFile: Boolean = false,
    /** Whether a list was ever brought in on this device. */
    val hasList: Boolean = false,
) {
    val checked: Int get() = rows.count { it.isChecked }
    val ready: Int get() = rows.count { it.found != null }
    val isLooking: Boolean get() = checked < rows.size
}

/** Brings the watchlist out of the member's own Letterboxd export into the library. */
internal object LetterboxdWatchlistRepository {
    private const val AT_ONCE = 6

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(WatchlistState())
    val state: StateFlow<WatchlistState> = _state.asStateFlow()

    private var record = WatchlistRecord()
    private var hasLoaded = false
    private var work: Job? = null

    /** The library ids that came from the list. */
    val addedIds: Set<String>
        get() {
            ensureLoaded()
            return record.added
        }

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        record = LetterboxdStorage.loadWatchlist()
            ?.let { payload -> runCatching { json.decodeFromString<WatchlistRecord>(payload) }.getOrNull() }
            ?: WatchlistRecord()
        _state.update { it.copy(hasList = record.added.isNotEmpty()) }
    }

    /** Null when the file could not be read at all. */
    fun open(file: ByteArray?) {
        ensureLoaded()
        work?.cancel()
        _state.value = WatchlistState(hasList = record.added.isNotEmpty())
        work = scope.launch {
            val films = file?.let { runCatching { readLetterboxdWatchlist(it) }.getOrNull() }
            if (films.isNullOrEmpty()) {
                _state.update { it.copy(isWrongFile = true) }
                return@launch
            }
            val rows = films.map { film -> record.found[film.key].let { WatchlistRow(film, it, isChecked = it != null) } }
            _state.update { it.copy(rows = rows) }
            rows.filterNot { it.isChecked }.chunked(AT_ONCE).forEach { some ->
                val answers = coroutineScope {
                    some.map { row -> async { row.film.key to look(row.film) } }.awaitAll().toMap()
                }
                record = record.copy(found = record.found + answers.mapNotNull { (key, found) -> found?.let { key to it } })
                _state.update { current ->
                    current.copy(
                        rows = current.rows.map { row ->
                            if (row.film.key in answers) row.copy(found = answers[row.film.key], isChecked = true) else row
                        },
                    )
                }
            }
            store()
        }
    }

    fun addToLibrary() {
        val rows = _state.value.rows.filter { it.found != null }
        if (rows.isEmpty() || _state.value.isLooking || work?.isActive == true) return
        _state.update { it.copy(isAdding = true) }
        work = scope.launch {
            val now = WatchedClock.nowEpochMs()
            val items = rows.mapIndexedNotNull { index, row ->
                val found = row.found ?: return@mapIndexedNotNull null
                // The day it went on the list, and within a day the order of the file.
                val day = row.film.addedOn?.let { runCatching { Instant.parse("${it}T00:00:00Z").toEpochMilliseconds() }.getOrNull() }
                LibraryItem(
                    id = found.id,
                    type = "movie",
                    name = row.film.name,
                    poster = found.poster,
                    releaseInfo = row.film.year,
                    imdbId = found.id,
                    savedAtEpochMs = (day ?: now) + index,
                    status = TrackingListStatus.PLAN_TO_WATCH,
                    statusUpdatedAt = now,
                )
            }.distinctBy { it.id }
            record = record.copy(added = record.added + items.map { it.id })
            store()
            val new = LibraryRepository.importLocal(items)
            // Films that were in the library before move to this list too.
            LibraryRepository.showAgain()
            _state.update { it.copy(isAdding = false, added = new, hasList = true) }
        }
    }

    /** Leaves the finished list, so the next opening asks for a file again. */
    fun startOver() {
        if (work?.isActive != true) _state.value = WatchlistState(hasList = record.added.isNotEmpty())
    }

    fun clearLocalState() {
        work?.cancel()
        hasLoaded = false
        record = WatchlistRecord()
        _state.value = WatchlistState()
    }

    private suspend fun look(film: WatchlistFilm): FoundFilm? =
        try {
            FilmFinder.find(film.name, film.year)?.let { FoundFilm(it.imdbId, it.poster) }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }

    private fun store() = LetterboxdStorage.saveWatchlist(json.encodeToString(record))
}

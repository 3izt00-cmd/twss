package com.nuvio.app.features.social

import com.nuvio.app.core.time.EpisodeReleaseDatePlatform
import com.nuvio.app.features.servers.ServerItemRef
import com.nuvio.app.features.reviews.MyReview
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import kotlinx.serialization.Serializable

internal const val MAX_WATCHED = 12

/** Something a friend watched lately; the episode is the last one of that series. */
@Serializable
data class WatchedLately(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val date: String = "",
)

/** What someone wrote about a title. [to] is the note it answers. */
@Serializable
data class TalkNote(
    val id: String,
    val by: String,
    val about: MyReview,
    val text: String,
    val at: Long,
    val to: String? = null,
)

/** A note with everything said under it, oldest first. */
internal data class TalkThread(val first: TalkNote, val answers: List<TalkNote>)

/** An answer whose note is gone, or was written by a stranger, stands on its own. */
internal fun List<TalkNote>.threads(): List<TalkThread> {
    val byId = associateBy { it.id }
    fun rootOf(note: TalkNote): TalkNote {
        var now = note
        val passed = mutableSetOf(note.id)
        while (true) {
            val before = now.to?.let(byId::get) ?: return now
            if (!passed.add(before.id)) return now
            now = before
        }
    }
    return sortedBy { it.at }.groupBy { rootOf(it).id }
        .mapNotNull { (id, notes) -> byId[id]?.let { first -> TalkThread(first, notes.filterNot { it.id == id }) } }
        .sortedBy { it.first.at }
}

internal fun List<TalkNote>.about(title: MyReview): List<TalkNote> =
    filter { it.about.isAbout(title.id, title.type, title.name, title.releaseInfo?.take(4)) }

/** The titles being talked about, the liveliest first. */
internal fun List<TalkNote>.titles(limit: Int): List<MyReview> {
    val found = mutableListOf<MyReview>()
    for (note in sortedByDescending { it.at }) {
        val about = note.about
        if (found.none { it.isAbout(about.id, about.type, about.name, about.releaseInfo?.take(4)) }) found += about
        if (found.size == limit) break
    }
    return found
}

/** The last titles watched, each once, newest first. Files on the owner's own server stay private. */
internal fun watchedLately(progress: List<WatchProgressEntry>, watched: List<WatchedItem>): List<WatchedLately> {
    val all = progress.map { entry ->
        entry.lastUpdatedEpochMs to WatchedLately(
            id = entry.parentMetaId,
            type = entry.parentMetaType,
            name = entry.title,
            poster = entry.poster,
            season = entry.seasonNumber,
            episode = entry.episodeNumber,
        )
    } + watched.map { item ->
        item.markedAtEpochMs to WatchedLately(
            id = item.id,
            type = item.type,
            name = item.name,
            poster = item.poster,
            season = item.season,
            episode = item.episode,
        )
    }
    return all.filter { (_, title) -> title.id.isNotBlank() && title.name.isNotBlank() && !ServerItemRef.isServerId(title.id) }
        .sortedByDescending { it.first }
        .distinctBy { it.second.id }
        .take(MAX_WATCHED)
        .map { (at, title) -> title.copy(date = EpisodeReleaseDatePlatform.localIsoDateAtEpochMs(at).orEmpty()) }
}

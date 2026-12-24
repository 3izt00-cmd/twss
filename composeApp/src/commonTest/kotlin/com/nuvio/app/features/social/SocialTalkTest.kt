package com.nuvio.app.features.social

import com.nuvio.app.features.reviews.MyReview
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import kotlin.test.Test
import kotlin.test.assertEquals

class SocialTalkTest {
    private val film = MyReview(id = "tt1", type = "movie", name = "One", releaseInfo = "1999")
    private val series = MyReview(id = "tt2", type = "series", name = "Two")

    private fun note(id: String, at: Long, to: String? = null, about: MyReview = film) =
        TalkNote(id = id, by = "sara", about = about, text = id, at = at, to = to)

    @Test
    fun `answers stand under the note that began it`() {
        val threads = listOf(note("c", 3, to = "b"), note("a", 1), note("b", 2, to = "a"), note("d", 4)).threads()
        assertEquals(listOf("a", "d"), threads.map { it.first.id })
        assertEquals(listOf("b", "c"), threads.first().answers.map { it.id })
    }

    @Test
    fun `an answer to a note that is gone stands alone`() {
        assertEquals(listOf("b"), listOf(note("b", 2, to = "gone")).threads().map { it.first.id })
    }

    @Test
    fun `the newest talk comes first and each title once`() {
        val talk = listOf(note("a", 1), note("b", 2, about = series), note("c", 3))
        assertEquals(listOf("tt1", "tt2"), talk.titles(limit = 8).map { it.id })
        assertEquals(listOf("a", "c"), talk.about(film.copy(id = "tmdb:9")).map { it.id })
    }

    @Test
    fun `each title watched is there once with its last episode`() {
        val progress = listOf(episode(4, at = 100), episode(5, at = 300))
        val done = listOf(WatchedItem(id = "tt1", type = "movie", name = "One", markedAtEpochMs = 200))
        val lately = watchedLately(progress, done)
        assertEquals(listOf("tt2" to 5, "tt1" to null), lately.map { it.id to it.episode })
    }

    private fun episode(number: Int, at: Long) = WatchProgressEntry(
        contentType = "series",
        parentMetaId = "tt2",
        parentMetaType = "series",
        videoId = "tt2:1:$number",
        title = "Two",
        seasonNumber = 1,
        episodeNumber = number,
        lastPositionMs = 1,
        durationMs = 2,
        lastUpdatedEpochMs = at,
    )
}

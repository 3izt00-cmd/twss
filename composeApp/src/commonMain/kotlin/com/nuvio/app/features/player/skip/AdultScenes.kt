package com.nuvio.app.features.player.skip

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.share.ShareConfig
import com.nuvio.app.features.social.SocialRepository
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Scenes for adults, whose times come from a list people made by hand, or from whoever marked them while watching. */
internal object AdultScenes {
    const val TYPE = "adult-scene"

    /** The button is there this long before the scene. */
    const val WARNING_SECONDS = 8.0

    /** Skipping by itself waits until this close to it, so nothing else is missed. */
    private const val EARLY_SECONDS = 2.0
    private const val AFTER_SECONDS = 1.0

    @Serializable
    private data class Answer(val scenes: List<Int> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }
    private val log = Logger.withTag("AdultScenes")
    private val known = HashMap<String, List<Int>>()

    /** A film by its IMDb id, an episode as show:season:episode. [showImdbId] is the show's, when it is known. */
    suspend fun titleIdOf(contentId: String?, videoId: String?, season: Int?, episode: Int?, showImdbId: String?): String? {
        val isEpisode = season != null && episode != null
        val titleId = showImdbId ?: resolveMovieSkipImdbId(
            contentId, videoId,
            resolveTmdb = { TmdbService.tmdbToImdb(it, if (isEpisode) "tv" else "movie") },
            resolveAnime = { _, _ -> null },
        ) ?: return null
        return if (isEpisode) "$titleId:$season:$episode" else titleId
    }

    /** The known scenes of a title, with those the viewer and the friends marked themselves. */
    suspend fun of(titleId: String): List<SkipInterval> =
        adultScenesFrom(joined(listed(titleId) + SocialRepository.scenesOf(titleId)))

    private suspend fun listed(titleId: String): List<Int> {
        if (!ShareConfig.SERVER_URL.startsWith("https://")) return emptyList()
        known[titleId]?.let { return it }
        return try {
            val answer = httpRequestRaw(
                method = "GET",
                url = "${ShareConfig.SERVER_URL.trimEnd('/')}/addon/en/scenes/$titleId.json",
                headers = mapOf("Accept" to "application/json"),
                body = "",
            )
            if (answer.status != 200) return emptyList()
            json.decodeFromString<Answer>(answer.body).scenes.also { known[titleId] = it }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            emptyList()
        }
    }

    /** In order, with the ones that overlap made one. */
    internal fun joined(times: List<Int>): List<Int> {
        val scenes = mutableListOf<Pair<Int, Int>>()
        times.chunked(2).filter { it.size == 2 }.sortedBy { it[0] }.forEach { (start, end) ->
            val last = scenes.lastOrNull()
            if (last != null && start <= last.second) scenes[scenes.lastIndex] = last.first to maxOf(last.second, end)
            else scenes += start to end
        }
        return scenes.flatMap { listOf(it.first, it.second) }
    }

    fun isOne(interval: SkipInterval?): Boolean = interval?.type == TYPE

    fun isAbout(interval: SkipInterval, positionSec: Double): Boolean =
        positionSec >= interval.startTime + WARNING_SECONDS - EARLY_SECONDS

    internal fun adultScenesFrom(times: List<Int>): List<SkipInterval> = times.chunked(2)
        .filter { it.size == 2 && it[0] >= 0 && it[1] > it[0] }
        .map { (start, end) -> SkipInterval(start - WARNING_SECONDS, end + AFTER_SECONDS, TYPE, "videoskip") }
        .map { if (it.startTime < 0) it.copy(startTime = 0.0) else it }
}

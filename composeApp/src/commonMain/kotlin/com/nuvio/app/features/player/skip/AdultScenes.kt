package com.nuvio.app.features.player.skip

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.share.ShareConfig
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Scenes for adults, whose times come from a list people made by hand; most films are not in it. */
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
    private val known = HashMap<String, List<SkipInterval>>()

    suspend fun of(contentId: String?, videoId: String?): List<SkipInterval> {
        if (!ShareConfig.SERVER_URL.startsWith("https://")) return emptyList()
        return try {
            val imdbId = resolveMovieSkipImdbId(
                contentId, videoId,
                resolveTmdb = { TmdbService.tmdbToImdb(it, "movie") },
                resolveAnime = { _, _ -> null },
            ) ?: return emptyList()
            known[imdbId]?.let { return it }
            val answer = httpRequestRaw(
                method = "GET",
                url = "${ShareConfig.SERVER_URL.trimEnd('/')}/addon/en/scenes/$imdbId.json",
                headers = mapOf("Accept" to "application/json"),
                body = "",
            )
            log.i { "$imdbId: ${answer.status}, ${answer.body.take(120)}" }
            if (answer.status != 200) return emptyList()
            adultScenesFrom(json.decodeFromString<Answer>(answer.body).scenes).also { known[imdbId] = it }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            log.w(error) { "The scenes of $contentId could not be read" }
            emptyList()
        }
    }

    fun isOne(interval: SkipInterval?): Boolean = interval?.type == TYPE

    fun isAbout(interval: SkipInterval, positionSec: Double): Boolean =
        positionSec >= interval.startTime + WARNING_SECONDS - EARLY_SECONDS

    internal fun adultScenesFrom(times: List<Int>): List<SkipInterval> = times.chunked(2)
        .filter { it.size == 2 && it[0] >= 0 && it[1] > it[0] }
        .map { (start, end) -> SkipInterval(start - WARNING_SECONDS, end + AFTER_SECONDS, TYPE, "videoskip") }
        .map { if (it.startTime < 0) it.copy(startTime = 0.0) else it }
}

package com.nuvio.app.features.details

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.share.ShareConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/** What IMDb and TMDB give each episode, from the app's own server (share-server/worker.js). */
internal object SeriesGraphApi {
    /** [id] is the show's IMDb id, or its number on TMDB. */
    suspend fun getEpisodeRatings(id: String): List<ExternalEpisodeRating> {
        val server = ShareConfig.SERVER_URL.trimEnd('/')
        if (!server.startsWith("https://")) return emptyList()
        return runCatching {
            val response = httpRequestRaw(
                method = "GET",
                url = "$server/addon/en/ratings/$id.json",
                headers = mapOf("Accept" to "application/json"),
                body = "",
            )
            if (response.status !in 200..299) {
                seriesGraphLog.w { "Episode ratings request failed for $id (${response.status})" }
                return emptyList()
            }
            parseEpisodeRatings(response.body)
        }.onFailure { error ->
            seriesGraphLog.w(error) { "Episode ratings request failed for $id" }
        }.getOrDefault(emptyList())
    }
}

@Serializable
private data class EpisodeRatingsDto(val episodes: List<JsonArray> = emptyList())

private val seriesGraphLog = Logger.withTag("SeriesGraphApi")
private val seriesGraphJson = Json { ignoreUnknownKeys = true }

/** Every row is [season, episode, the day it aired, IMDb, TMDB], with null for none. */
internal fun parseEpisodeRatings(body: String): List<ExternalEpisodeRating> =
    seriesGraphJson.decodeFromString<EpisodeRatingsDto>(body).episodes.mapNotNull { row ->
        fun at(place: Int) = (row.getOrNull(place) as? JsonPrimitive)
        val scores = EpisodeScores(
            imdb = at(3)?.doubleOrNull?.takeIf { it > 0.0 },
            tmdb = at(4)?.doubleOrNull?.takeIf { it > 0.0 },
        )
        ExternalEpisodeRating(
            season = at(0)?.intOrNull ?: return@mapNotNull null,
            episode = at(1)?.intOrNull ?: return@mapNotNull null,
            airDate = at(2)?.contentOrNull,
            scores = scores.takeIf { it.imdb != null || it.tmdb != null },
        )
    }

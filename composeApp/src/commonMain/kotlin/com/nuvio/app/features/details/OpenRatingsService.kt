package com.nuvio.app.features.details

import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.addons.httpGetTextWithHeaders
import com.nuvio.app.features.mdblist.MdbListMetadataService
import com.nuvio.app.features.mdblist.parseMdbListRatings
import com.nuvio.app.features.share.ShareConfig
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Ratings that need no account or key: every source from the app's own server, and when it has none,
 * IMDb from the Cinemeta catalogue, Rotten Tomatoes and Metacritic from Wikidata. Wikidata is kept by volunteers, so newer titles may have none yet.
 */
internal object OpenRatingsService {
    private const val TIMEOUT_MS = 4_000L
    private const val SERVER_TIMEOUT_MS = 6_000L
    private const val MAX_CACHED = 300
    private val criticSources = setOf(MdbListMetadataService.PROVIDER_TOMATOES, MdbListMetadataService.PROVIDER_METACRITIC)
    private val json = Json { ignoreUnknownKeys = true }
    private val headers = mapOf(
        "Accept" to "application/sparql-results+json",
        "User-Agent" to "TWSS/1.1 (https://github.com/3izt00-cmd/twss)",
    )
    private val cache = linkedMapOf<String, List<MetaExternalRating>>()
    private val cacheLock = Mutex()

    fun supports(meta: MetaDetails): Boolean = meta.imdbIdOrNull() != null

    suspend fun enrich(meta: MetaDetails): MetaDetails {
        val ratings = ratingsFor(meta)
        if (ratings.isEmpty()) return meta.copy(externalRatings = emptyList())
        val imdb = ratings.firstOrNull { it.source == MdbListMetadataService.PROVIDER_IMDB }
        return meta.copy(
            // With IMDb alone the page already has a place for it beside the year.
            externalRatings = ratings.takeIf { it.size > 1 || imdb == null }.orEmpty(),
            imdbRating = meta.imdbRating?.takeIf(String::isNotBlank) ?: imdb?.value?.toString(),
        )
    }

    suspend fun ratingsFor(meta: MetaDetails): List<MetaExternalRating> {
        val imdbId = meta.imdbIdOrNull() ?: return emptyList()
        cacheLock.withLock { cache[imdbId] }?.let { return it }
        val ratings = serverRatings(imdbId, meta.type)?.let { listed ->
            // MDBList had no more to give today: the critics come from Wikidata.
            if (listed.any { it.source in criticSources }) listed
            else listed + attempt { criticRatings(imdbId) }.orEmpty()
        } ?: coroutineScope {
            val critics = async { attempt { criticRatings(imdbId) } }
            val known = meta.imdbRating?.toDoubleOrNull()?.takeIf { it > 0.0 }
            val imdb = known ?: attempt { imdbRating(imdbId, meta.type) }
            listOfNotNull(imdb?.let { MetaExternalRating(MdbListMetadataService.PROVIDER_IMDB, it) }) +
                critics.await().orEmpty()
        }
        if (ratings.isNotEmpty()) {
            cacheLock.withLock {
                cache[imdbId] = ratings
                if (cache.size > MAX_CACHED) cache.remove(cache.keys.first())
            }
        }
        return ratings
    }

    private suspend fun serverRatings(imdbId: String, type: String): List<MetaExternalRating>? {
        val server = ShareConfig.SERVER_URL.trimEnd('/')
        if (!server.startsWith("https://")) return null
        val kind = if (type.equals("movie", ignoreCase = true)) "movie" else "series"
        return attempt(SERVER_TIMEOUT_MS) {
            parseMdbListRatings(httpGetText("$server/addon/en/scores/$kind/$imdbId.json"))
        }?.takeIf { it.isNotEmpty() }
    }

    private suspend fun <T> attempt(timeoutMs: Long = TIMEOUT_MS, block: suspend () -> T): T? =
        try {
            withTimeoutOrNull(timeoutMs) { block() }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }

    private suspend fun imdbRating(imdbId: String, type: String): Double? {
        val kind = if (type.equals("movie", ignoreCase = true)) "movie" else "series"
        val body = httpGetText("https://v3-cinemeta.strem.io/meta/$kind/$imdbId.json")
        return (json.parseToJsonElement(body).jsonObject["meta"] as? JsonObject)
            ?.get("imdbRating")?.jsonPrimitive?.contentOrNull
            ?.toDoubleOrNull()
            ?.takeIf { it > 0.0 }
    }

    private suspend fun criticRatings(imdbId: String): List<MetaExternalRating> {
        val query = """
            SELECT ?by ?score WHERE {
              ?title wdt:P345 "$imdbId"; p:P444 ?review.
              ?review ps:P444 ?score; pq:P447 ?site.
              MINUS { ?review wikibase:rank wikibase:DeprecatedRank. }
              ?site rdfs:label ?by.
              FILTER(LANG(?by) = "en" && STR(?by) IN ("Rotten Tomatoes", "Metacritic"))
              OPTIONAL { ?review pq:P585 ?date. }
            } ORDER BY DESC(?date)
        """.trimIndent()
        val body = httpGetTextWithHeaders(
            url = "https://query.wikidata.org/sparql?format=json&query=${query.encodeURLParameter()}",
            headers = headers,
        )
        val rows = json.parseToJsonElement(body).jsonObject["results"]
            ?.jsonObject?.get("bindings")?.jsonArray.orEmpty()
            .map { row -> row.jsonObject.value("by") to row.jsonObject.value("score") }
        return parseCriticRatings(rows)
    }

    private fun JsonObject.value(name: String): String =
        get(name)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull.orEmpty()
}

private val tomatometerPattern = Regex("^(\\d{1,3})\\s*%$")
private val metascorePattern = Regex("^(\\d{1,3})\\s*/\\s*100$")

/** Keeps the first percentage from Rotten Tomatoes and the first score out of 100 from Metacritic. */
internal fun parseCriticRatings(rows: List<Pair<String, String>>): List<MetaExternalRating> {
    fun first(site: String, pattern: Regex): Double? = rows.firstNotNullOfOrNull { (by, score) ->
        score.trim().takeIf { by == site }
            ?.let(pattern::find)?.groupValues?.get(1)?.toDouble()?.takeIf { it <= 100.0 }
    }
    return listOfNotNull(
        first("Rotten Tomatoes", tomatometerPattern)
            ?.let { MetaExternalRating(MdbListMetadataService.PROVIDER_TOMATOES, it) },
        first("Metacritic", metascorePattern)
            ?.let { MetaExternalRating(MdbListMetadataService.PROVIDER_METACRITIC, it) },
    )
}

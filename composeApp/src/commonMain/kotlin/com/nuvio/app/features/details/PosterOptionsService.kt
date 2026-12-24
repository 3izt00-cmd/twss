package com.nuvio.app.features.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.poster.PosterChoiceRepository
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.tmdb.TmdbMetadataService
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private val imdbIdPattern = Regex("tt\\d+")

internal fun MetaDetails.imdbIdOrNull(): String? =
    imdbIdPattern.find(id)?.value ?: imdbId?.let(imdbIdPattern::find)?.value

/** The name under which a picked poster is remembered. */
internal fun MetaDetails.posterChoiceKey(): String = imdbIdOrNull() ?: id

/** The picture behind the title: the picked one, or the one the title came with. */
@Composable
internal fun MetaDetails.shownBackground(): String? {
    val choices by remember {
        PosterChoiceRepository.ensureLoaded()
        PosterChoiceRepository.choices
    }.collectAsStateWithLifecycle()
    val key = posterChoiceKey()
    return choices[PosterChoiceRepository.backgroundKey(key)]?.url
        ?: background?.takeIf(String::isNotBlank)
        ?: choices[key]?.url
        ?: poster
}

/** The same poster, large enough to fill the top of the page. */
internal fun posterAsBackground(posterUrl: String): String = posterUrl
    .replace("image.tmdb.org/t/p/w500/", "image.tmdb.org/t/p/w780/")
    .replace("metahub.space/poster/medium/", "metahub.space/poster/big/")
    .replace("600x900bb", "1200x1800bb")

/** Collects posters and backgrounds for one title. Only TMDB needs a key; the rest work without any. */
internal object PosterOptionsService {
    private const val SOURCE_TIMEOUT_MS = 8_000L
    private const val MAX_OPTIONS = 90
    private val json = Json { ignoreUnknownKeys = true }

    fun ownPosters(meta: MetaDetails): List<String> = listOfNotNull(
        meta.poster?.takeIf(String::isNotBlank),
        meta.imdbIdOrNull()?.let { "https://images.metahub.space/poster/medium/$it/img" },
    ).distinct()

    suspend fun load(meta: MetaDetails): List<String> = coroutineScope {
        val isMovie = meta.type.equals("movie", ignoreCase = true)
        val found = listOf(
            async { source { TmdbMetadataService.fetchPosterUrls(meta.id, meta.type, meta.imdbIdOrNull()) } },
            async { source { if (isMovie) storePosters(meta) else showImages(meta, "poster") } },
        ).awaitAll().flatten()
        (ownPosters(meta) + found).distinct().take(MAX_OPTIONS)
    }

    fun ownBackgrounds(meta: MetaDetails): List<String> = listOfNotNull(
        meta.background?.takeIf(String::isNotBlank),
        meta.imdbIdOrNull()?.let { "https://images.metahub.space/background/medium/$it/img" },
    ).distinct()

    suspend fun loadBackgrounds(meta: MetaDetails): List<String> = coroutineScope {
        val isMovie = meta.type.equals("movie", ignoreCase = true)
        val found = listOf(
            async { source { TmdbMetadataService.fetchBackgroundUrls(meta.id, meta.type, meta.imdbIdOrNull()) } },
            async { source { if (isMovie) emptyList() else showImages(meta, "background") } },
        ).awaitAll().flatten()
        (ownBackgrounds(meta) + found).distinct().take(MAX_OPTIONS)
    }

    private suspend fun source(block: suspend () -> List<String>): List<String> =
        try {
            withTimeoutOrNull(SOURCE_TIMEOUT_MS) { block() }.orEmpty()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            emptyList()
        }

    private suspend fun showImages(meta: MetaDetails, kind: String): List<String> {
        val imdbId = meta.imdbIdOrNull() ?: return emptyList()
        val show = get("https://api.tvmaze.com/lookup/shows?imdb=$imdbId").jsonObject
        val showId = show.text("id") ?: return emptyList()
        return get("https://api.tvmaze.com/shows/$showId/images").jsonArray
            .map { it.jsonObject }
            .filter { it.text("type") == kind }
            .mapNotNull { image ->
                (image["resolutions"] as? JsonObject)?.get("original")?.jsonObject?.text("url")
            }
    }

    private suspend fun storePosters(meta: MetaDetails): List<String> {
        val year = meta.releaseInfo?.take(4)?.toIntOrNull()
        val term = meta.name.encodeURLParameter()
        return get("https://itunes.apple.com/search?media=movie&entity=movie&limit=15&term=$term")
            .jsonObject["results"]?.jsonArray.orEmpty()
            .map { it.jsonObject }
            .filter { movie ->
                val movieYear = movie.text("releaseDate")?.take(4)?.toIntOrNull()
                movie.text("trackName")?.lettersOnly() == meta.name.lettersOnly() &&
                    (year == null || movieYear == null || movieYear in year - 1..year + 1)
            }
            .mapNotNull { it.text("artworkUrl100")?.replace("100x100bb", "600x900bb") }
    }

    private suspend fun get(url: String): JsonElement = json.parseToJsonElement(httpGetText(url))

    private fun JsonObject.text(name: String): String? = get(name)?.jsonPrimitive?.contentOrNull

    private fun String.lettersOnly(): String = lowercase().filter(Char::isLetterOrDigit)
}

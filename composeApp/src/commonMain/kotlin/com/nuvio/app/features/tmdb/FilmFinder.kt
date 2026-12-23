package com.nuvio.app.features.tmdb

import com.nuvio.app.features.addons.httpGetText
import io.ktor.http.encodeURLParameter
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal data class FoundTitle(val imdbId: String, val poster: String?)

/** Finds a film by its name and year: in TMDB, or in Cinemeta where TMDB has no answer. */
internal object FilmFinder {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun find(name: String, year: String?): FoundTitle? = inTmdb(name, year) ?: inCinemeta(name, year)

    private suspend fun inTmdb(name: String, year: String?): FoundTitle? {
        val query = mapOf("query" to name.encodeURLParameter(), "include_adult" to "false")
        val answers = year?.let { search(query + ("primary_release_year" to it)) }.orEmpty().ifEmpty { search(query) }
        val film = answers.pick(name, year, { listOf(it.title, it.originalTitle) }, { it.releaseDate }) ?: return null
        val imdbId = TmdbService.tmdbToImdb(film.id, "movie") ?: return null
        return FoundTitle(imdbId, film.posterPath?.let { "https://image.tmdb.org/t/p/w500$it" })
    }

    private suspend fun search(query: Map<String, String>): List<TmdbFilm> =
        read<TmdbFilms>(buildTmdbUrl("search/movie", TmdbSettingsRepository.effectiveApiKey(), query))?.results.orEmpty()

    private suspend fun inCinemeta(name: String, year: String?): FoundTitle? =
        read<CinemetaFilms>("https://v3-cinemeta.strem.io/catalog/movie/top/search=${name.encodeURLParameter()}.json")
            ?.metas.orEmpty()
            .filter { it.id.startsWith("tt") }
            .pick(name, year, { listOf(it.name) }, { it.releaseInfo })
            ?.let { FoundTitle(it.id, it.poster) }

    /** The same name in the same year; festivals and cinemas may be a year apart. */
    private fun <T> List<T>.pick(name: String, year: String?, names: (T) -> List<String?>, date: (T) -> String?): T? {
        val wanted = year?.toIntOrNull()
        fun distance(it: T): Int {
            val own = date(it)?.take(4)?.toIntOrNull()
            return if (wanted == null) 0 else if (own == null) 9 else abs(own - wanted)
        }
        val near = filter { distance(it) <= 1 }.sortedBy(::distance)
        return near.firstOrNull { film -> names(film).any { it?.plain() == name.plain() } } ?: near.firstOrNull()
    }

    private fun String.plain(): String = lowercase().filter(Char::isLetterOrDigit)

    private suspend inline fun <reified T> read(url: String): T? =
        try {
            json.decodeFromString<T>(httpGetText(url))
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }
}

@Serializable
private data class TmdbFilms(val results: List<TmdbFilm> = emptyList())

@Serializable
private data class TmdbFilm(
    val id: Int,
    val title: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
)

@Serializable
private data class CinemetaFilms(val metas: List<CinemetaFilm> = emptyList())

@Serializable
private data class CinemetaFilm(
    val id: String,
    val name: String? = null,
    val releaseInfo: String? = null,
    val poster: String? = null,
)

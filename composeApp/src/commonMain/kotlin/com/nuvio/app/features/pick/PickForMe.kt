package com.nuvio.app.features.pick

import com.nuvio.app.features.catalog.fetchCatalogPage
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.house.HouseAddon
import com.nuvio.app.features.house.StoryLanguage
import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.reviews.MyReviewsRepository
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watchprogress.WatchProgressRepository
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
import kotlin.random.Random

internal enum class PickKind(val type: String?) { Any(null), Film("movie"), Series("series") }

/** The kinds the app's own addon keeps lists of (share-server/shelves.js), and what TMDB calls what belongs to each. */
internal enum class Taste(val list: String, val hasSeries: Boolean, vararg val names: String) {
    Action("Action", true, "action", "adventure", "action & adventure"),
    Comedy("Comedy", true, "comedy"),
    Crime("Crime", true, "crime"),
    Drama("Drama", true, "drama"),
    ScienceFiction("Science fiction", true, "science fiction", "fantasy", "sci-fi & fantasy"),
    Horror("Horror", false, "horror"),
    Mystery("Mystery", true, "mystery"),
    Thriller("Thriller", false, "thriller"),
    Romance("Romance", false, "romance"),
    War("War", true, "war", "war & politics"),
    Western("Western", true, "western"),
    Animation("Animation", true, "animation", "family", "kids"),
    History("History", false, "history"),
    Documentary("Documentary", true, "documentary"),
    ;

    companion object {
        fun of(name: String): Taste? = entries.firstOrNull { name.trim().lowercase() in it.names }
    }
}

/** Why this one: [Favourite] is what is watched most, [Often] something else that is watched, [Best] nothing is known yet. */
internal enum class PickReason { Favourite, Often, Best }

internal data class Pick(val title: MetaPreview, val reason: PickReason, val taste: Taste?)

internal data class PickState(
    val kind: PickKind = PickKind.Any,
    val isBusy: Boolean = false,
    val pick: Pick? = null,
    val hasFailed: Boolean = false,
)

/** What somebody watched, with the newest first: enough to know them by, few enough to ask about. */
private const val TITLES_ASKED_ABOUT = 14
private const val PAGE = 20

/** Chooses something to watch by what this person watches. What they watched is only looked at on the device. */
internal object PickForMe {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(PickState())
    val state: StateFlow<PickState> = _state.asStateFlow()

    private var work: Job? = null
    private var alreadyOffered = mutableSetOf<String>()
    private val genresById = mutableMapOf<String, List<Taste>>()

    fun choose(kind: PickKind) = _state.update { it.copy(kind = kind) }

    fun close() {
        work?.cancel()
        _state.update { PickState(kind = it.kind) }
    }

    fun clearLocalState() {
        close()
        alreadyOffered = mutableSetOf()
        genresById.clear()
    }

    fun pick(isArabic: Boolean) {
        work?.cancel()
        _state.update { it.copy(isBusy = true, hasFailed = false) }
        work = scope.launch {
            val found = try {
                find(_state.value.kind, isArabic)
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                null
            }
            if (found != null) alreadyOffered += found.title.id
            _state.update { it.copy(isBusy = false, pick = found ?: it.pick, hasFailed = found == null) }
        }
    }

    private suspend fun find(kind: PickKind, isArabic: Boolean): Pick? {
        val type = kind.type ?: if (Random.nextBoolean()) "movie" else "series"
        val known = whatIsKnown()
        val weights = tasteOf(known)
        val fitting = weights.filterKeys { type == "movie" || it.hasSeries }
        val seen = known.mapTo(mutableSetOf()) { it.id }
        val favourite = weights.maxByOrNull { it.value }?.key
        // A few tries, since what comes up may have been seen already.
        repeat(5) { attempt ->
            val taste = drawTaste(fitting, Random.nextInt(0, Int.MAX_VALUE))
            // Deep pages of a list are for the later tries' sake too: short lists have none.
            val skip = PAGE * Random.nextInt(0, if (attempt < 3) 5 else 1)
            val list = taste?.let { "kinds" } ?: if (type == "movie" && Random.nextBoolean()) "letterboxd" else "imdb"
            val titles = fetchCatalogPage(
                manifestUrl = HouseAddon.address(isArabic) ?: return null,
                type = type,
                catalogId = list,
                genre = taste?.list,
                skip = skip.takeIf { it > 0 },
            ).items
            val title = titles.filter { it.id !in seen && it.id !in alreadyOffered && it.poster != null }.randomOrNull() ?: return@repeat
            val reason = when (taste) {
                null -> PickReason.Best
                favourite -> PickReason.Favourite
                else -> PickReason.Often
            }
            val story = StoryLanguage.wanted()?.let { TmdbMetadataService.story(title.id, type, it) }
            return Pick(if (story == null) title else title.copy(description = story), reason, taste)
        }
        return null
    }

    private class Known(val id: String, val type: String, val genres: List<String>)

    private fun whatIsKnown(): List<Known> {
        WatchProgressRepository.ensureLoaded()
        WatchedRepository.ensureLoaded()
        LibraryRepository.ensureLoaded()
        MyReviewsRepository.ensureLoaded()
        val watching = WatchProgressRepository.uiState.value.entries
            .sortedByDescending { it.lastUpdatedEpochMs }.map { Known(it.parentMetaId, it.parentMetaType, emptyList()) }
        val watched = WatchedRepository.uiState.value.items
            .sortedByDescending { it.markedAtEpochMs }.map { Known(it.id, it.type, emptyList()) }
        val liked = MyReviewsRepository.reviews.value
            .filter { it.liked || it.rating >= 7 }.map { Known(it.id, it.type, emptyList()) }
        val saved = LibraryRepository.uiState.value.items.map { Known(it.id, it.type, it.genres) }
        return (watching + watched + liked + saved).distinctBy { it.id }
    }

    private suspend fun tasteOf(known: List<Known>): Map<Taste, Int> {
        val asked = known.filter { it.id.startsWith("tt") }.take(TITLES_ASKED_ABOUT)
        coroutineScope {
            asked.filterNot { it.id in genresById }.map { one ->
                async { one.id to runCatching { HouseAddon.genresOf(one.type, one.id) }.getOrNull() }
            }.awaitAll()
        }.forEach { (id, names) -> if (names != null) genresById[id] = names.mapNotNull(Taste::of).distinct() }
        return countTastes(asked.mapNotNull { genresById[it.id] })
    }
}

/** The first kinds a title is filed under say more about it than the last ones. */
internal fun countTastes(titles: List<List<Taste>>): Map<Taste, Int> = buildMap {
    titles.forEach { tastes ->
        tastes.take(3).forEachIndexed { index, taste -> put(taste, (get(taste) ?: 0) + 3 - index) }
    }
}

/** What is watched twice as much comes up twice as often. [roll] is any number from zero up. */
internal fun drawTaste(weights: Map<Taste, Int>, roll: Int): Taste? {
    val total = weights.values.sum()
    if (total <= 0) return null
    var left = roll % total
    weights.forEach { (taste, weight) ->
        if (left < weight) return taste
        left -= weight
    }
    return null
}

package com.nuvio.app.features.reviews

import com.nuvio.app.core.time.parseIsoCalendarDate
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** What someone wrote about a title. It stays on the device, separately for each profile. */
@Serializable
data class MyReview(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val releaseInfo: String? = null,
    /** Half stars, 1 to 10; 0 means no stars were given. */
    val rating: Int = 0,
    val liked: Boolean = false,
    val text: String = "",
    val date: String = "",
)

/** Newest first. */
object MyReviewsRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val _reviews = MutableStateFlow<List<MyReview>>(emptyList())
    val reviews: StateFlow<List<MyReview>> = _reviews.asStateFlow()

    private var hasLoaded = false

    fun ensureLoaded() {
        if (!hasLoaded) loadFromDisk()
    }

    fun onProfileChanged() = loadFromDisk()

    fun clearLocalState() {
        hasLoaded = false
        _reviews.value = emptyList()
    }

    fun save(meta: MetaDetails, rating: Int, liked: Boolean, text: String) {
        ensureLoaded()
        val review = MyReview(
            id = meta.id,
            type = meta.type,
            name = meta.name,
            poster = meta.poster,
            releaseInfo = meta.releaseInfo,
            rating = rating.coerceIn(0, 10),
            liked = liked,
            text = text.trim(),
            date = CurrentDateProvider.todayIsoDate(),
        )
        store(listOf(review) + _reviews.value.filterNot { it.isFor(meta.id, meta.type) })
    }

    fun delete(id: String, type: String) {
        ensureLoaded()
        store(_reviews.value.filterNot { it.isFor(id, type) })
    }

    /** Brings in reviews written on another device; what is here already stays as it is. */
    fun addMissing(reviews: List<MyReview>) {
        ensureLoaded()
        val new = reviews.filterNot { review -> _reviews.value.any { it.isFor(review.id, review.type) } }.eachOnce()
        if (new.isNotEmpty()) store((_reviews.value + new).sortedByDescending { it.date })
    }

    private fun store(reviews: List<MyReview>) {
        _reviews.value = reviews
        MyReviewsStorage.savePayload(json.encodeToString(reviews))
    }

    private fun loadFromDisk() {
        _reviews.value = MyReviewsStorage.loadPayload()
            ?.let { payload -> runCatching { json.decodeFromString<List<MyReview>>(payload) }.getOrNull() }
            .orEmpty()
            .eachOnce()
            .map { review -> parseIsoCalendarDate(review.date)?.let { review.copy(date = it) } ?: review }
        hasLoaded = true
    }
}

/** A list cannot hold the same title in two rows: the app would close. The first, which is the newest, stays. */
internal fun List<MyReview>.eachOnce(): List<MyReview> = distinctBy { it.type to it.id }

internal fun MyReview.isFor(id: String, type: String): Boolean = this.id == id && this.type == type

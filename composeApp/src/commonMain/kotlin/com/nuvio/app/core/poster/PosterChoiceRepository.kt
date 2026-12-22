package com.nuvio.app.core.poster

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The poster someone picked for a title, and the addresses it stands in for. */
@Serializable
data class PosterChoice(
    val url: String,
    val originals: List<String> = emptyList(),
)

/** Keyed by IMDb id, or by the item's own id when it has none. */
object PosterChoiceRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val catalogPosterId = Regex("metahub\\.space/poster/[^/]+/(tt\\d+)/")
    private val _choices = MutableStateFlow<Map<String, PosterChoice>>(emptyMap())
    val choices: StateFlow<Map<String, PosterChoice>> = _choices.asStateFlow()

    private var hasLoaded = false

    fun ensureLoaded() {
        if (!hasLoaded) loadFromDisk()
    }

    fun onProfileChanged() = loadFromDisk()

    fun clearLocalState() {
        hasLoaded = false
        _choices.value = emptyMap()
    }

    fun choose(key: String, url: String, originals: List<String>) {
        ensureLoaded()
        val known = (_choices.value[key]?.originals.orEmpty() + originals)
            .filter { it.isNotBlank() && it != url }
            .distinct()
        save(_choices.value + (key to PosterChoice(url = url, originals = known)))
    }

    fun reset(key: String) {
        ensureLoaded()
        if (key in _choices.value) save(_choices.value - key)
    }

    /** The picked address for a poster that is about to load, or null to load it as it is. */
    fun replacementFor(posterUrl: String): String? {
        ensureLoaded()
        val current = _choices.value
        if (current.isEmpty()) return null
        val choice = catalogPosterId.find(posterUrl)?.groupValues?.get(1)?.let(current::get)
            ?: current.values.firstOrNull { posterUrl in it.originals }
        return choice?.url?.takeIf { it != posterUrl }
    }

    private fun save(choices: Map<String, PosterChoice>) {
        _choices.value = choices
        CustomPosterUrlStorage.saveChoices(choices.takeIf { it.isNotEmpty() }?.let { json.encodeToString(it) })
    }

    private fun loadFromDisk() {
        _choices.value = CustomPosterUrlStorage.loadChoices()
            ?.let { payload -> runCatching { json.decodeFromString<Map<String, PosterChoice>>(payload) }.getOrNull() }
            .orEmpty()
        hasLoaded = true
    }
}

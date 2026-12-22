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

/** Keyed by IMDb id, or by the item's own id when it has none; backgrounds use [backgroundKey]. */
object PosterChoiceRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val catalogImageId = Regex("metahub\\.space/(poster|background)/[^/]+/(tt\\d+)/")
    private val _choices = MutableStateFlow<Map<String, PosterChoice>>(emptyMap())
    val choices: StateFlow<Map<String, PosterChoice>> = _choices.asStateFlow()

    private var hasLoaded = false
    private var urlByOriginal: Map<String, String> = emptyMap()

    fun backgroundKey(key: String): String = "$key#background"

    fun ensureLoaded() {
        if (!hasLoaded) loadFromDisk()
    }

    fun onProfileChanged() = loadFromDisk()

    fun clearLocalState() {
        hasLoaded = false
        show(emptyMap())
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

    /** The picked address for a picture that is about to load, or null to load it as it is. */
    fun replacementFor(imageUrl: String): String? {
        ensureLoaded()
        val current = _choices.value
        if (current.isEmpty()) return null
        val chosen = catalogImageId.find(imageUrl)?.destructured?.let { (kind, id) ->
            current[if (kind == "background") backgroundKey(id) else id]?.url
        } ?: urlByOriginal[imageUrl]
        return chosen?.takeIf { it != imageUrl }
    }

    private fun show(choices: Map<String, PosterChoice>) {
        urlByOriginal = buildMap {
            choices.values.forEach { choice -> choice.originals.forEach { put(it, choice.url) } }
        }
        _choices.value = choices
    }

    private fun save(choices: Map<String, PosterChoice>) {
        show(choices)
        CustomPosterUrlStorage.saveChoices(choices.takeIf { it.isNotEmpty() }?.let { json.encodeToString(it) })
    }

    private fun loadFromDisk() {
        show(
            CustomPosterUrlStorage.loadChoices()
                ?.let { payload -> runCatching { json.decodeFromString<Map<String, PosterChoice>>(payload) }.getOrNull() }
                .orEmpty(),
        )
        hasLoaded = true
    }
}

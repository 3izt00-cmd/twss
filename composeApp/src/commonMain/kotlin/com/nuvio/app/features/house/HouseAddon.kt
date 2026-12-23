package com.nuvio.app.features.house

import com.nuvio.app.core.storage.ProfileScopedKey
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.profiles.ProfilePinCrypto
import com.nuvio.app.features.share.ShareConfig
import com.nuvio.app.features.share.ShareRepository
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** How the platforms' tiles are drawn; the server draws them (share-server/worker.js). */
internal enum class PlatformLook(val key: String, val shape: String = "landscape") {
    /** Every platform's own name, as it writes it, on its own colour. */
    Own("wide"),
    Colour("colour"),
    Dark("dark"),
    Light("light"),
    Line("line"),
}

@Serializable
private data class HouseRecord(
    val hasGivenAddons: Boolean = false,
    /** What each ready folder row looked like when it was given, to tell whether it was changed since. */
    val rows: Map<String, String> = emptyMap(),
)

@Serializable
private data class MetaAnswer(val meta: MetaGenres)

@Serializable
private data class MetaGenres(val genres: List<String> = emptyList())

/**
 * The app's own addon and its ready rows. Everyone gets them once: what a person removes stays
 * removed, and a row they changed is theirs and is not written over.
 */
internal object HouseAddon {
    const val PLATFORMS_ROW = "twss-platforms"
    private const val SUBTITLES = "https://opensubtitles-v3.strem.io/manifest.json"
    private const val KEY = "house_given"
    private val lookInAddress = Regex("/cover/([a-z]+)/")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val base: String? get() = ShareConfig.SERVER_URL.trimEnd('/').takeIf { it.startsWith("https://") }?.let { "$it/addon" }

    /** Called once a profile is open, and again when the app's language changes. */
    suspend fun settleIn(isArabic: Boolean) {
        val server = base ?: return
        val base = "$server/${if (isArabic) "ar" else "en"}"
        val otherAddress = "$server/${if (isArabic) "en" else "ar"}/manifest.json"
        AddonRepository.initialize()
        CollectionRepository.initialize()
        val key = ProfileScopedKey.of(KEY)
        var record = HouseStorage.load(key)?.let { runCatching { json.decodeFromString<HouseRecord>(it) }.getOrNull() } ?: HouseRecord()
        val address = "$base/manifest.json"
        if (!record.hasGivenAddons) {
            // Whoever came in with a code has subtitles from its owner; the lists are everybody's.
            AddonRepository.addReady(if (ShareRepository.isGuest) listOf(address) else listOf(address, SUBTITLES))
            record = record.copy(hasGivenAddons = true)
            HouseStorage.save(key, json.encodeToString(record))
        }
        AddonRepository.moveTo(otherAddress, address)
        // Without the addon its rows would open on nothing.
        if (AddonRepository.uiState.value.addons.none { it.manifestUrl == address }) return
        val ready = fetchRows("$base/collections.json?v=2") ?: return
        // The person may have been changed while the server was answering.
        if (key != ProfileScopedKey.of(KEY)) return
        ready.forEach { row ->
            val now = digest(row)
            val given = record.rows[row.id]
            val here = CollectionRepository.getCollection(row.id)
            when {
                given == null && here == null -> CollectionRepository.addCollection(row)
                given != null && given != now && here != null && (digest(here) == given || digestBeforeScenes(here) == given) ->
                    CollectionRepository.updateCollection(row.drawnAs(lookOf(here)).copy(pinToTop = here.pinToTop))
                given == now -> return@forEach
                // Removed or changed by the person: noted as seen, and left alone.
                else -> Unit
            }
            record = record.copy(rows = record.rows + (row.id to now))
        }
        HouseStorage.save(key, json.encodeToString(record))
    }

    fun address(isArabic: Boolean): String? = base?.let { "$it/${if (isArabic) "ar" else "en"}/manifest.json" }

    /** In English, as [com.nuvio.app.features.pick.Taste] knows them. */
    suspend fun genresOf(type: String, id: String): List<String>? {
        val answer = httpRequestRaw(method = "GET", url = "${base ?: return null}/en/meta/$type/$id.json", headers = mapOf("Accept" to "application/json"), body = "")
        return if (answer.status == 200) json.decodeFromString<MetaAnswer>(answer.body).meta.genres else null
    }

    /** The app gives this one to everybody itself, so it does not travel with a code. */
    fun isOwn(manifestUrl: String): Boolean = base?.let { manifestUrl == "$it/ar/manifest.json" || manifestUrl == "$it/en/manifest.json" } == true

    fun isCover(url: String?): Boolean = url != null && lookInAddress.containsMatchIn(url)

    fun lookOf(row: Collection): PlatformLook {
        val found = row.folders.firstNotNullOfOrNull { folder -> folder.coverImageUrl?.let(lookInAddress::find)?.groupValues?.get(1) }
        return PlatformLook.entries.firstOrNull { it.key == found } ?: PlatformLook.Own
    }

    fun setLook(look: PlatformLook) {
        val row = CollectionRepository.getCollection(PLATFORMS_ROW) ?: return
        if (lookOf(row) != look) CollectionRepository.updateCollection(row.drawnAs(look))
    }

    private fun Collection.drawnAs(look: PlatformLook): Collection =
        copy(
            folders = folders.map { folder ->
                val cover = folder.coverImageUrl
                if (cover == null || !cover.contains(lookInAddress)) return@map folder
                folder.copy(coverImageUrl = cover.replace(lookInAddress, "/cover/${look.key}/"), tileShape = look.shape)
            },
        )

    /** The tiles' look and the row's place are the person's choice, not a change to the row. */
    private fun digest(row: Collection): String =
        ProfilePinCrypto.sha256Hex(json.encodeToString(row.drawnAs(PlatformLook.Own).copy(pinToTop = false))).take(16)

    /** The same, as 1.1.0-beta.38 and older wrote it down: square signs, and tiles that held no tiles. */
    private fun digestBeforeScenes(row: Collection): String {
        val drawn = row.copy(
            folders = row.folders.map { folder ->
                val cover = folder.coverImageUrl
                if (cover == null || !cover.contains(lookInAddress)) return@map folder
                folder.copy(coverImageUrl = cover.replace(lookInAddress, "/cover/logo/"), tileShape = "square")
            },
        )
        val tree = json.encodeToJsonElement(drawn).jsonObject.mapValues { (name, value) ->
            if (name != "folders") return@mapValues value
            JsonArray(value.jsonArray.map { JsonObject(it.jsonObject - setOf("folders", "tint", "note")) })
        }
        return ProfilePinCrypto.sha256Hex(JsonObject(tree).toString()).take(16)
    }

    private suspend fun fetchRows(url: String): List<Collection>? =
        try {
            val answer = httpRequestRaw(method = "GET", url = url, headers = mapOf("Accept" to "application/json"), body = "")
            if (answer.status == 200) json.decodeFromString<List<Collection>>(answer.body) else null
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }
}

/** Remembers for each profile what it was given. */
internal expect object HouseStorage {
    fun load(key: String): String?
    fun save(key: String, payload: String)
}

package com.nuvio.app.features.house

import com.nuvio.app.core.poster.PosterChoiceRepository
import com.nuvio.app.core.storage.ProfileScopedKey
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.profiles.ProfilePinCrypto
import com.nuvio.app.features.share.ShareConfig
import com.nuvio.app.features.share.ShareRepository
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** How the platforms' tiles are drawn; the server has the pictures (share-server/covers.js). */
internal enum class PlatformLook(val key: String, val shape: String = "landscape") {
    /** Every platform's own name, as it writes it, on its own colour. */
    Own("wide"),
    /** The icon of its app. */
    Icon("icon"),
    /** The icon over the posters of what it shows. */
    Wall("wall"),
    /** Its name under a picture of its best known series. */
    Show("show"),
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
private data class PicturesAnswer(val pictures: List<String> = emptyList())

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

    /** Up to 1.1.0-beta.47 the collections stood inside one another in this row. */
    internal const val NESTED_ROW = "twss-shelves"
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
        moveOffOldLooks()
        val ready = fetchRows("$base/collections.json?v=3") ?: return
        // The person may have been changed while the server was answering.
        if (key != ProfileScopedKey.of(KEY)) return
        val nested = CollectionRepository.getCollection(NESTED_ROW)
        if (nested != null) CollectionRepository.removeCollection(NESTED_ROW)
        record = record.copy(rows = rowsAfterNested(record.rows, isNestedHere = nested != null, ready = ready.associate { it.id to digest(it) }))
        var others: List<Collection>? = null
        ready.forEach { row ->
            val now = digest(row)
            val given = record.rows[row.id]
            val here = CollectionRepository.getCollection(row.id)
            when {
                given == null && here == null ->
                    CollectionRepository.addCollection(if (nested != null) row.copy(pinToTop = nested.pinToTop) else row)
                given != null && given != now && here != null && (digest(here) == given || digestBeforeScenes(here) == given) ->
                    CollectionRepository.updateCollection(row.drawnAs(lookOf(here)).copy(pinToTop = here.pinToTop))
                // A row that was changed keeps its changes, but not the names of the language the app was in then.
                here != null && here.title != row.title -> {
                    val before = others ?: fetchRows("${otherAddress.removeSuffix("manifest.json")}collections.json?v=3").orEmpty().also { others = it }
                    if (key != ProfileScopedKey.of(KEY)) return
                    before.firstOrNull { it.id == row.id && it.title == here.title }?.let { CollectionRepository.updateCollection(here.renamed(it, row)) }
                }
                // Removed or changed by the person: noted as seen, and left alone.
                else -> Unit
            }
            if (given != now) record = record.copy(rows = record.rows + (row.id to now))
        }
        HouseStorage.save(key, json.encodeToString(record))
    }

    /** Up to 1.1.0-beta.48 the platforms could also stand as plain names on a colour. */
    private fun moveOffOldLooks() {
        val row = CollectionRepository.getCollection(PLATFORMS_ROW) ?: return
        if (hasOldLook(row)) CollectionRepository.updateCollection(row.drawnAs(PlatformLook.Own))
    }

    internal fun hasOldLook(row: Collection): Boolean = row.folders.any { folder ->
        folder.coverImageUrl?.let(lookInAddress::find)?.groupValues?.get(1) in setOf("colour", "dark", "light", "line")
    }

    /** What the first platform looks like that way, to choose by. */
    fun sampleOf(look: PlatformLook): String? = base?.let { "$it/en/cover/${look.key}/0.svg" }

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

    /** The key of a picture picked for one tile, in [PosterChoiceRepository]; the row itself stays as it was given. */
    fun tileKey(folderId: String): String = "tile:$folderId"

    /** Where the server lists the pictures a ready tile can wear; null for a person's own folder. */
    fun picturesAddress(folderId: String, base: String? = this.base): String? {
        val ready = folderId.removePrefix("twss-").takeIf { it != folderId && '-' in it } ?: return null
        return base?.let { "$it/en/pictures/${ready.substringBefore('-')}/${ready.substringAfter('-').encodeURLPathPart()}.json" }
    }

    suspend fun picturesOf(folderId: String): List<String> =
        try {
            val url = picturesAddress(folderId) ?: return emptyList()
            val answer = httpRequestRaw(method = "GET", url = url, headers = mapOf("Accept" to "application/json"), body = "")
            if (answer.status == 200) json.decodeFromString<PicturesAnswer>(answer.body).pictures else emptyList()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            emptyList()
        }

    fun setLook(look: PlatformLook) {
        val row = CollectionRepository.getCollection(PLATFORMS_ROW) ?: return
        // One look for all of them: what was picked for one alone gives way.
        row.folders.forEach { PosterChoiceRepository.reset(tileKey(it.id)) }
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

/**
 * What was given, once each collection has a row of its own. Whoever had taken the one row out had
 * enough of them, so the new ones count as given and do not come.
 */
internal fun rowsAfterNested(given: Map<String, String>, isNestedHere: Boolean, ready: Map<String, String>): Map<String, String> = when {
    HouseAddon.NESTED_ROW !in given -> given
    isNestedHere -> given - HouseAddon.NESTED_ROW
    else -> ready.filterKeys { it !in given } + given - HouseAddon.NESTED_ROW
}

/** The names of [before] turned into those of [now]; whatever a person called differently stays. */
internal fun Collection.renamed(before: Collection, now: Collection): Collection {
    val old = before.folders.associateBy { it.id }
    val new = now.folders.associateBy { it.id }
    return copy(
        title = if (title == before.title) now.title else title,
        folders = folders.map { folder ->
            val was = old[folder.id] ?: return@map folder
            val becomes = new[folder.id] ?: return@map folder
            folder.copy(
                title = if (folder.title == was.title) becomes.title else folder.title,
                note = if (folder.note == was.note) becomes.note else folder.note,
            )
        },
    )
}

/** Remembers for each profile what it was given. */
internal expect object HouseStorage {
    fun load(key: String): String?
    fun save(key: String, payload: String)
}

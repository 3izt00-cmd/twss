package com.nuvio.app.features.downloads

import com.nuvio.app.features.addons.httpGetTextWithHeaders
import com.nuvio.app.features.player.PlayerSubtitleCueParser
import com.nuvio.app.features.player.languageMatchesPreference
import com.nuvio.app.features.player.loadAddonSubtitles
import com.nuvio.app.features.streams.StreamSubtitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.downloads_no_subtitles
import org.jetbrains.compose.resources.getString

/** No subtitle came for a download that must have one. Asking again at once would not help. */
internal class MissingDownloadSubtitlesException(message: String) : IllegalStateException(message)

internal object DownloadSubtitles {
    private const val MAX_PER_SOURCE = 3
    private const val SOURCE_TIMEOUT_MS = 25_000L
    /** The owner's choice: a download comes with Arabic. */
    private val WANTED_LANGUAGES = listOf("ar")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun prepare(item: DownloadItem, localVideoUri: String): Unit = withContext(Dispatchers.Default) {
        val storage = DownloadSubtitleStorage(localVideoUri)
        val manifest = readManifest(storage)
        val saved = manifest.tracks.filter { storage.localFileUri(it.fileName) != null }.toMutableList()
        val wanted = if (item.requiresSubtitles) WANTED_LANGUAGES else emptyList()
        if (manifest.complete && saved.size == manifest.tracks.size &&
            (!item.requiresSubtitles || hasWantedSubtitle(saved.map { it.language }, wanted))
        ) return@withContext
        var nextFileIndex = (saved.maxOfOrNull { it.fileName.substringBefore('.').toIntOrNull() ?: -1 } ?: -1) + 1
        // Every subtitle addon the person has is asked, and each gives a few, so one slow or poor source is no matter.
        val sources = listOf(item.sourceSubtitles) +
            loadAddonSubtitles(item.subtitleRequests, timeoutMs = SOURCE_TIMEOUT_MS)
                .groupBy { it.addonName }.values
                .map { found -> found.map { StreamSubtitle(url = it.url, language = it.language, name = it.display) } }
        val sourceByUrl = buildMap { sources.forEachIndexed { index, found -> found.forEach { if (it.url !in this) put(it.url, index) } } }
        fun kindOf(url: String, language: String) = sourceByUrl[url] to language
        val pending = interleaved(sources)
            .distinctBy { it.url }
            .filter { subtitle ->
                (subtitle.url.startsWith("https://", true) || subtitle.url.startsWith("http://", true)) &&
                    saved.none { it.sourceUrl == subtitle.url } &&
                    (wanted.isEmpty() || hasWantedSubtitle(listOf(subtitle.language), wanted))
            }
        val waiting = ArrayDeque(pending)
        while (waiting.isNotEmpty()) {
            val batch = mutableListOf<StreamSubtitle>()
            while (batch.size < 4 && waiting.isNotEmpty()) {
                val next = waiting.removeFirst()
                val kind = kindOf(next.url, next.language)
                val alike = saved.count { kindOf(it.sourceUrl, it.language) == kind } + batch.count { kindOf(it.url, it.language) == kind }
                if (alike < MAX_PER_SOURCE) batch += next
            }
            if (batch.isEmpty()) break
            val fetched = coroutineScope {
                batch.map { subtitle ->
                    async {
                        val body = try {
                            withTimeoutOrNull(15_000L) {
                                httpGetTextWithHeaders(subtitle.url, subtitle.headers.orEmpty())
                            }?.takeIf { it.isNotBlank() && PlayerSubtitleCueParser.parse(it, subtitle.url).isNotEmpty() }
                        } catch (error: Exception) {
                            if (error is CancellationException) throw error
                            null
                        }
                        subtitle to body
                    }
                }.awaitAll()
            }
            for ((subtitle, body) in fetched) {
                currentCoroutineContext().ensureActive()
                if (body == null) continue
                val extension = PlayerSubtitleCueParser.fileExtension(body, subtitle.url)
                val fileName = "${nextFileIndex++}.$extension"
                try {
                    storage.write(fileName, body)
                    saved += DownloadedSubtitle(subtitle.url, fileName, subtitle.language, subtitle.name)
                    storage.write("manifest.json", json.encodeToString(SubtitleManifest(tracks = saved.toList())))
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                }
            }
        }
        currentCoroutineContext().ensureActive()
        runCatching {
            storage.write("manifest.json", json.encodeToString(SubtitleManifest(complete = true, tracks = saved)))
        }
        if (item.requiresSubtitles && !hasWantedSubtitle(saved.map { it.language }, wanted)) {
            throw MissingDownloadSubtitlesException(getString(Res.string.downloads_no_subtitles))
        }
    }

    fun localSubtitles(localVideoUri: String): List<StreamSubtitle> {
        if (!localVideoUri.startsWith("file:")) return emptyList()
        val storage = DownloadSubtitleStorage(localVideoUri)
        return readManifest(storage).tracks.mapNotNull { track ->
            val uri = storage.localFileUri(track.fileName) ?: return@mapNotNull null
            StreamSubtitle(url = uri, language = track.language, name = track.name)
        }
    }

    private fun readManifest(storage: DownloadSubtitleStorage): SubtitleManifest =
        runCatching {
            storage.read("manifest.json")?.let { json.decodeFromString<SubtitleManifest>(it) }
        }.getOrNull() ?: SubtitleManifest()
}

/** The first of every source, then the second of every source, and so on. */
internal fun <T> interleaved(sources: List<List<T>>): List<T> =
    (0 until (sources.maxOfOrNull { it.size } ?: 0)).flatMap { place -> sources.mapNotNull { it.getOrNull(place) } }

/** Addons write a language as they like: "ara", "Arabic", "العربية"; none wanted means that any will do. */
internal fun hasWantedSubtitle(languages: List<String>, wanted: List<String>): Boolean =
    languages.isNotEmpty() && (wanted.isEmpty() || languages.any { one ->
        wanted.any { languageMatchesPreference(one, it) || (it == "ar" && (one.contains("arab", ignoreCase = true) || "عرب" in one)) }
    })

@Serializable
private data class SubtitleManifest(
    val complete: Boolean = false,
    val tracks: List<DownloadedSubtitle> = emptyList(),
)

@Serializable
private data class DownloadedSubtitle(
    val sourceUrl: String,
    val fileName: String,
    val language: String,
    val name: String? = null,
)

internal expect class DownloadSubtitleStorage(localVideoUri: String) {
    fun read(fileName: String): String?
    fun write(fileName: String, text: String)
    fun localFileUri(fileName: String): String?
    fun remove()
}

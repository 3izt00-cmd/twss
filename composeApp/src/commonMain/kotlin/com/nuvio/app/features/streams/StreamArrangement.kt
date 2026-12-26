package com.nuvio.app.features.streams

import com.nuvio.app.features.debrid.DebridStreamAudioChannel
import com.nuvio.app.features.debrid.DebridStreamAudioTag
import com.nuvio.app.features.debrid.DebridStreamEncode
import com.nuvio.app.features.debrid.DebridStreamMetadata
import com.nuvio.app.features.debrid.DebridStreamPreferences
import com.nuvio.app.features.debrid.DebridStreamQuality
import com.nuvio.app.features.debrid.DebridStreamVisualTag
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class StreamSort { BEST, QUALITY, SMALLEST, LARGEST, ADDONS }
enum class StreamClarity { UHD, FULL_HD, HD, SD }
enum class StreamPicture { DOLBY_VISION, HDR, SDR }
enum class StreamSound { ATMOS, SURROUND, STEREO }

/** An empty set lets everything through. */
@Serializable
data class StreamArrangement(
    val sort: StreamSort = StreamSort.BEST,
    val clarity: Set<StreamClarity> = emptySet(),
    val picture: Set<StreamPicture> = emptySet(),
    val sound: Set<StreamSound> = emptySet(),
    /** [StreamSubtitles.BUILT_IN] takes any language, Arabic included. */
    val subtitles: StreamSubtitles? = null,
    val maxSizeGb: Int? = null,
    val instantOnly: Boolean = false,
    val hidePoor: Boolean = false,
) {
    val filterCount: Int
        get() = clarity.size + picture.size + sound.size +
            listOf(subtitles != null, maxSizeGb != null, instantOnly, hidePoor).count { it }
}

object StreamArrangementRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val _arrangement = MutableStateFlow(StreamArrangement())
    val arrangement: StateFlow<StreamArrangement> = _arrangement.asStateFlow()
    private var hasLoaded = false

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        StreamArrangementStorage.load()
            ?.let { payload -> runCatching { json.decodeFromString<StreamArrangement>(payload) }.getOrNull() }
            ?.let { _arrangement.value = it }
    }

    fun set(value: StreamArrangement) {
        _arrangement.value = value
        StreamArrangementStorage.save(json.encodeToString(value))
    }

    fun clearLocalState() {
        hasLoaded = false
        _arrangement.value = StreamArrangement()
    }
}

/** What a source says about itself. Null means it does not say. */
internal data class StreamFacts(
    val height: Int?,
    val picture: StreamPicture,
    val sound: StreamSound?,
    val codec: String?,
    val quality: DebridStreamQuality,
    val sizeBytes: Long?,
    val isInstant: Boolean,
    val subtitles: StreamSubtitles?,
) {
    val clarity: StreamClarity?
        get() = when {
            height == null -> null
            height >= 2160 -> StreamClarity.UHD
            height >= 1080 -> StreamClarity.FULL_HD
            height >= 720 -> StreamClarity.HD
            else -> StreamClarity.SD
        }

    /** Filmed off a cinema screen, or a preview copy. */
    val isPoor: Boolean
        get() = quality in setOf(
            DebridStreamQuality.CAM,
            DebridStreamQuality.TS,
            DebridStreamQuality.TC,
            DebridStreamQuality.SCR,
        )

    val sizeGb: Double? get() = sizeBytes?.let { it / GIB }
}

private const val GIB = 1024.0 * 1024.0 * 1024.0
private val statedSize = Regex("(\\d+(?:[.,]\\d+)?)\\s*(TB|GB|MB|GiB|MiB)\\b", RegexOption.IGNORE_CASE)
// "HDCAM", "CAMRip", "HDTS", "HD-TC", "TeleSync": written in more ways than the plain words.
private val cinemaCopy = Regex("(?:^|[^a-z0-9])(?:(?:hd[ ._-]?)?cam(?:[ ._-]?rip)?|hd[ ._-]?t[sc]|tele(?:sync|cine))(?:[^a-z0-9]|\$)", RegexOption.IGNORE_CASE)
private val surroundChannels = setOf(
    DebridStreamAudioChannel.CH_5_1,
    DebridStreamAudioChannel.CH_6_1,
    DebridStreamAudioChannel.CH_7_1,
)

internal fun statedSizeBytes(text: String): Long? {
    val (amount, unit) = statedSize.find(text)?.destructured ?: return null
    val number = amount.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val scale = when (unit.lowercase().first()) {
        't' -> GIB * 1024
        'g' -> GIB
        else -> GIB / 1024
    }
    return (number * scale).toLong()
}

internal fun StreamItem.readFacts(): StreamFacts {
    val facts = DebridStreamMetadata.facts(this, DebridStreamPreferences())
    return StreamFacts(
        height = facts.resolution.value.takeIf { it > 0 },
        picture = when {
            DebridStreamVisualTag.DV in facts.visualTags -> StreamPicture.DOLBY_VISION
            DebridStreamVisualTag.HDR in facts.visualTags || DebridStreamVisualTag.HDR10 in facts.visualTags ->
                StreamPicture.HDR
            else -> StreamPicture.SDR
        },
        sound = when {
            DebridStreamAudioTag.ATMOS in facts.audioTags -> StreamSound.ATMOS
            facts.audioChannels.any(surroundChannels::contains) -> StreamSound.SURROUND
            DebridStreamAudioChannel.CH_2_0 in facts.audioChannels -> StreamSound.STEREO
            else -> null
        },
        codec = facts.encode.takeIf { it != DebridStreamEncode.UNKNOWN }?.label,
        quality = if (cinemaCopy.containsMatchIn(listOfNotNull(name, title, description, behaviorHints.filename).joinToString(" "))) DebridStreamQuality.CAM else facts.quality,
        sizeBytes = facts.size ?: statedSizeBytes(listOfNotNull(name, title, description).joinToString(" ")),
        isInstant = playableDirectUrl != null || serverTarget != null || isCachedDebridTorrentStream ||
            clientResolve?.isCached == true,
        subtitles = subtitlesIn(
            text = listOfNotNull(name, title, description, behaviorHints.filename).joinToString("\n"),
            attachedLanguages = externalSubtitles.map(StreamSubtitle::language),
        ),
    )
}

internal fun StreamArrangement.allows(facts: StreamFacts): Boolean =
    (clarity.isEmpty() || facts.clarity in clarity) &&
        (picture.isEmpty() || facts.picture in picture) &&
        (sound.isEmpty() || facts.sound in sound) &&
        (subtitles == null || facts.subtitles == subtitles ||
            subtitles == StreamSubtitles.BUILT_IN && facts.subtitles != null) &&
        (maxSizeGb == null || facts.sizeGb.let { it != null && it <= maxSizeGb }) &&
        (!instantOnly || facts.isInstant) &&
        (!hidePoor || !facts.isPoor)

/** Clear on a phone or tablet without being heavier than it needs to be. */
private val easiestToWatch: Comparator<StreamFacts> = compareBy<StreamFacts>(
    { it.isPoor },
    { !it.isInstant },
    { it.subtitles?.ordinal ?: StreamSubtitles.entries.size },
    { facts ->
        when (facts.clarity) {
            StreamClarity.FULL_HD -> 0
            StreamClarity.UHD -> 1
            StreamClarity.HD -> 2
            StreamClarity.SD -> 3
            null -> 4
        }
    },
    // Newer phones play AV1 well, older ones struggle with it.
    { it.codec == DebridStreamEncode.AV1.label },
    { it.quality.ordinal },
    { facts -> facts.sizeGb?.let { abs(it - IDEAL_SIZE_GB) } ?: Double.MAX_VALUE },
)
private const val IDEAL_SIZE_GB = 4.0

private val finest: Comparator<StreamFacts> = compareBy<StreamFacts>(
    { it.isPoor },
    { -(it.height ?: 0) },
    { it.picture.ordinal },
    { it.quality.ordinal },
    { -(it.sizeBytes ?: 0L) },
)

internal data class ArrangedStreams(
    /** Everything in one list, or null to show the sources addon by addon. */
    val streams: List<StreamItem>?,
    val groups: List<AddonStreamGroup>,
    val best: StreamItem?,
    val bestFacts: StreamFacts?,
    val hiddenCount: Int,
)

internal fun arrangeStreams(
    groups: List<AddonStreamGroup>,
    arrangement: StreamArrangement,
    factsOf: (StreamItem) -> StreamFacts,
    canPlay: (StreamItem) -> Boolean,
): ArrangedStreams {
    val kept = groups.map { group ->
        if (arrangement.filterCount == 0) group
        else group.copy(streams = group.streams.filter { arrangement.allows(factsOf(it)) })
    }
    val all = kept.flatMap(AddonStreamGroup::streams)
    val best = all.filter(canPlay).minWithOrNull(compareBy(easiestToWatch, factsOf))
    val sorted = when (arrangement.sort) {
        StreamSort.ADDONS -> null
        StreamSort.BEST -> all.sortedWith(compareBy(easiestToWatch, factsOf))
        StreamSort.QUALITY -> all.sortedWith(compareBy(finest, factsOf))
        StreamSort.SMALLEST -> all.sortedBy { factsOf(it).sizeBytes ?: Long.MAX_VALUE }
        StreamSort.LARGEST -> all.sortedByDescending { factsOf(it).sizeBytes ?: 0L }
    }
    return ArrangedStreams(
        streams = sorted,
        groups = kept,
        best = best,
        bestFacts = best?.let(factsOf),
        hiddenCount = groups.sumOf { it.streams.size } - all.size,
    )
}

package com.nuvio.app.features.streams

import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.debrid.DebridStreamEncode
import com.nuvio.app.features.share.ShareConfig
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** What this device plays without struggling. */
internal data class DeviceStrength(
    /** The shorter side of the picture it can show. */
    val screenHeight: Int = 1080,
    /** The tallest film its own chip decodes. */
    val maxHeight: Int = 1080,
    val playsHevc: Boolean = true,
    val playsAv1: Boolean = false,
    val showsDolbyVision: Boolean = false,
)

internal expect object SmartDevice {
    fun read(): DeviceStrength
}

/** Picks the source by itself: the clearest one that this connection carries and this device plays. */
internal object SmartPlay {
    private const val KEEP_FOR_MS = 10 * 60 * 1000L
    private const val LIMIT_MS = 5_000L
    private const val SMALL = 256 * 1024
    private const val LARGE = 4 * 1024 * 1024
    private const val AIM_MS = 1_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private var measuredAt: TimeSource.Monotonic.ValueTimeMark? = null

    /** Megabits a second, or null while nothing is known. */
    @Volatile
    private var measured: Double? = null
    /** Goes down each time a film had to stop and wait, whatever the measurement said. */
    @Volatile
    private var trust = 1.0
    val device: DeviceStrength by lazy { runCatching(SmartDevice::read).getOrDefault(DeviceStrength()) }
    val speedMbps: Double? get() = measured?.let { it * trust }

    /** Takes a few seconds at most, and nothing when it was done a moment ago. */
    suspend fun measure() = lock.withLock {
        if (measuredAt?.let { it.elapsedNow().inWholeMilliseconds < KEEP_FOR_MS } == true) return@withLock
        val found = measureNow() ?: return@withLock
        measured = found
        trust = 1.0
        measuredAt = TimeSource.Monotonic.markNow()
    }

    fun filmHadToWait() {
        trust = (trust * 0.7).coerceAtLeast(0.25)
    }

    private suspend fun measureNow(): Double? {
        if (!SERVER.startsWith("https://")) return null
        // Opens the line, then sees how long an answer takes before anything comes with it.
        fetch(1, LIMIT_MS).let { if (it == null) return SLOWEST_MBPS else if (it < 0) return null }
        val delay = fetch(1, LIMIT_MS)?.takeIf { it > 0 } ?: 0
        val first = fetch(SMALL, LIMIT_MS)?.let { if (it < 0) return null else (it - delay).coerceAtLeast(1) }
            ?: return SLOWEST_MBPS
        // As much as should take about a second, so a slow line is not kept busy by this.
        val size = (SMALL * AIM_MS / first).coerceAtMost(LARGE.toLong()).toInt()
        if (size < 2 * SMALL) return mbps(SMALL, first)
        val took = fetch(size, LIMIT_MS - 1_000) ?: return mbps(size, LIMIT_MS - 1_000) * 0.6
        return if (took < 0) null else mbps(size, (took - delay).coerceAtLeast(1))
    }

    /** Milliseconds; null when it took too long, below zero when it failed. */
    private suspend fun fetch(bytes: Int, limitMs: Long): Long? {
        // On its own, because a request already on its way does not stop at once when it is told to.
        val request = scope.async { timed(bytes) }
        return withTimeoutOrNull(limitMs) { request.await() }.also { if (it == null) request.cancel() }
    }

    private suspend fun timed(bytes: Int): Long {
        val start = TimeSource.Monotonic.markNow()
        return try {
            val answer = httpRequestRaw("GET", "$SERVER/speed/$bytes", emptyMap(), "", maxResponseBodyBytes = bytes + 1)
            if (answer.status == 200 && answer.bodyBytes.size >= bytes) start.elapsedNow().inWholeMilliseconds.coerceAtLeast(1) else -1L
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            -1L
        }
    }

    private fun mbps(bytes: Int, ms: Long) = bytes * 8.0 / 1000.0 / ms
    private const val SLOWEST_MBPS = 1.0
    private val SERVER get() = ShareConfig.SERVER_URL.trimEnd('/')
}

/** Unknown speed counts as an ordinary home line. */
private const val ORDINARY_MBPS = 15.0
/** A film needs room above its average for its busy scenes. */
private const val HEADROOM = 1.5
private const val MOVIE_MINUTES = 115.0
private const val EPISODE_MINUTES = 45.0
/** Larger than an episode is, so it is the whole season's size. */
private const val SEASON_GB = 25.0

internal fun StreamFacts.neededMbps(isEpisode: Boolean): Double {
    val size = sizeBytes?.takeUnless { isEpisode && (sizeGb ?: 0.0) > SEASON_GB }
    if (size != null) return size * 8.0 / 1_000_000.0 / ((if (isEpisode) EPISODE_MINUTES else MOVIE_MINUTES) * 60.0)
    return when (clarity) {
        StreamClarity.UHD -> 25.0
        StreamClarity.FULL_HD, null -> 8.0
        StreamClarity.HD -> 4.0
        StreamClarity.SD -> 2.0
    }
}

internal fun DeviceStrength.plays(facts: StreamFacts): Boolean = when {
    (facts.height ?: 0) > maxHeight -> false
    facts.codec == DebridStreamEncode.AV1.label -> playsAv1
    facts.codec == DebridStreamEncode.HEVC.label || facts.clarity == StreamClarity.UHD -> playsHevc
    else -> true
}

/** 4K once the line is known to carry it, on any device whose chip plays it. */
private fun DeviceStrength.clarities(isSpeedKnown: Boolean): List<StreamClarity> = when {
    isSpeedKnown && maxHeight >= 2160 && playsHevc && screenHeight >= 1000 -> listOf(StreamClarity.UHD, StreamClarity.FULL_HD, StreamClarity.HD, StreamClarity.SD)
    screenHeight >= 1000 -> listOf(StreamClarity.FULL_HD, StreamClarity.UHD, StreamClarity.HD, StreamClarity.SD)
    else -> listOf(StreamClarity.HD, StreamClarity.FULL_HD, StreamClarity.SD, StreamClarity.UHD)
}

/** The first is the one to play, the rest are what to try after it. */
internal fun smartOrder(
    streams: List<StreamItem>,
    isEpisode: Boolean,
    speedMbps: Double? = SmartPlay.speedMbps,
    device: DeviceStrength = SmartPlay.device,
    arrangement: StreamArrangement = StreamArrangementRepository.apply { ensureLoaded() }.arrangement.value,
    factsOf: (StreamItem) -> StreamFacts = StreamItem::readFacts,
): List<StreamItem> {
    val budget = (speedMbps ?: ORDINARY_MBPS) / HEADROOM
    val clarities = device.clarities(isSpeedKnown = speedMbps != null)
    // A small screen shows no more from a heavier file.
    val uhdMbps = if (device.screenHeight >= 1800) 25.0 else 14.0
    class Weighed(val stream: StreamItem) {
        val facts = factsOf(stream)
        val needs = facts.neededMbps(isEpisode)
        val fits = needs <= budget
    }
    return streams.map(::Weighed).sortedWith(
        compareBy<Weighed>(
            { !arrangement.allows(it.facts) },
            { it.facts.isPoor },
            { !it.facts.isInstant },
            { !device.plays(it.facts) },
            { !it.fits },
            // Nothing is light enough: the lightest is the closest to it.
            { if (it.fits) 0.0 else it.needs },
            { weighed -> clarities.indexOf(weighed.facts.clarity).let { if (it < 0) clarities.size else it } },
            { it.facts.subtitles?.ordinal ?: StreamSubtitles.entries.size },
            { it.facts.picture == StreamPicture.DOLBY_VISION && !device.showsDolbyVision },
            { it.facts.quality.ordinal },
            { abs(it.needs - minOf(budget, if (it.facts.clarity == StreamClarity.UHD) uhdMbps else 6.0)) },
        ),
    ).map { it.stream }
}

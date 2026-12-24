package com.nuvio.app.features.player

import co.touchlab.kermit.Logger
import com.nuvio.app.features.player.skip.AdultScenes
import com.nuvio.app.features.social.SocialRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_scene_saved
import org.jetbrains.compose.resources.getString

/** One press goes this far; a longer scene takes more presses. */
private const val SCENE_STEP_MS = 15_000L

/** The press comes a moment after the scene has begun. */
private const val REACTION_MS = 2_000L
private const val SETTLED_MS = 10_000L
private const val LANDING_MS = 30_000L
private const val LOOK_EVERY_MS = 500L
private const val MOVED_MS = 3_000L
private const val SHORTEST_SCENE_MS = 4_000L
private const val LONGEST_SCENE_MS = 1_200_000L

internal suspend fun PlayerScreenRuntime.adultTitleId(): String? {
    val isMovie = (contentType ?: parentMetaType).equals("movie", ignoreCase = true)
    if (isMovie) return AdultScenes.titleIdOf(parentMetaId, activeVideoId, null, null, null)
    val season = activeSeasonNumber ?: return null
    val episode = activeEpisodeNumber ?: return null
    val showImdbId = (metaUiState.meta ?: playerMeta)
        ?.takeIf { it.id == parentMetaId }
        ?.imdbId
        ?.takeIf { it.startsWith("tt") }
    return AdultScenes.titleIdOf(parentMetaId, activeVideoId, season, episode, showImdbId)
}

internal suspend fun PlayerScreenRuntime.loadAdultScenes() {
    if (!playerSettingsUiState.skipScenesEnabled) return
    val titleId = adultTitleId() ?: return
    adultScenes = AdultScenes.of(titleId)
    Logger.withTag("AdultScenes").i { "$titleId has ${adultScenes.size}" }
    if (adultScenes.isNotEmpty()) recomputeMergedSkipIntervals()
}

/**
 * For a scene nobody has timed: every press goes a bit further, and where the viewer settles is its
 * end. Going back shortens it, and going back to where it began means there was none.
 */
internal fun PlayerScreenRuntime.skipSceneNow() {
    val known = activeSkipInterval
    if (known != null && AdultScenes.isOne(known)) {
        skipInterval(known)
        return
    }
    if (partyBlocksControl()) return
    val marking = sceneMark?.takeIf { it.sourceUrl == activeSourceUrl }
    val fromMs = marking?.endMs ?: currentPlaybackPositionMs()
    val startMs = marking?.startMs ?: (fromMs - REACTION_MS).coerceAtLeast(0L)
    val durationMs = playbackSnapshot.durationMs
    val targetMs = (fromMs + SCENE_STEP_MS).let { if (durationMs > 0L) it.coerceAtMost(durationMs - 1) else it }
    if (targetMs <= fromMs) return
    sceneMark = SceneMark(activeSourceUrl, startMs, targetMs)
    lastManualSkipSeekPositions = fromMs to targetMs
    playerController?.seekTo(targetMs)
    scheduleProgressSyncAfterSeek()
    publishPartyPlayback(positionMs = targetMs)
    sceneMarkJob?.cancel()
    sceneMarkJob = scope.launch { keepSceneOnceSettled() }
}

private suspend fun PlayerScreenRuntime.keepSceneOnceSettled() {
    val begun = sceneMark ?: return
    val titleId = adultTitleId()
    var waited = 0L
    while (waited < LANDING_MS && kotlin.math.abs(playbackSnapshot.positionMs - begun.endMs) > MOVED_MS) {
        delay(LOOK_EVERY_MS)
        waited += LOOK_EVERY_MS
    }
    var endMs = begun.endMs
    var seenMs = playbackSnapshot.positionMs
    var settled = 0L
    while (settled < SETTLED_MS) {
        delay(LOOK_EVERY_MS)
        settled += LOOK_EVERY_MS
        val nowMs = playbackSnapshot.positionMs
        // Moved by hand, not by playing.
        if (kotlin.math.abs(nowMs - seenMs) > MOVED_MS) {
            endMs = nowMs
            settled = 0L
            sceneMark = begun.copy(endMs = nowMs)
        }
        seenMs = nowMs
    }
    sceneMark = null
    if (titleId == null || begun.sourceUrl != activeSourceUrl) return
    if (endMs - begun.startMs !in SHORTEST_SCENE_MS..LONGEST_SCENE_MS) return
    SocialRepository.markScene(titleId, (begun.startMs / 1000).toInt(), ((endMs + 999) / 1000).toInt())
    playerNotificationMessage = getString(Res.string.player_scene_saved)
    playerNotificationToken += 1L
    loadAdultScenes()
}

/** A scene being skipped by hand, until the viewer settles. */
internal data class SceneMark(val sourceUrl: String, val startMs: Long, val endMs: Long)

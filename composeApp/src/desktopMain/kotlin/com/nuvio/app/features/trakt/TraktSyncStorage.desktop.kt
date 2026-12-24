package com.nuvio.app.features.trakt

import com.nuvio.app.core.storage.DesktopStorage
import com.nuvio.app.core.storage.ProfileScopedKey

internal actual object TraktSyncStorage {
    private const val PAYLOAD = "trakt_sync_snapshot"
    private const val PLAYBACK = "trakt_sync_playback"
    private const val MAPPINGS = "trakt_episode_mappings"
    private val store = DesktopStorage.store("nuvio_trakt_sync")
    private val mappings = DesktopStorage.store("nuvio_trakt_episode_mappings")

    actual fun loadPayload(profileId: Int): String? = store.getString(ProfileScopedKey.of(PAYLOAD, profileId))

    actual fun savePayload(profileId: Int, payload: String) {
        store.putString(ProfileScopedKey.of(PAYLOAD, profileId), payload)
        store.remove(ProfileScopedKey.of(PLAYBACK, profileId))
    }

    actual fun loadPlayback(profileId: Int): String? = store.getString(ProfileScopedKey.of(PLAYBACK, profileId))

    actual fun savePlayback(profileId: Int, payload: String) = store.putString(ProfileScopedKey.of(PLAYBACK, profileId), payload)

    actual fun loadEpisodeMappings(profileId: Int): String? = mappings.getString(ProfileScopedKey.of(MAPPINGS, profileId))

    actual fun saveEpisodeMappings(profileId: Int, payload: String) =
        mappings.putString(ProfileScopedKey.of(MAPPINGS, profileId), payload)

    actual fun removeProfile(profileId: Int) {
        store.removeAll(listOf(PAYLOAD, PLAYBACK).map { ProfileScopedKey.of(it, profileId) })
        mappings.remove(ProfileScopedKey.of(MAPPINGS, profileId))
    }
}

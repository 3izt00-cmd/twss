package com.nuvio.app.features.reviews

import com.nuvio.app.core.storage.DesktopStorage

internal actual object LetterboxdStorage {
    private val store = DesktopStorage.store("nuvio_letterboxd")

    actual fun load(): String? = store.getString("letterboxd_account")

    actual fun save(payload: String?) = store.putString("letterboxd_account", payload)

    actual fun loadWatchlist(): String? = store.getString("letterboxd_watchlist")

    actual fun saveWatchlist(payload: String) = store.putString("letterboxd_watchlist", payload)
}

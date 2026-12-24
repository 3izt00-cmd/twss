package com.nuvio.app.features.reviews

import platform.Foundation.NSUserDefaults

internal actual object LetterboxdStorage {
    private const val payloadKey = "letterboxd_account"

    private const val watchlistKey = "letterboxd_watchlist"

    actual fun loadWatchlist(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(watchlistKey)

    actual fun saveWatchlist(payload: String) =
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = watchlistKey)

    actual fun load(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(payloadKey)

    actual fun save(payload: String?) {
        if (payload == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(payloadKey)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(payload, forKey = payloadKey)
        }
    }
}

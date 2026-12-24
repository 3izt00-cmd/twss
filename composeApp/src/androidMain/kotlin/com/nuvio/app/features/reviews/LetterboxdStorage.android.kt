package com.nuvio.app.features.reviews

import android.content.Context
import android.content.SharedPreferences

internal actual object LetterboxdStorage {
    private const val preferencesName = "nuvio_letterboxd"
    private const val payloadKey = "letterboxd_account"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadWatchlist(): String? = preferences?.getString("letterboxd_watchlist", null)

    actual fun saveWatchlist(payload: String) {
        preferences?.edit()?.putString("letterboxd_watchlist", payload)?.apply()
    }

    actual fun load(): String? = preferences?.getString(payloadKey, null)

    actual fun save(payload: String?) {
        preferences?.edit()?.apply {
            if (payload == null) remove(payloadKey) else putString(payloadKey, payload)
        }?.apply()
    }
}

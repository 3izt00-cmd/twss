package com.nuvio.app.features.stremio

import android.content.Context
import android.content.SharedPreferences

internal actual object StremioAccountStorage {
    private const val preferencesName = "nuvio_stremio_account"
    private const val sessionKey = "stremio_account_session"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadSession(): String? = preferences?.getString(sessionKey, null)

    actual fun saveSession(payload: String?) {
        preferences?.edit()?.apply {
            if (payload == null) remove(sessionKey) else putString(sessionKey, payload)
        }?.apply()
    }
}

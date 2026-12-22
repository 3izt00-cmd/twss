package com.nuvio.app.features.social

import android.content.Context
import android.content.SharedPreferences

internal actual object SocialStorage {
    private const val preferencesName = "nuvio_social"
    private const val payloadKey = "social_account"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun load(): String? = preferences?.getString(payloadKey, null)

    actual fun save(payload: String?) {
        preferences?.edit()?.apply {
            if (payload == null) remove(payloadKey) else putString(payloadKey, payload)
        }?.apply()
    }
}

package com.nuvio.app.features.share

import android.content.Context
import android.content.SharedPreferences

internal actual object ShareStorage {
    private const val preferencesName = "nuvio_share"
    private const val payloadKey = "share_codes"

    private const val givingName = "twss_device_share"
    private const val givingKey = "giving"

    private var preferences: SharedPreferences? = null
    private var givingPreferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        givingPreferences = context.getSharedPreferences(givingName, Context.MODE_PRIVATE)
    }

    actual fun load(): String? = preferences?.getString(payloadKey, null)

    actual fun save(payload: String?) {
        preferences?.edit()?.apply {
            if (payload == null) remove(payloadKey) else putString(payloadKey, payload)
        }?.apply()
    }

    actual fun loadGiving(): String? = givingPreferences?.getString(givingKey, null)

    actual fun saveGiving(payload: String) {
        givingPreferences?.edit()?.putString(givingKey, payload)?.apply()
    }
}

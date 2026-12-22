package com.nuvio.app.features.streams

import android.content.Context
import android.content.SharedPreferences

internal actual object StreamArrangementStorage {
    private const val preferencesName = "nuvio_stream_arrangement"
    private const val payloadKey = "stream_arrangement"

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

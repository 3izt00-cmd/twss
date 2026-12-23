package com.nuvio.app.features.house

import android.content.Context
import android.content.SharedPreferences

internal actual object HouseStorage {
    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences("nuvio_house", Context.MODE_PRIVATE)
    }

    actual fun load(key: String): String? = preferences?.getString(key, null)

    actual fun save(key: String, payload: String) {
        preferences?.edit()?.putString(key, payload)?.apply()
    }
}

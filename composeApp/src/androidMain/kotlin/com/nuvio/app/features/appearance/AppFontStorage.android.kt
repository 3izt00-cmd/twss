package com.nuvio.app.features.appearance

import android.content.Context
import android.content.SharedPreferences

internal actual object AppFontStorage {
    private const val fontKey = "font"
    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences("twss_device_font", Context.MODE_PRIVATE)
    }

    actual fun load(): String? = preferences?.getString(fontKey, null)

    actual fun save(name: String) {
        preferences?.edit()?.putString(fontKey, name)?.apply()
    }
}

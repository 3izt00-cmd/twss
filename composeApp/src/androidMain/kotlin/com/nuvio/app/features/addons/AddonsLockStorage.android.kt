package com.nuvio.app.features.addons

import android.content.Context
import android.content.SharedPreferences

internal actual object AddonsLockStorage {
    private const val preferencesName = "nuvio_addons_lock"
    private const val codeKey = "addons_lock_code"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadCode(): String? = preferences?.getString(codeKey, null)

    actual fun saveCode(payload: String?) {
        preferences?.edit()?.apply {
            if (payload == null) remove(codeKey) else putString(codeKey, payload)
        }?.apply()
    }
}

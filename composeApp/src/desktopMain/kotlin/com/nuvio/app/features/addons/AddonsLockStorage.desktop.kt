package com.nuvio.app.features.addons

import com.nuvio.app.core.storage.DesktopStorage

internal actual object AddonsLockStorage {
    private val store = DesktopStorage.store("nuvio_addons_lock")

    actual fun loadCode(): String? = store.getString("addons_lock_code")

    actual fun saveCode(payload: String?) = store.putString("addons_lock_code", payload)
}

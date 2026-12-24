package com.nuvio.app.features.share

import com.nuvio.app.core.storage.DesktopStorage

internal actual object ShareStorage {
    private val store = DesktopStorage.store("nuvio_share")

    actual fun load(): String? = store.getString("share_codes")

    actual fun save(payload: String?) = store.putString("share_codes", payload)

    private val giving = DesktopStorage.store("twss_device_share")

    actual fun loadGiving(): String? = giving.getString("giving")

    actual fun saveGiving(payload: String) = giving.putString("giving", payload)
}

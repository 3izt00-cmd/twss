package com.nuvio.app.features.house

import com.nuvio.app.core.storage.DesktopStorage

internal actual object HouseStorage {
    private val store = DesktopStorage.store("nuvio_house")

    actual fun load(key: String): String? = store.getString(key)

    actual fun save(key: String, payload: String) = store.putString(key, payload)
}

package com.nuvio.app.features.appearance

import com.nuvio.app.core.storage.DesktopStorage

internal actual object BackdropStorage {
    private val store = DesktopStorage.store("nuvio_backdrop")

    actual fun load(): String? = store.getString("backdrop_color")

    actual fun save(payload: String?) = store.putString("backdrop_color", payload)
}

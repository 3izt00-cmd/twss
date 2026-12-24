package com.nuvio.app.features.appearance

import com.nuvio.app.core.storage.DesktopStorage

internal actual object AppFontStorage {
    private val store = DesktopStorage.store("twss_device_font")

    actual fun load(): String? = store.getString("font")

    actual fun save(name: String) = store.putString("font", name)
}

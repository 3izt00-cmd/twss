package com.nuvio.app.features.streams

import com.nuvio.app.core.storage.DesktopStorage

internal actual object StreamArrangementStorage {
    private val store = DesktopStorage.store("nuvio_stream_arrangement")

    actual fun load(): String? = store.getString("stream_arrangement")

    actual fun save(payload: String?) = store.putString("stream_arrangement", payload)
}

package com.nuvio.app.features.stremio

import com.nuvio.app.core.storage.DesktopStorage

internal actual object StremioAccountStorage {
    private val store = DesktopStorage.store("nuvio_stremio_account")

    actual fun loadSession(): String? = store.getString("stremio_account_session")

    actual fun saveSession(payload: String?) = store.putString("stremio_account_session", payload)
}

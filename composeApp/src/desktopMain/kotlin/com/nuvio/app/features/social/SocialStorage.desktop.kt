package com.nuvio.app.features.social

import com.nuvio.app.core.storage.DesktopStorage

internal actual object SocialStorage {
    private val store = DesktopStorage.store("nuvio_social")

    actual fun load(): String? = store.getString("social_account")

    actual fun save(payload: String?) = store.putString("social_account", payload)
}

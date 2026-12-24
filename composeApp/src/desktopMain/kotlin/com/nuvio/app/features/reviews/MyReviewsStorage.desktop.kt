package com.nuvio.app.features.reviews

import com.nuvio.app.core.storage.DesktopStorage
import com.nuvio.app.core.storage.ProfileScopedKey

internal actual object MyReviewsStorage {
    private val store = DesktopStorage.store("nuvio_my_reviews")

    actual fun loadPayload(): String? = store.getString(ProfileScopedKey.of("my_reviews_payload"))

    actual fun savePayload(payload: String) = store.putString(ProfileScopedKey.of("my_reviews_payload"), payload)
}

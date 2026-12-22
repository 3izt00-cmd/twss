package com.nuvio.app.features.reviews

internal expect object MyReviewsStorage {
    fun loadPayload(): String?
    fun savePayload(payload: String)
}

package com.nuvio.app.features.reviews

/** Keeps the Letterboxd member name and the ratings read from their public page. */
internal expect object LetterboxdStorage {
    fun load(): String?
    fun save(payload: String?)

    fun loadWatchlist(): String?
    fun saveWatchlist(payload: String)
}

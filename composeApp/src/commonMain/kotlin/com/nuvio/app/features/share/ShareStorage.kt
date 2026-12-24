package com.nuvio.app.features.share

/** Keeps the codes this device gave out, and the one it came in with. */
internal expect object ShareStorage {
    fun load(): String?
    fun save(payload: String?)

    /** Stays on the device when an account is left, so the next account can give codes too. */
    fun loadGiving(): String?
    fun saveGiving(payload: String)
}

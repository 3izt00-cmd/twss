package com.nuvio.app.features.share

/** Keeps the codes this device gave out, or the one it came in with. */
internal expect object ShareStorage {
    fun load(): String?
    fun save(payload: String?)
}

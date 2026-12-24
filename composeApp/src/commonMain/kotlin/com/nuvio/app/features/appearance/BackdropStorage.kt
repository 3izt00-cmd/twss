package com.nuvio.app.features.appearance

/** The background colour the person picked, as RRGGBB. */
internal expect object BackdropStorage {
    fun load(): String?
    fun save(payload: String?)
}

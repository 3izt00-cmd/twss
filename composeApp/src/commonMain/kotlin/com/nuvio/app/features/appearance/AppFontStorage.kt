package com.nuvio.app.features.appearance

/** The name of the chosen font. It belongs to the device, so it stays when an account is left. */
internal expect object AppFontStorage {
    fun load(): String?
    fun save(name: String)
}

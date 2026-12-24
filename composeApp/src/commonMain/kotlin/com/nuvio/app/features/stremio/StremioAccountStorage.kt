package com.nuvio.app.features.stremio

/** Holds the session key Stremio gives after sign-in, one for the whole device. */
internal expect object StremioAccountStorage {
    fun loadSession(): String?
    fun saveSession(payload: String?)
}

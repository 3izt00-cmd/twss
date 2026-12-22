package com.nuvio.app.features.addons

/** Holds the salted digest of the addons code, one for the whole device. */
internal expect object AddonsLockStorage {
    fun loadCode(): String?
    fun saveCode(payload: String?)
}

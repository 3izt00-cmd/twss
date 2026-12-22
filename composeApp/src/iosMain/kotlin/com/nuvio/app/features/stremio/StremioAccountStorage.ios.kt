package com.nuvio.app.features.stremio

import platform.Foundation.NSUserDefaults

internal actual object StremioAccountStorage {
    private const val sessionKey = "stremio_account_session"

    actual fun loadSession(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(sessionKey)

    actual fun saveSession(payload: String?) {
        if (payload == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(sessionKey)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(payload, forKey = sessionKey)
        }
    }
}

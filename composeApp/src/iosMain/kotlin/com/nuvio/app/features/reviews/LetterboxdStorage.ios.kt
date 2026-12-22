package com.nuvio.app.features.reviews

import platform.Foundation.NSUserDefaults

internal actual object LetterboxdStorage {
    private const val payloadKey = "letterboxd_account"

    actual fun load(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(payloadKey)

    actual fun save(payload: String?) {
        if (payload == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(payloadKey)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(payload, forKey = payloadKey)
        }
    }
}

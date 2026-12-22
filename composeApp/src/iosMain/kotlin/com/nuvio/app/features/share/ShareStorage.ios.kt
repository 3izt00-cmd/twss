package com.nuvio.app.features.share

import platform.Foundation.NSUserDefaults

internal actual object ShareStorage {
    private const val payloadKey = "share_codes"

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

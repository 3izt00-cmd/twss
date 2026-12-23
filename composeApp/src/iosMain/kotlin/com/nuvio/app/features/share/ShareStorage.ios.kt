package com.nuvio.app.features.share

import platform.Foundation.NSUserDefaults

internal actual object ShareStorage {
    private const val payloadKey = "share_codes"
    private const val givingKey = "device_share_giving"

    actual fun load(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(payloadKey)

    actual fun save(payload: String?) {
        if (payload == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(payloadKey)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(payload, forKey = payloadKey)
        }
    }

    actual fun loadGiving(): String? = NSUserDefaults.standardUserDefaults.stringForKey(givingKey)

    actual fun saveGiving(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = givingKey)
    }
}

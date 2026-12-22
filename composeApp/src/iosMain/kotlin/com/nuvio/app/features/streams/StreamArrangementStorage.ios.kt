package com.nuvio.app.features.streams

import platform.Foundation.NSUserDefaults

internal actual object StreamArrangementStorage {
    private const val payloadKey = "stream_arrangement"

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

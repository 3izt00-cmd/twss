package com.nuvio.app.features.social

import platform.Foundation.NSUserDefaults

internal actual object SocialStorage {
    private const val payloadKey = "social_account"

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

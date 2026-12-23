package com.nuvio.app.features.house

import platform.Foundation.NSUserDefaults

internal actual object HouseStorage {
    actual fun load(key: String): String? = NSUserDefaults.standardUserDefaults.stringForKey(key)

    actual fun save(key: String, payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = key)
    }
}

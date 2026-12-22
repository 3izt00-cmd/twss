package com.nuvio.app.features.addons

import platform.Foundation.NSUserDefaults

internal actual object AddonsLockStorage {
    private const val codeKey = "addons_lock_code"

    actual fun loadCode(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(codeKey)

    actual fun saveCode(payload: String?) {
        if (payload == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(codeKey)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(payload, forKey = codeKey)
        }
    }
}

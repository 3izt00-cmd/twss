package com.nuvio.app.features.appearance

import platform.Foundation.NSUserDefaults

internal actual object AppFontStorage {
    private const val fontKey = "device_app_font"

    actual fun load(): String? = NSUserDefaults.standardUserDefaults.stringForKey(fontKey)

    actual fun save(name: String) {
        NSUserDefaults.standardUserDefaults.setObject(name, forKey = fontKey)
    }
}

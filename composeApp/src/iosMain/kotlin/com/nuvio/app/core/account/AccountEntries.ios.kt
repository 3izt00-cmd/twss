package com.nuvio.app.core.account

import platform.Foundation.NSUserDefaults

internal actual object AccountEntries {
    actual fun read(): Map<String, String> = buildMap {
        val defaults = NSUserDefaults.standardUserDefaults
        accountEntries.forEach { entry ->
            entry.possibleKeys().forEach { key ->
                if (defaults.objectForKey(key) == null) return@forEach
                val text = when (entry.kind) {
                    EntryKind.TEXT -> defaults.stringForKey(key)
                    EntryKind.SWITCH -> defaults.boolForKey(key).toString()
                    EntryKind.NUMBER -> defaults.integerForKey(key).toString()
                    EntryKind.DECIMAL -> defaults.floatForKey(key).toString()
                    EntryKind.LIST -> defaults.stringArrayForKey(key)?.filterIsInstance<String>()?.sorted()?.joinToString("\n")
                }
                if (text != null) put(key, text)
            }
        }
    }

    actual fun write(values: Map<String, String>) {
        val defaults = NSUserDefaults.standardUserDefaults
        accountEntries.forEach { entry ->
            entry.possibleKeys().forEach { key ->
                val text = values[key]
                if (text == null) {
                    defaults.removeObjectForKey(key)
                } else {
                    when (entry.kind) {
                        EntryKind.TEXT -> defaults.setObject(text, forKey = key)
                        EntryKind.SWITCH -> text.toBooleanStrictOrNull()?.let { defaults.setBool(it, forKey = key) }
                        EntryKind.NUMBER -> text.toLongOrNull()?.let { defaults.setInteger(it, forKey = key) }
                        EntryKind.DECIMAL -> text.toFloatOrNull()?.let { defaults.setFloat(it, forKey = key) }
                        EntryKind.LIST -> defaults.setObject(text.split('\n').filter { it.isNotEmpty() }, forKey = key)
                    }
                }
            }
        }
    }
}

internal actual object AccountStorage {
    private const val KEY = "account_record"

    actual fun load(): String? = NSUserDefaults.standardUserDefaults.stringForKey(KEY)

    actual fun save(payload: String?) {
        if (payload == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(KEY)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(payload, forKey = KEY)
        }
    }
}

package com.nuvio.app.core.account

import com.nuvio.app.core.storage.DesktopStorage

internal actual object AccountEntries {
    actual fun read(): Map<String, String> = buildMap {
        accountEntries.forEach { entry ->
            val store = DesktopStorage.store(entry.file)
            entry.possibleKeys().forEach { key ->
                val text = if (entry.kind == EntryKind.LIST) {
                    store.getStringSet(key)?.sorted()?.joinToString("\n")
                } else {
                    store.getString(key)
                }
                if (text != null) put(key, text)
            }
        }
    }

    actual fun write(values: Map<String, String>) {
        accountEntries.forEach { entry ->
            val store = DesktopStorage.store(entry.file)
            entry.possibleKeys().forEach { key ->
                val text = values[key]
                when {
                    text == null -> store.remove(key)
                    entry.kind == EntryKind.LIST -> store.putStringSet(key, text.split('\n').filterTo(mutableSetOf()) { it.isNotEmpty() })
                    else -> store.putString(key, text)
                }
            }
        }
    }
}

internal actual object AccountStorage {
    private const val KEY = "account_record"
    private val store = DesktopStorage.store("nuvio_account")

    actual fun load(): String? = store.getString(KEY)

    actual fun save(payload: String?) = store.putString(KEY, payload)
}

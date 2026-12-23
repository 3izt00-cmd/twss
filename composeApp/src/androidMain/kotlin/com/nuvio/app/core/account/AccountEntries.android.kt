package com.nuvio.app.core.account

import android.content.Context

internal actual object AccountEntries {
    private var context: Context? = null

    fun initialize(context: Context) {
        this.context = context.applicationContext
    }

    private fun preferences(file: String) = context?.getSharedPreferences(file, Context.MODE_PRIVATE)

    actual fun read(): Map<String, String> = buildMap {
        accountEntries.groupBy { it.file }.keys.forEach { file ->
            preferences(file)?.all.orEmpty().forEach { (key, value) ->
                val entry = accountEntryOf(key)?.takeIf { it.file == file } ?: return@forEach
                val text = when (entry.kind) {
                    EntryKind.TEXT -> value as? String
                    EntryKind.SWITCH -> (value as? Boolean)?.toString()
                    EntryKind.NUMBER -> (value as? Int)?.toString()
                    EntryKind.DECIMAL -> (value as? Float)?.toString()
                    EntryKind.LIST -> (value as? Set<*>)?.filterIsInstance<String>()?.sorted()?.joinToString("\n")
                }
                if (text != null) put(key, text)
            }
        }
    }

    actual fun write(values: Map<String, String>) {
        accountEntries.groupBy { it.file }.keys.forEach { file ->
            val preferences = preferences(file) ?: return@forEach
            val editor = preferences.edit()
            preferences.all.keys.filter { accountEntryOf(it)?.file == file && it !in values }.forEach(editor::remove)
            values.forEach { (key, text) ->
                val entry = accountEntryOf(key)?.takeIf { it.file == file } ?: return@forEach
                when (entry.kind) {
                    EntryKind.TEXT -> editor.putString(key, text)
                    EntryKind.SWITCH -> text.toBooleanStrictOrNull()?.let { editor.putBoolean(key, it) }
                    EntryKind.NUMBER -> text.toIntOrNull()?.let { editor.putInt(key, it) }
                    EntryKind.DECIMAL -> text.toFloatOrNull()?.let { editor.putFloat(key, it) }
                    EntryKind.LIST -> editor.putStringSet(key, text.split('\n').filterTo(mutableSetOf()) { it.isNotEmpty() })
                }
            }
            // Written before the app reads it back or is closed.
            editor.commit()
        }
    }
}

internal actual object AccountStorage {
    private const val KEY = "account_record"
    private var context: Context? = null

    fun initialize(context: Context) {
        this.context = context.applicationContext
    }

    private fun preferences() = context?.getSharedPreferences("nuvio_account", Context.MODE_PRIVATE)

    actual fun load(): String? = preferences()?.getString(KEY, null)

    actual fun save(payload: String?) {
        preferences()?.edit()?.apply {
            if (payload == null) remove(KEY) else putString(KEY, payload)
        }?.apply()
    }
}

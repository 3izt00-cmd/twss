package com.nuvio.app.features.streams

/** Keeps how someone likes the sources sorted and narrowed down. */
internal expect object StreamArrangementStorage {
    fun load(): String?
    fun save(payload: String?)
}

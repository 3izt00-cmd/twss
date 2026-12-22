package com.nuvio.app.features.social

/** The sign-in among friends, the top four and what the friends last showed. */
internal expect object SocialStorage {
    fun load(): String?
    fun save(payload: String?)
}

package com.nuvio.app.features.appearance

/** An iPhone or iPad picks font files itself, so it needs no page for a phone. */
internal actual object FontFromPhoneServer {
    actual val isSupported: Boolean = false

    actual fun start(
        texts: FontFromPhoneTexts,
        receive: suspend (name: String, bytes: ByteArray) -> FontFromPhoneAnswer,
    ): String? = null

    actual fun stop() = Unit
}

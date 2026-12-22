package com.nuvio.app.features.phonesetup

internal actual object PhoneSetupServer {
    actual val isSupported: Boolean = false
    actual fun start(texts: PhoneSetupTexts, actions: PhoneSetupActions): String? = null
    actual fun stop() = Unit
    actual fun barcode(text: String): List<BooleanArray> = emptyList()
}

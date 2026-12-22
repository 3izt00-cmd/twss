package com.nuvio.app.features.phonesetup

/** Words for the page the phone opens. */
internal class PhoneSetupTexts(
    val title: String,
    val help: String,
    val placeholder: String,
    val add: String,
    val installed: String,
    val remove: String,
    val rightToLeft: Boolean,
)

internal class PhoneSetupAddon(val id: String, val name: String)

/** What the page can do; each answers with a line to show there. */
internal class PhoneSetupActions(
    val addons: () -> List<PhoneSetupAddon>,
    val add: suspend (url: String) -> String,
    val remove: suspend (id: String) -> String,
)

/**
 * A page on the television itself, open only while its barcode shows, so addon addresses are
 * pasted on the phone instead of typed with a remote. Nothing leaves the house's own network.
 */
internal expect object PhoneSetupServer {
    val isSupported: Boolean

    /** The page's address, or null when the television is on no network. */
    fun start(texts: PhoneSetupTexts, actions: PhoneSetupActions): String?
    fun stop()

    /** The barcode's rows; true is a dark square. */
    fun barcode(text: String): List<BooleanArray>
}

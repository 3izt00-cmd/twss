package com.nuvio.app.features.appearance

/** Words for the page the phone opens to send a font to the television. */
internal class FontFromPhoneTexts(
    val title: String,
    val help: String,
    val pick: String,
    val sending: String,
    /** Said for a file that is no font or too large; %NAME% stands for its name. */
    val rejected: String,
    val rightToLeft: Boolean,
)

/** What the television says back about one file the phone sent. */
internal class FontFromPhoneAnswer(val isAdded: Boolean, val message: String)

/**
 * A page on the television itself, open only while its barcode shows, so a font file kept on the
 * phone reaches the television without a remote. Nothing leaves the house's own network.
 */
internal expect object FontFromPhoneServer {
    val isSupported: Boolean

    /** The page's address, or null when the television is on no network. */
    fun start(texts: FontFromPhoneTexts, receive: suspend (name: String, bytes: ByteArray) -> FontFromPhoneAnswer): String?
    fun stop()
}

package com.nuvio.app.features.appearance

import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import java.net.URLEncoder
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FontFromPhoneServerTest {
    private val texts = FontFromPhoneTexts(
        title = "Send a font to the TV",
        help = "Pick the font file.",
        pick = "Choose font files",
        sending = "Sending \"now\"",
        rejected = "%NAME% is no font",
        rightToLeft = false,
    )

    @AfterTest
    fun stop() = FontFromPhoneServer.stop()

    @Test
    fun the_phone_gets_a_page_to_pick_the_font_from() {
        val address = start { _, _ -> FontFromPhoneAnswer(true, "") }
        val (code, page) = call(address, "GET")
        assertEquals(200, code)
        assertTrue("Send a font to the TV" in page)
        assertTrue("type=\"file\" multiple" in page)
        // Words reach the script as a string of their own, whatever they hold.
        assertTrue("\"Sending \\\"now\\\"\"" in page)
    }

    @Test
    fun a_file_sent_from_the_phone_arrives_whole_with_its_name() {
        var arrived: Pair<String, ByteArray>? = null
        val address = start { name, bytes ->
            arrived = name to bytes
            FontFromPhoneAnswer(true, "added $name")
        }
        val font = ByteArray(300_000) { (it % 251).toByte() }
        val (code, answer) = call("$address/font?name=" + URLEncoder.encode("My Font-Bold.otf", "UTF-8"), "POST", font)
        assertEquals(200, code)
        assertEquals("added My Font-Bold.otf", answer)
        assertEquals("My Font-Bold.otf", arrived?.first)
        assertContentEquals(font, arrived?.second)
    }

    @Test
    fun a_file_the_television_turns_down_says_why() {
        val address = start { name, _ -> FontFromPhoneAnswer(false, "$name is no font") }
        val (code, answer) = call("$address/font?name=notes.txt", "POST", "hello".toByteArray())
        assertEquals(422, code)
        assertEquals("notes.txt is no font", answer)
    }

    @Test
    fun only_the_file_name_is_kept_from_what_the_phone_sends() {
        var name: String? = null
        val address = start { given, _ -> name = given; FontFromPhoneAnswer(true, "") }
        call("$address/font?name=" + URLEncoder.encode("../../folder/Thing-Regular.ttf", "UTF-8"), "POST", byteArrayOf(1, 2, 3))
        assertEquals("Thing-Regular.ttf", name)
    }

    @Test
    fun a_file_over_ten_megabytes_is_refused_before_it_is_read() {
        var called = false
        val address = start { _, _ -> called = true; FontFromPhoneAnswer(true, "") }
        val uri = URI(address)
        Socket(uri.host, uri.port).use { socket ->
            socket.soTimeout = 5_000
            socket.getOutputStream().write(
                "POST ${uri.path}/font?name=big.ttf HTTP/1.1\r\nHost: x\r\nContent-Length: ${10 * 1024 * 1024 + 1}\r\n\r\n".toByteArray()
            )
            val reply = socket.getInputStream().readBytes().decodeToString()
            assertTrue(reply.startsWith("HTTP/1.1 413"), reply.take(40))
            assertTrue(reply.endsWith("big.ttf is no font"), reply.takeLast(40))
        }
        assertEquals(false, called)
    }

    @Test
    fun without_the_secret_path_there_is_nothing() {
        var called = false
        val address = start { _, _ -> called = true; FontFromPhoneAnswer(true, "") }
        val uri = URI(address)
        val (code, _) = call("http://${uri.host}:${uri.port}/font?name=a.ttf", "POST", byteArrayOf(1))
        assertEquals(404, code)
        assertEquals(false, called)
        FontFromPhoneServer.stop()
        assertNull(runCatching { call(address, "GET") }.getOrNull(), "the page stays up after stop")
    }

    private fun start(receive: suspend (String, ByteArray) -> FontFromPhoneAnswer): String {
        val address = FontFromPhoneServer.start(texts, receive)
        assertNotNull(address, "this machine has no home network address")
        return address
    }

    private fun call(address: String, method: String, body: ByteArray? = null): Pair<Int, String> {
        val connection = URI(address).toURL().openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 5_000
        connection.readTimeout = 10_000
        if (body != null) {
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }
        }
        val code = connection.responseCode
        val stream = if (code < 400) connection.inputStream else connection.errorStream
        return code to (stream?.use { it.readBytes().decodeToString() } ?: "")
    }
}

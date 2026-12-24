package com.nuvio.app.features.phonesetup

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.BufferedInputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

internal actual object PhoneSetupServer {
    actual val isSupported: Boolean = false

    private const val LARGEST_REQUEST = 32 * 1024
    private var socket: ServerSocket? = null
    private var workers: ExecutorService? = null

    actual fun start(texts: PhoneSetupTexts, actions: PhoneSetupActions): String? {
        stop()
        val address = homeAddress() ?: return null
        val server = runCatching { ServerSocket(0) }.getOrNull() ?: return null
        // Only a phone that read the barcode knows the path.
        val secret = ByteArray(9).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
        val pool = Executors.newFixedThreadPool(3) { task -> Thread(task, "phone-setup").apply { isDaemon = true } }
        socket = server
        workers = pool
        Thread({
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                runCatching { pool.execute { runCatching { client.use { answer(it, "/$secret", texts, actions) } } } }
            }
        }, "phone-setup-door").apply { isDaemon = true }.start()
        return "http://$address:${server.localPort}/$secret"
    }

    actual fun stop() {
        runCatching { socket?.close() }
        workers?.shutdownNow()
        socket = null
        workers = null
    }

    actual fun barcode(text: String): List<BooleanArray> {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2))
        return List(matrix.height) { y -> BooleanArray(matrix.width) { x -> matrix[x, y] } }
    }

    private fun homeAddress(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .sortedBy { if (it.name.startsWith("eth") || it.name.startsWith("wlan")) 0 else 1 }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()

    private fun answer(client: Socket, path: String, texts: PhoneSetupTexts, actions: PhoneSetupActions) {
        client.soTimeout = 10_000
        val input = BufferedInputStream(client.getInputStream())
        val request = readLine(input).split(' ')
        var length = 0
        while (true) {
            val header = readLine(input)
            if (header.isEmpty()) break
            if (header.startsWith("content-length:", ignoreCase = true)) {
                length = header.substringAfter(':').trim().toIntOrNull() ?: 0
            }
        }
        if (request.getOrNull(1) != path || length !in 0..LARGEST_REQUEST) {
            send(client, "404 Not Found", "")
            return
        }
        var message = ""
        if (request[0] == "POST") {
            val body = ByteArray(length)
            var read = 0
            while (read < length) {
                val count = input.read(body, read, length - read)
                if (count < 0) break
                read += count
            }
            val form = String(body, 0, read, Charsets.UTF_8).split('&').associate {
                it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
            }
            message = runBlocking {
                form["remove"]?.let { actions.remove(it) }
                    ?: form["url"].orEmpty().split(Regex("\\s+")).filter(String::isNotBlank)
                        .map { actions.add(it) }.joinToString("\n")
            }
        }
        send(client, "200 OK", page(path, texts, actions.addons(), message))
    }

    private fun readLine(input: BufferedInputStream): String {
        val line = StringBuilder()
        while (line.length < LARGEST_REQUEST) {
            val next = input.read()
            if (next < 0 || next == '\n'.code) break
            if (next != '\r'.code) line.append(next.toChar())
        }
        return line.toString()
    }

    private fun send(client: Socket, status: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n"
        client.getOutputStream().apply {
            write(head.toByteArray(Charsets.US_ASCII))
            write(bytes)
            flush()
        }
    }

    private fun String.safe(): String =
        replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun page(path: String, texts: PhoneSetupTexts, addons: List<PhoneSetupAddon>, message: String): String {
        val rows = addons.joinToString("") { addon ->
            """<form method="post" action="$path"><span>${addon.name.safe()}</span>""" +
                """<button class="quiet" name="remove" value="${addon.id.safe()}">${texts.remove.safe()}</button></form>"""
        }
        return """<!doctype html><html dir="${if (texts.rightToLeft) "rtl" else "ltr"}"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>TWSS</title><style>
*{box-sizing:border-box}body{margin:0;padding:28px 20px;background:#232A35;color:#EEF0F3;font:17px/1.6 system-ui,sans-serif;max-width:560px;margin:auto}
h1{font-size:24px;color:#E8DCC4;margin:0 0 6px}p{color:#A3ACB9;margin:0 0 18px}h2{font-size:18px;margin:30px 0 8px;color:#E8DCC4}
textarea{width:100%;min-height:96px;padding:14px;border:0;border-radius:12px;background:#323B49;color:#EEF0F3;font:16px system-ui;direction:ltr}
button{border:0;border-radius:12px;background:#E8DCC4;color:#232A35;font:600 17px system-ui;padding:13px 22px}.big{width:100%;margin-top:12px}
.note{white-space:pre-line;background:#323B49;border-radius:12px;padding:12px 14px;margin-bottom:16px}
form.row,.list form{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:10px 0;border-bottom:1px solid #323B49}
.quiet{background:#323B49;color:#EEF0F3;font-size:15px;padding:8px 14px}</style>
<h1>${texts.title.safe()}</h1><p>${texts.help.safe()}</p>${if (message.isBlank()) "" else """<div class="note">${message.safe()}</div>"""}
<form method="post" action="$path"><textarea name="url" placeholder="${texts.placeholder.safe()}" autocapitalize="off" autocorrect="off" spellcheck="false" required></textarea>
<button class="big">${texts.add.safe()}</button></form>${if (rows.isEmpty()) "" else """<h2>${texts.installed.safe()}</h2><div class="list">$rows</div>"""}</html>"""
    }
}

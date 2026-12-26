package com.nuvio.app.features.appearance

import com.nuvio.app.features.player.MaxSubtitleFontBytes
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

internal actual object FontFromPhoneServer {
    actual val isSupported: Boolean = true

    private const val LONGEST_LINE = 8 * 1024
    private var socket: ServerSocket? = null
    private var workers: ExecutorService? = null

    actual fun start(
        texts: FontFromPhoneTexts,
        receive: suspend (name: String, bytes: ByteArray) -> FontFromPhoneAnswer,
    ): String? {
        stop()
        val address = homeAddress() ?: return null
        val server = runCatching { ServerSocket(0) }.getOrNull() ?: return null
        // Only a phone that read the barcode knows the path.
        val secret = ByteArray(9).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
        val pool = Executors.newFixedThreadPool(2) { task -> Thread(task, "font-from-phone").apply { isDaemon = true } }
        socket = server
        workers = pool
        Thread({
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                runCatching { pool.execute { runCatching { client.use { answer(it, "/$secret", texts, receive) } } } }
            }
        }, "font-from-phone-door").apply { isDaemon = true }.start()
        return "http://$address:${server.localPort}/$secret"
    }

    actual fun stop() {
        runCatching { socket?.close() }
        workers?.shutdownNow()
        socket = null
        workers = null
    }

    private fun homeAddress(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .sortedBy { if (it.name.startsWith("eth") || it.name.startsWith("wlan")) 0 else 1 }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()

    private fun answer(
        client: Socket,
        path: String,
        texts: FontFromPhoneTexts,
        receive: suspend (name: String, bytes: ByteArray) -> FontFromPhoneAnswer,
    ) {
        // A large font on a slow line arrives in many pieces; each may take a while.
        client.soTimeout = 20_000
        val input = BufferedInputStream(client.getInputStream())
        val request = readLine(input).split(' ')
        var length = 0
        while (true) {
            val header = readLine(input)
            if (header.isEmpty()) break
            if (header.startsWith("content-length:", ignoreCase = true)) {
                length = header.substringAfter(':').trim().toIntOrNull() ?: -1
            }
        }
        val method = request.getOrNull(0).orEmpty()
        val target = request.getOrNull(1).orEmpty()
        when {
            method == "GET" && target == path -> send(client, "200 OK", "text/html", page(path, texts))
            method == "POST" && target.substringBefore('?') == "$path/font" -> {
                val name = fileName(target)
                if (length !in 1..MaxSubtitleFontBytes) {
                    send(client, "413 Payload Too Large", "text/plain", texts.rejected.replace("%NAME%", name))
                    return
                }
                val body = ByteArray(length)
                var read = 0
                while (read < length) {
                    val count = input.read(body, read, length - read)
                    if (count < 0) break
                    read += count
                }
                if (read < length) {
                    send(client, "400 Bad Request", "text/plain", texts.rejected.replace("%NAME%", name))
                    return
                }
                val result = runBlocking { receive(name, body) }
                send(client, if (result.isAdded) "200 OK" else "422 Unprocessable Entity", "text/plain", result.message)
            }
            else -> send(client, "404 Not Found", "text/plain", "")
        }
    }

    /** The name the phone gave the file, without any folders, or a plain one when it gave none. */
    private fun fileName(target: String): String {
        val raw = target.substringAfter('?', "").split('&').firstOrNull { it.startsWith("name=") }?.substringAfter('=').orEmpty()
        val name = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault("")
            .substringAfterLast('/').substringAfterLast('\\').filter { it >= ' ' }.take(120).trim()
        return name.ifBlank { "font.ttf" }
    }

    private fun readLine(input: BufferedInputStream): String {
        val line = StringBuilder()
        while (line.length < LONGEST_LINE) {
            val next = input.read()
            if (next < 0 || next == '\n'.code) break
            if (next != '\r'.code) line.append(next.toChar())
        }
        return line.toString()
    }

    private fun send(client: Socket, status: String, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $status\r\nContent-Type: $type; charset=utf-8\r\nContent-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n"
        client.getOutputStream().apply {
            write(head.toByteArray(Charsets.US_ASCII))
            write(bytes)
            flush()
        }
    }

    private fun String.safe(): String =
        replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** A string for the page's script, safe inside it whatever the words are. */
    private fun String.script(): String =
        "\"" + replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("<", "\\u003c") + "\""

    // No file types are named for the picker: phones grey out font files they do not know.
    private fun page(path: String, texts: FontFromPhoneTexts): String =
        """<!doctype html><html dir="${if (texts.rightToLeft) "rtl" else "ltr"}"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>TWSS</title><style>
*{box-sizing:border-box}body{margin:0;padding:28px 20px;background:#232A35;color:#EEF0F3;font:17px/1.6 system-ui,sans-serif;max-width:560px;margin:auto}
h1{font-size:24px;color:#E8DCC4;margin:0 0 6px}p{color:#A3ACB9;margin:0 0 18px}
label{display:block;text-align:center;border-radius:12px;background:#E8DCC4;color:#232A35;font:600 17px system-ui;padding:14px 22px}
input{display:none}.note{white-space:pre-line;background:#323B49;border-radius:12px;padding:12px 14px;margin-top:16px}</style>
<h1>${texts.title.safe()}</h1><p>${texts.help.safe()}</p>
<label>${texts.pick.safe()}<input id="f" type="file" multiple></label><div id="n" class="note" hidden></div>
<script>
const f=document.getElementById('f'),n=document.getElementById('n'),max=$MaxSubtitleFontBytes;
const sending=${texts.sending.script()},rejected=${texts.rejected.script()};
f.onchange=async()=>{const out=[];n.hidden=false;
for(const x of f.files){n.textContent=sending+' '+x.name;
if(x.size>max){out.push(rejected.replace('%NAME%',x.name));continue}
try{const r=await fetch('$path/font?name='+encodeURIComponent(x.name),{method:'POST',body:x});out.push(await r.text())}catch(e){out.push('✗ '+x.name)}}
n.textContent=out.join('\n');f.value=''};
</script></html>"""
}

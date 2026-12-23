package com.nuvio.app.core.account

/** ChaCha20-Poly1305 (RFC 8439), the same on every device without asking the system for it. */
internal object AccountCipher {
    const val NONCE_SIZE = 12
    private const val TAG_SIZE = 16

    /** The nonce goes in front and must never be used twice with one key. */
    fun seal(key: ByteArray, nonce: ByteArray, plain: ByteArray): ByteArray {
        require(key.size == 32 && nonce.size == NONCE_SIZE)
        val out = ByteArray(NONCE_SIZE + plain.size + TAG_SIZE)
        nonce.copyInto(out)
        plain.copyInto(out, NONCE_SIZE)
        chacha(key, nonce, 1, out, NONCE_SIZE, plain.size)
        tag(key, nonce, out, NONCE_SIZE, plain.size).copyInto(out, NONCE_SIZE + plain.size)
        return out
    }

    /** Null when the key is not the one, or anything in it was changed. */
    fun open(key: ByteArray, sealed: ByteArray): ByteArray? {
        val size = sealed.size - NONCE_SIZE - TAG_SIZE
        if (key.size != 32 || size < 0) return null
        val nonce = sealed.copyOf(NONCE_SIZE)
        val expected = tag(key, nonce, sealed, NONCE_SIZE, size)
        var difference = 0
        for (i in 0 until TAG_SIZE) difference = difference or (expected[i].toInt() xor sealed[NONCE_SIZE + size + i].toInt())
        if (difference != 0) return null
        val plain = sealed.copyOfRange(NONCE_SIZE, NONCE_SIZE + size)
        chacha(key, nonce, 1, plain, 0, size)
        return plain
    }

    private fun chacha(key: ByteArray, nonce: ByteArray, firstBlock: Int, data: ByteArray, offset: Int, size: Int) {
        val start = IntArray(16)
        start[0] = 0x61707865
        start[1] = 0x3320646e
        start[2] = 0x79622d32
        start[3] = 0x6b206574
        for (i in 0 until 8) start[4 + i] = key.word(i * 4)
        for (i in 0 until 3) start[13 + i] = nonce.word(i * 4)
        val x = IntArray(16)
        var done = 0
        var block = firstBlock
        while (done < size) {
            start[12] = block++
            start.copyInto(x)
            repeat(10) {
                quarter(x, 0, 4, 8, 12)
                quarter(x, 1, 5, 9, 13)
                quarter(x, 2, 6, 10, 14)
                quarter(x, 3, 7, 11, 15)
                quarter(x, 0, 5, 10, 15)
                quarter(x, 1, 6, 11, 12)
                quarter(x, 2, 7, 8, 13)
                quarter(x, 3, 4, 9, 14)
            }
            val count = minOf(64, size - done)
            for (i in 0 until count) {
                val word = x[i shr 2] + start[i shr 2]
                val at = offset + done + i
                data[at] = (data[at].toInt() xor (word ushr (8 * (i and 3)))).toByte()
            }
            done += count
        }
    }

    private fun quarter(x: IntArray, a: Int, b: Int, c: Int, d: Int) {
        x[a] += x[b]
        x[d] = (x[d] xor x[a]).rotateLeft(16)
        x[c] += x[d]
        x[b] = (x[b] xor x[c]).rotateLeft(12)
        x[a] += x[b]
        x[d] = (x[d] xor x[a]).rotateLeft(8)
        x[c] += x[d]
        x[b] = (x[b] xor x[c]).rotateLeft(7)
    }

    private fun tag(key: ByteArray, nonce: ByteArray, data: ByteArray, offset: Int, size: Int): ByteArray {
        val once = ByteArray(64)
        chacha(key, nonce, 0, once, 0, 64)
        // The text padded to whole blocks, then the two lengths. Nothing is sent beside the text.
        val padded = ByteArray((size + 15) / 16 * 16 + 16)
        data.copyInto(padded, 0, offset, offset + size)
        for (i in 0 until 8) padded[padded.size - 8 + i] = (size.toLong() ushr (8 * i)).toByte()
        return poly1305(once, padded)
    }

    /** [message] is always whole blocks here. */
    private fun poly1305(once: ByteArray, message: ByteArray): ByteArray {
        val r0 = once.word(0).toLong() and 0x3ffffff
        val r1 = (once.word(3) ushr 2).toLong() and 0x3ffff03
        val r2 = (once.word(6) ushr 4).toLong() and 0x3ffc0ff
        val r3 = (once.word(9) ushr 6).toLong() and 0x3f03fff
        val r4 = (once.word(12) ushr 8).toLong() and 0x00fffff
        var h0 = 0L
        var h1 = 0L
        var h2 = 0L
        var h3 = 0L
        var h4 = 0L
        for (at in message.indices step 16) {
            h0 += message.word(at).toLong() and 0x3ffffff
            h1 += (message.word(at + 3) ushr 2).toLong() and 0x3ffffff
            h2 += (message.word(at + 6) ushr 4).toLong() and 0x3ffffff
            h3 += (message.word(at + 9) ushr 6).toLong() and 0x3ffffff
            h4 += (message.word(at + 12) ushr 8).toLong() or (1L shl 24)
            val d0 = h0 * r0 + h1 * (r4 * 5) + h2 * (r3 * 5) + h3 * (r2 * 5) + h4 * (r1 * 5)
            var d1 = h0 * r1 + h1 * r0 + h2 * (r4 * 5) + h3 * (r3 * 5) + h4 * (r2 * 5)
            var d2 = h0 * r2 + h1 * r1 + h2 * r0 + h3 * (r4 * 5) + h4 * (r3 * 5)
            var d3 = h0 * r3 + h1 * r2 + h2 * r1 + h3 * r0 + h4 * (r4 * 5)
            var d4 = h0 * r4 + h1 * r3 + h2 * r2 + h3 * r1 + h4 * r0
            d1 += d0 ushr 26
            d2 += d1 ushr 26
            d3 += d2 ushr 26
            d4 += d3 ushr 26
            h0 = (d0 and MASK) + (d4 ushr 26) * 5
            h1 = (d1 and MASK) + (h0 ushr 26)
            h0 = h0 and MASK
            h2 = d2 and MASK
            h3 = d3 and MASK
            h4 = d4 and MASK
        }
        h2 += h1 ushr 26
        h1 = h1 and MASK
        h3 += h2 ushr 26
        h2 = h2 and MASK
        h4 += h3 ushr 26
        h3 = h3 and MASK
        h0 += (h4 ushr 26) * 5
        h4 = h4 and MASK
        h1 += h0 ushr 26
        h0 = h0 and MASK

        var g0 = h0 + 5
        var g1 = h1 + (g0 ushr 26)
        g0 = g0 and MASK
        var g2 = h2 + (g1 ushr 26)
        g1 = g1 and MASK
        var g3 = h3 + (g2 ushr 26)
        g2 = g2 and MASK
        val g4 = h4 + (g3 ushr 26) - (1L shl 26)
        g3 = g3 and MASK
        if (g4 >= 0) {
            h0 = g0
            h1 = g1
            h2 = g2
            h3 = g3
            h4 = g4
        }
        val words = longArrayOf(
            (h0 or (h1 shl 26)) and WORD,
            ((h1 ushr 6) or (h2 shl 20)) and WORD,
            ((h2 ushr 12) or (h3 shl 14)) and WORD,
            ((h3 ushr 18) or (h4 shl 8)) and WORD,
        )
        val out = ByteArray(TAG_SIZE)
        var carry = 0L
        for (i in 0 until 4) {
            carry += words[i] + (once.word(16 + 4 * i).toLong() and WORD)
            for (j in 0 until 4) out[4 * i + j] = (carry ushr (8 * j)).toByte()
            carry = carry ushr 32
        }
        return out
    }

    private const val MASK = 0x3ffffffL
    private const val WORD = 0xffffffffL

    private fun ByteArray.word(at: Int): Int =
        (this[at].toInt() and 0xff) or
            ((this[at + 1].toInt() and 0xff) shl 8) or
            ((this[at + 2].toInt() and 0xff) shl 16) or
            ((this[at + 3].toInt() and 0xff) shl 24)
}

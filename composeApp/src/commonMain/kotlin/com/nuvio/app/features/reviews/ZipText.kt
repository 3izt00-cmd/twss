package com.nuvio.app.features.reviews

/** Reads one text file out of a ZIP held in memory, by the end of its name. Null when it is not in there. */
internal fun readTextFromZip(zip: ByteArray, fileName: String, maxBytes: Int = 20_000_000): String? {
    fun u16(at: Int) = (zip[at].toInt() and 0xff) or ((zip[at + 1].toInt() and 0xff) shl 8)
    fun u32(at: Int) = u16(at) or (u16(at + 2) shl 16)

    // The list of files stands at the end, behind a comment of any length.
    var end = zip.size - 22
    while (end >= 0 && u32(end) != 0x06054b50) end--
    if (end < 0) return null
    var at = u32(end + 16)
    repeat(u16(end + 10)) {
        if (at < 0 || at + 46 > zip.size || u32(at) != 0x02014b50) return null
        val nameLength = u16(at + 28)
        val name = zip.decodeToString(at + 46, at + 46 + nameLength)
        if (name == fileName) {
            val method = u16(at + 10)
            val packed = u32(at + 20)
            val size = u32(at + 24)
            val local = u32(at + 42)
            if (size !in 0..maxBytes || packed < 0) return null
            val start = local + 30 + u16(local + 26) + u16(local + 28)
            if (start < 0 || start + packed > zip.size) return null
            return when (method) {
                0 -> zip.decodeToString(start, start + packed)
                8 -> Inflate(zip, start, start + packed, size).run().decodeToString()
                else -> null
            }
        }
        at += 46 + nameLength + u16(at + 30) + u16(at + 32)
    }
    return null
}

/** RFC 1951, for a file whose size is known. Anything malformed throws. */
private class Inflate(private val source: ByteArray, private var next: Int, private val end: Int, size: Int) {
    private val out = ByteArray(size)
    private var written = 0
    private var bits = 0
    private var bitCount = 0

    private class Codes(lengths: IntArray) {
        val counts = IntArray(16)
        val symbols = IntArray(lengths.size)

        init {
            lengths.forEach { counts[it]++ }
            counts[0] = 0
            val offsets = IntArray(16)
            for (length in 1 until 15) offsets[length + 1] = offsets[length] + counts[length]
            lengths.forEachIndexed { symbol, length -> if (length != 0) symbols[offsets[length]++] = symbol }
        }
    }

    fun run(): ByteArray {
        do {
            val isLast = take(1) == 1
            when (take(2)) {
                0 -> stored()
                1 -> packed(fixedLengths, fixedDistances)
                2 -> dynamic()
                else -> error("bad block")
            }
        } while (!isLast)
        check(written == out.size)
        return out
    }

    private fun take(count: Int): Int {
        while (bitCount < count) {
            check(next < end)
            bits = bits or ((source[next++].toInt() and 0xff) shl bitCount)
            bitCount += 8
        }
        val value = bits and ((1 shl count) - 1)
        bits = bits ushr count
        bitCount -= count
        return value
    }

    private fun symbol(codes: Codes): Int {
        var code = 0
        var first = 0
        var index = 0
        for (length in 1..15) {
            code = code or take(1)
            val count = codes.counts[length]
            if (code - count < first) return codes.symbols[index + (code - first)]
            index += count
            first = (first + count) shl 1
            code = code shl 1
        }
        error("bad code")
    }

    private fun stored() {
        bits = 0
        bitCount = 0
        val length = (source[next].toInt() and 0xff) or ((source[next + 1].toInt() and 0xff) shl 8)
        next += 4
        check(next + length <= end)
        source.copyInto(out, written, next, next + length)
        next += length
        written += length
    }

    private fun dynamic() {
        val lengthCodes = take(5) + 257
        val distanceCodes = take(5) + 1
        val order = IntArray(19)
        repeat(take(4) + 4) { order[ORDER[it]] = take(3) }
        val names = Codes(order)
        val lengths = IntArray(lengthCodes + distanceCodes)
        var index = 0
        while (index < lengths.size) {
            val symbol = symbol(names)
            if (symbol < 16) {
                lengths[index++] = symbol
                continue
            }
            val previous = if (symbol == 16) lengths[index - 1] else 0
            val times = when (symbol) {
                16 -> 3 + take(2)
                17 -> 3 + take(3)
                else -> 11 + take(7)
            }
            check(index + times <= lengths.size)
            repeat(times) { lengths[index++] = previous }
        }
        packed(Codes(lengths.copyOfRange(0, lengthCodes)), Codes(lengths.copyOfRange(lengthCodes, lengths.size)))
    }

    private fun packed(lengths: Codes, distances: Codes) {
        while (true) {
            val symbol = symbol(lengths)
            if (symbol == 256) return
            if (symbol < 256) {
                out[written++] = symbol.toByte()
                continue
            }
            val length = LENGTHS[symbol - 257] + take(LENGTH_EXTRA[symbol - 257])
            val far = symbol(distances)
            val distance = DISTANCES[far] + take(DISTANCE_EXTRA[far])
            check(distance <= written && written + length <= out.size)
            repeat(length) {
                out[written] = out[written - distance]
                written++
            }
        }
    }

    private companion object {
        val ORDER = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)
        val LENGTHS = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258)
        val LENGTH_EXTRA = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0)
        val DISTANCES = intArrayOf(1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577)
        val DISTANCE_EXTRA = intArrayOf(0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13)
        val fixedLengths = Codes(IntArray(288) { if (it < 144) 8 else if (it < 256) 9 else if (it < 280) 7 else 8 })
        val fixedDistances = Codes(IntArray(30) { 5 })
    }
}

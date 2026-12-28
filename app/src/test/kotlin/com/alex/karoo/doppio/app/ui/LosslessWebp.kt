package com.alex.karoo.doppio.app.ui

import java.io.File

/** What the tests read of a picture file: the head of a lossless WebP. */
internal object LosslessWebp {
    /** A RIFF file of type WEBP whose first chunk is VP8L, the lossless kind. */
    fun isOne(file: File): Boolean {
        val head = file.inputStream().use { it.readNBytes(16) }.toString(Charsets.ISO_8859_1)
        return head.startsWith("RIFF") && head.endsWith("WEBPVP8L")
    }

    /** The width and height in the VP8L chunk: 14 bits each, less one, after its signature byte. */
    fun sizeOf(file: File): Pair<Int, Int> {
        val b = file.inputStream().use { it.readNBytes(25) }.map { it.toInt() and 0xff }
        val bits = b[21] or (b[22] shl 8) or (b[23] shl 16) or (b[24] shl 24)
        return (bits and 0x3fff) + 1 to (bits ushr 14 and 0x3fff) + 1
    }
}

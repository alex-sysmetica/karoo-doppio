package com.alex.karoo.doppio.ui.kit

import kotlin.math.abs

/**
 * Makes the matrix of a QR code from a text, for the element `Qr`: a link that a phone opens with
 * its camera. Bytes in UTF-8, error correction M, versions 1 to 10, so up to [MOST] bytes. By
 * ISO/IEC 18004, along the lines of Project Nayuki's QR Code generator library
 * (THIRD_PARTY_NOTICES.md).
 */
object QrCode {
    /** The free modules that a code needs on each side. */
    const val QUIET = 4

    /** The longest text, in bytes. */
    const val MOST = 213

    /** The rows of the smallest code that holds [text]: `1` is a dark module, `0` a light one. */
    fun of(text: String): List<String> {
        val bytes = text.encodeToByteArray()
        require(bytes.size <= MOST) { "${bytes.size} bytes are too many for a code: $MOST at most" }
        val version = VERSIONS.first { it.room >= bytes.size }
        val words = version.withCorrection(dataWords(bytes, version))
        return (0 until MASKS)
            .map { mask -> Matrix(version).apply { fill(words, mask) } }
            .minBy(Matrix::penalty)
            .rows()
    }

    /** The mode, the length, the bytes, the end, and the pad words up to the version's room. */
    private fun dataWords(bytes: ByteArray, version: Version): IntArray {
        val bits = ArrayList<Boolean>(version.dataWords * 8)
        fun add(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits += value shr i and 1 == 1
        }
        add(BYTE_MODE, 4)
        add(bytes.size, version.lengthBits)
        bytes.forEach { add(it.toInt() and 0xFF, 8) }
        val room = version.dataWords * 8
        repeat(minOf(4, room - bits.size)) { bits += false }
        while (bits.size % 8 != 0) bits += false
        val words = IntArray(version.dataWords) { PADS[(it - bits.size / 8).mod(2)] }
        for (w in 0 until bits.size / 8) {
            words[w] = (0 until 8).fold(0) { v, i -> v shl 1 or if (bits[w * 8 + i]) 1 else 0 }
        }
        return words
    }

    /**
     * One size of the code. [words]: all its code words. [blocks]: how many blocks they are split
     * into, each with [correction] words of its own. [marks]: where its alignment marks stand.
     */
    private class Version(
        val n: Int,
        val words: Int,
        val blocks: Int,
        val correction: Int,
        val marks: List<Int>,
    ) {
        val size = 17 + 4 * n
        val dataWords = words - blocks * correction
        val lengthBits = if (n < 10) 8 else 16

        /** The bytes of text it holds. */
        val room = (dataWords * 8 - 4 - lengthBits) / 8

        /** [data] in blocks, each with its correction words, the blocks' words by turns. */
        fun withCorrection(data: IntArray): IntArray {
            val long = dataWords % blocks
            val least = dataWords / blocks
            val divisor = ReedSolomon.divisor(correction)
            var from = 0
            val parts = List(blocks) { b ->
                val size = least + if (b >= blocks - long) 1 else 0
                data.copyOfRange(from, from + size).also { from += size }
            }
            val checks = parts.map { ReedSolomon.remainder(it, divisor) }
            val out = ArrayList<Int>(words)
            for (i in 0..least) parts.forEach { if (i < it.size) out += it[i] }
            for (i in 0 until correction) checks.forEach { out += it[i] }
            return out.toIntArray()
        }
    }

    /** The code's modules. [fixed]: those of the marks and of the format, which no mask turns. */
    private class Matrix(private val version: Version) {
        private val size = version.size
        private val dark = Array(size) { BooleanArray(size) }
        private val fixed = Array(size) { BooleanArray(size) }

        fun rows(): List<String> = dark.map { row -> row.joinToString("") { if (it) "1" else "0" } }

        fun fill(words: IntArray, mask: Int) {
            for (i in 0 until size) {
                set(6, i, i % 2 == 0)
                set(i, 6, i % 2 == 0)
            }
            finder(3, 3)
            finder(size - 4, 3)
            finder(3, size - 4)
            val last = version.marks.size - 1
            version.marks.forEachIndexed { i, x ->
                version.marks.forEachIndexed { j, y ->
                    val onFinder = i == 0 && j == 0 || i == 0 && j == last || i == last && j == 0
                    if (!onFinder) alignment(x, y)
                }
            }
            format(mask)
            if (version.n >= 7) versionMarks()
            place(words, mask)
        }

        private fun set(x: Int, y: Int, on: Boolean) {
            dark[y][x] = on
            fixed[y][x] = true
        }

        private fun finder(cx: Int, cy: Int) {
            for (dy in -4..4) for (dx in -4..4) {
                val x = cx + dx
                val y = cy + dy
                if (x !in 0 until size || y !in 0 until size) continue
                val ring = maxOf(abs(dx), abs(dy))
                set(x, y, ring != 2 && ring != 4)
            }
        }

        private fun alignment(cx: Int, cy: Int) {
            for (dy in -2..2) for (dx in -2..2) {
                set(cx + dx, cy + dy, maxOf(abs(dx), abs(dy)) != 1)
            }
        }

        /** The correction level and the mask, twice, and the module that is always dark. */
        private fun format(mask: Int) {
            val data = LEVEL_M shl 3 or mask
            var rest = data
            repeat(10) { rest = rest shl 1 xor (rest shr 9) * 0x537 }
            val bits = (data shl 10 or rest) xor 0x5412
            fun bit(i: Int) = bits shr i and 1 == 1
            for (i in 0..5) set(8, i, bit(i))
            set(8, 7, bit(6))
            set(8, 8, bit(7))
            set(7, 8, bit(8))
            for (i in 9..14) set(14 - i, 8, bit(i))
            for (i in 0..7) set(size - 1 - i, 8, bit(i))
            for (i in 8..14) set(8, size - 15 + i, bit(i))
            set(8, size - 8, true)
        }

        private fun versionMarks() {
            var rest = version.n
            repeat(12) { rest = rest shl 1 xor (rest shr 11) * 0x1F25 }
            val bits = version.n shl 12 or rest
            for (i in 0 until 18) {
                val on = bits shr i and 1 == 1
                val a = size - 11 + i % 3
                set(a, i / 3, on)
                set(i / 3, a, on)
            }
        }

        /** The words' bits in pairs of columns from the right, up and down by turns, masked. */
        private fun place(words: IntArray, mask: Int) {
            var i = 0
            var right = size - 1
            while (right >= 1) {
                if (right == 6) right = 5
                for (step in 0 until size) {
                    val up = right + 1 and 2 == 0
                    val y = if (up) size - 1 - step else step
                    for (x in right downTo right - 1) {
                        if (fixed[y][x]) continue
                        val on = i < words.size * 8 && words[i / 8] shr (7 - i % 8) and 1 == 1
                        dark[y][x] = on != turns(mask, x, y)
                        i++
                    }
                }
                right -= 2
            }
        }

        private fun turns(mask: Int, x: Int, y: Int): Boolean = when (mask) {
            0 -> (x + y) % 2
            1 -> y % 2
            2 -> x % 3
            3 -> (x + y) % 3
            4 -> (x / 3 + y / 2) % 2
            5 -> x * y % 2 + x * y % 3
            6 -> (x * y % 2 + x * y % 3) % 2
            else -> ((x + y) % 2 + x * y % 3) % 2
        } == 0

        /** How hard the code is to read, by the standard's four rules. The least is the best. */
        fun penalty(): Int {
            val lines = dark.toList() + List(size) { x -> BooleanArray(size) { y -> dark[y][x] } }
            var sum = lines.sumOf(::runs)
            for (y in 0 until size - 1) for (x in 0 until size - 1) {
                val on = dark[y][x]
                val below = on == dark[y + 1][x] && on == dark[y + 1][x + 1]
                if (below && on == dark[y][x + 1]) sum += 3
            }
            val share = dark.sumOf { row -> row.count { it } } * 20 - size * size * 10
            return sum + abs(share) / (size * size) * 10
        }

        /** Five or more alike in a line, and what looks like a finder with four light beside it. */
        private fun runs(line: BooleanArray): Int {
            var sum = 0
            var from = 0
            for (i in 1..size) {
                if (i < size && line[i] == line[from]) continue
                if (i - from >= 5) sum += i - from - 2
                from = i
            }
            for (i in 0..size - FINDER.size) {
                if (FINDER.indices.all { line[i + it] == FINDER[it] }) sum += 40
                if (FINDER.indices.all { line[i + it] == FINDER[FINDER.lastIndex - it] }) sum += 40
            }
            return sum
        }
    }

    /** The error correction, over the field of 256 numbers with the polynomial 0x11D. */
    private object ReedSolomon {
        fun divisor(degree: Int): IntArray {
            val out = IntArray(degree).also { it[degree - 1] = 1 }
            var root = 1
            repeat(degree) {
                for (j in 0 until degree) {
                    out[j] = times(out[j], root) xor if (j + 1 < degree) out[j + 1] else 0
                }
                root = times(root, 2)
            }
            return out
        }

        fun remainder(data: IntArray, divisor: IntArray): IntArray {
            val out = IntArray(divisor.size)
            for (word in data) {
                val factor = word xor out[0]
                out.copyInto(out, 0, 1)
                out[out.lastIndex] = 0
                for (i in out.indices) out[i] = out[i] xor times(divisor[i], factor)
            }
            return out
        }

        private fun times(a: Int, b: Int): Int {
            var out = 0
            for (i in 7 downTo 0) {
                out = out shl 1 xor (out shr 7) * 0x11D
                out = out xor (b shr i and 1) * a
            }
            return out
        }
    }

    private const val BYTE_MODE = 4
    private const val LEVEL_M = 0
    private const val MASKS = 8
    private val PADS = intArrayOf(0xEC, 0x11)
    private val FINDER = "10111010000".map { it == '1' }

    private val VERSIONS = listOf(
        Version(1, 26, 1, 10, emptyList()),
        Version(2, 44, 1, 16, listOf(6, 18)),
        Version(3, 70, 1, 26, listOf(6, 22)),
        Version(4, 100, 2, 18, listOf(6, 26)),
        Version(5, 134, 2, 24, listOf(6, 30)),
        Version(6, 172, 4, 16, listOf(6, 34)),
        Version(7, 196, 4, 18, listOf(6, 22, 38)),
        Version(8, 242, 4, 22, listOf(6, 24, 42)),
        Version(9, 292, 5, 22, listOf(6, 26, 46)),
        Version(10, 346, 5, 26, listOf(6, 28, 50)),
    )
}

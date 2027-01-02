package com.alex.karoo.doppio.ui.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeTest {
    /** A code that a phone's reader has read, as it was made then. */
    @Test
    fun `the code of a word`() {
        val rows = listOf(
            "111111100111101111111",
            "100000101110001000001",
            "101110100101101011101",
            "101110100000101011101",
            "101110101001101011101",
            "100000100011001000001",
            "111111101010101111111",
            "000000000010000000000",
            "101010100010100010010",
            "010110011111010100111",
            "000111111101011101011",
            "110011000111110110010",
            "101001101101011101011",
            "000000001000001101011",
            "111111100110100010111",
            "100000100100001010011",
            "101110101110101101011",
            "101110100011010111010",
            "101110101111011110101",
            "100000100001110000010",
            "111111101101011000011",
        )
        assertEquals(rows, QrCode.of("dop" + "pio"))
    }

    @Test
    fun `a longer text takes the next size up`() {
        val sizes = mapOf(14 to 21, 15 to 25, 26 to 25, 42 to 29, 62 to 33, 84 to 37, 213 to 57)
        sizes.forEach { (length, size) ->
            val rows = QrCode.of("a".repeat(length))
            assertEquals("$length bytes", size, rows.size)
            assertTrue(rows.all { it.length == size })
        }
    }

    @Test
    fun `it has the three finders and the lines between them`() {
        val rows = QrCode.of("http://192.168.178.21:8080/abcdefghijkl/shots/s1234567")
        val last = rows.size - 7
        listOf(0 to 0, last to 0, 0 to last).forEach { (x, y) ->
            assertEquals("1111111", rows[y].substring(x, x + 7))
            assertEquals("1011101", rows[y + 3].substring(x, x + 7))
        }
        (8 until rows.size - 8).forEach { i ->
            assertEquals("row 6 at $i", if (i % 2 == 0) '1' else '0', rows[6][i])
            assertEquals("column 6 at $i", if (i % 2 == 0) '1' else '0', rows[i][6])
        }
    }

    @Test
    fun `a text counts by its bytes, and one too long is refused`() {
        assertEquals(25, QrCode.of("ї".repeat(8)).size)
        assertThrows(IllegalArgumentException::class.java) { QrCode.of("a".repeat(214)) }
    }
}

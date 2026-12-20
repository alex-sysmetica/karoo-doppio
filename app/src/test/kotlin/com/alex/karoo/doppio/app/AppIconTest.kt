package com.alex.karoo.doppio.app

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.util.zip.InflaterInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Doppio's own icon, `ic_doppio`: the Karoo shows it over the Blends where a page is set up. And
 * the one of Doppio DEV, which stands beside it there.
 */
class AppIconTest {
    private val icons = listOf("main", "debug").associateWith {
        File("src/$it/res/drawable-nodpi/ic_doppio.png").readBytes()
    }

    /** 1.0.0 had a square of one colour there, which takes less than 1 KB (KE-41). */
    @Test
    fun theIconIsTheDrawingAndNoStandIn() {
        for ((of, png) in icons) assertTrue("$of: ${png.size} bytes", png.size > 10_000)
    }

    @Test
    fun doppioDevHasAnIconOfItsOwn() {
        assertFalse(icons.getValue("main").contentEquals(icons.getValue("debug")))
    }

    /** The Karoo draws it as it is, on a white card: its round corners are its own. */
    @Test
    fun theIconIsASquareWithClearCorners() = icons.values.forEach(::assertSquareWithClearCorners)

    private fun assertSquareWithClearCorners(png: ByteArray) {
        val head = ByteBuffer.wrap(png, WIDTH_AT, 10)
        assertEquals("width and height", SIDE to SIDE, head.int to head.int)
        head.get()
        assertEquals("the colour type with alpha", RGBA, head.get().toInt())
        // The first row: its filter, then the first pixel, which every filter leaves as it is.
        val first = InflaterInputStream(pixels(png).inputStream()).use { it.readNBytes(5) }
        assertEquals("the alpha of the top left corner", 0, first[4].toInt())
    }

    /** The picture's packed rows: the `IDAT` chunks, one after the other. */
    private fun pixels(png: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        var at = SIGNATURE
        while (at < png.size) {
            val length = ByteBuffer.wrap(png, at, 4).int
            if (String(png, at + 4, 4, Charsets.US_ASCII) == "IDAT") out.write(png, at + 8, length)
            at += length + CHUNK_FRAME
        }
        return out.toByteArray()
    }

    private companion object {
        const val SIGNATURE = 8
        const val CHUNK_FRAME = 12
        const val WIDTH_AT = 16
        const val SIDE = 192
        const val RGBA = 6
    }
}

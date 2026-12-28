package com.alex.karoo.doppio.app

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Doppio's own icon, `ic_doppio`: the Karoo shows it over the Blends where a page is set up. */
class AppIconTest {
    private val png = File("src/main/res/drawable-nodpi/ic_doppio.png").readBytes()

    /** 1.0.0 had a square of one colour there, which takes less than 1 KB (KE-41). */
    @Test
    fun theIconIsTheDrawingAndNoStandIn() {
        assertTrue("${png.size} bytes", png.size > 10_000)
    }

    /** The Karoo draws it as it is, on a white card: its round corners are its own. */
    @Test
    fun theIconIsASquareWithClearCorners() {
        val head = ByteBuffer.wrap(png, WIDTH_AT, 10)
        assertEquals("width and height", SIDE to SIDE, head.int to head.int)
        head.get()
        assertEquals("the colour type with alpha", RGBA, head.get().toInt())
    }

    private companion object {
        const val WIDTH_AT = 16
        const val SIDE = 192
        const val RGBA = 6
    }
}

package com.alex.karoo.doppio.app.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The files of the app's pictures, `pic_<name>`. */
class PictureFilesTest {
    private val pictures = File("src/main/res").listFiles().orEmpty()
        .filter { it.name.startsWith("drawable") }
        .flatMap { it.listFiles().orEmpty().asList() }
        .filter { it.name.startsWith("pic_") }

    /** The same pixels as PNG, at a bit over half the size. */
    @Test
    fun everyPictureIsLosslessWebp() {
        assertTrue("the pictures are found", pictures.size > 100)
        assertEquals(emptyList<String>(), pictures.filterNot(::isLosslessWebp).map { it.name })
    }

    /** [WelcomeFloat] places a prop by its middle: an odd side would put it off by half a pixel. */
    @Test
    fun theWelcomePropsHaveEvenSides() {
        for (prop in WelcomeFloat.PROPS) {
            val (w, h) = size(pictures.single { it.name == "pic_welcome_${prop.name}.webp" })
            assertTrue("${prop.name} is $w x $h", w % 2 == 0 && h % 2 == 0)
        }
    }

    /** A RIFF file of type WEBP whose first chunk is VP8L, the lossless kind. */
    private fun isLosslessWebp(file: File): Boolean {
        val head = file.inputStream().use { it.readNBytes(16) }.toString(Charsets.ISO_8859_1)
        return head.startsWith("RIFF") && head.endsWith("WEBPVP8L")
    }

    /** The width and height in a VP8L chunk: 14 bits each, less one, after its signature byte. */
    private fun size(file: File): Pair<Int, Int> {
        val b = file.inputStream().use { it.readNBytes(25) }.map { it.toInt() and 0xff }
        val bits = b[21] or (b[22] shl 8) or (b[23] shl 16) or (b[24] shl 24)
        return (bits and 0x3fff) + 1 to (bits ushr 14 and 0x3fff) + 1
    }
}

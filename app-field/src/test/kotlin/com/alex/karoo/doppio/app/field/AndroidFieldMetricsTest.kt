package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.RowKey
import com.alex.karoo.doppio.app.core.field.TextBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** The parts of the metrics that need no Android class. */
class AndroidFieldMetricsTest {

    @Test
    fun theIdNamesTheValueFontAndSkia() {
        assertEquals("relative/skia", metricsId(standIn = false))
        assertEquals("plex-standin/skia", metricsId(standIn = true))
    }

    /** A path that starts 2 px right of the origin and reaches from 70 above to 8 below. */
    @Test
    fun theInkBoxHasTheSignsOfACanvas() {
        assertEquals(
            TextBox(advance = 46.0, inkLeft = -2.0, inkRight = 44.0, ascent = 70.0, descent = 8.0),
            textBox(46f, left = 2f, top = -70f, right = 44f, bottom = 8f),
        )
    }

    @Test
    fun inkLeftOfTheOriginIsPositive() {
        val box = textBox(46f, left = -3.5f, top = 0f, right = 1f, bottom = 0f)
        assertEquals(3.5, box.inkLeft, 0.0)
    }

    /** TextBox compares its numbers as data, and -0.0 is not 0.0 there. */
    @Test
    fun textWithoutInkHasNoNegativeZero() {
        assertEquals(
            TextBox(12.0, 0.0, 0.0, 0.0, 0.0),
            textBox(12f, left = 0f, top = 0f, right = -0f, bottom = -0f),
        )
    }

    @Test
    fun greyAndBlackAreOneProbe() {
        val black = RowKey.Value("88", 90, 0.5, Anchor.INK_RIGHT, 0.25, grey = false, flat = true)
        assertEquals(black, skiaKey(black.copy(grey = true)))
        assertEquals(black, skiaKey(black))
        assertNotEquals(skiaKey(black), skiaKey(black.copy(flat = false)))
    }

    /** The outline is painted, so a bold probe and a plain one are two. */
    @Test
    fun theOutlineIsPartOfTheProbe() {
        val black = RowKey.Value("88", 90, 0.5, Anchor.INK_RIGHT, 0.25, grey = false, flat = true)
        val bold = black.copy(stroke = 2.7)
        assertEquals(bold, skiaKey(bold.copy(grey = true)))
        assertNotEquals(skiaKey(black), skiaKey(bold))
    }

    @Test
    fun aLabelKeyStaysAsItIs() {
        val key = RowKey.Label("SPEED", Face.LABEL, 25.5, 0.0, 0.5)
        assertSame(key, skiaKey(key))
    }
}

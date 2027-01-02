package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import com.alex.karoo.doppio.app.core.math.JsMath
import org.junit.Assert.assertEquals
import org.junit.Test

/** Numbers round and print as in the design's own code, which is JavaScript. */
class NumbersTest {
    @Test
    fun aHalfGoesUpAlsoBelowZero() {
        assertEquals(3, JsMath.round(2.5))
        assertEquals(4, JsMath.round(3.5))
        assertEquals(-2, JsMath.round(-2.5))
        assertEquals(-3, JsMath.round(-2.6))
        assertEquals(0, JsMath.round(-0.5))
    }

    @Test
    fun aProductIsNeverRoundedBeforeItsFloor() {
        // 180 × 0.70 is 125.99999999999999 as a double.
        assertEquals(125, JsMath.floor(180 * 0.70))
        assertEquals(118, JsMath.floor(170 * 0.70))
        assertEquals(126, JsMath.ceil(180 * 0.70))
        assertEquals(-3, JsMath.floor(-2.1))
        assertEquals(-2, JsMath.ceil(-2.1))
    }

    @Test
    fun roundTextPrintsAWholeNumber() {
        assertEquals("9", JsMath.roundText("9.4"))
        assertEquals("10", JsMath.roundText("9.6"))
        assertEquals("100", JsMath.roundText("99.5"))
        assertEquals("0", JsMath.roundText("-0.4"))
        assertEquals("0", JsMath.roundText("-0.5"))
        assertEquals("-1", JsMath.roundText("-0.6"))
        assertEquals("-2", JsMath.roundText("-2.5"))
    }

    @Test
    fun shortenDropsTheDecimalsOfANumber() {
        assertEquals("9", ValueRun.shorten("9.4"))
        assertEquals("10", ValueRun.shorten("9.6"))
        assertEquals("100", ValueRun.shorten("99.5"))
        assertEquals("0", ValueRun.shorten("-0.4"))
        assertEquals("3", ValueRun.shorten("3.4"))
    }

    /** A temperature of the body keeps its tenth, and gives it up before it goes (KE-240). */
    @Test
    fun theLeastOfATemperatureIsInWholeDegrees() {
        assertEquals("38.9°", ValueRun.shorten("38.9°"))
        assertEquals("39°", ValueRun.least("38.9°"))
        assertEquals("-1°", ValueRun.least("-0.6°"))
        assertEquals("the least of a number is the short one", "9", ValueRun.least("9.4"))
        for (text in listOf("18°", "--", "12:34", "82%")) assertEquals(text, ValueRun.least(text))
    }

    @Test
    fun shortenLeavesEveryOtherTextAsItIs() {
        for (text in listOf("142", "12:34", "1:05:09", "-6%/h", "82%", "--", "-", "", "1.", ".5")) {
            assertEquals(text, ValueRun.shorten(text))
        }
    }
}

package com.alex.karoo.doppio.app.core.field

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BoldStrokeTest {
    @Test
    fun offIsExactlyNoStroke() {
        for (size in listOf(0, 1, 29, 88, 180)) {
            val w = BoldStroke.stroke(0, size)
            assertEquals(0.0.toRawBits(), w.toRawBits())
            // A term added at Off leaves a coordinate's bits as they were.
            assertEquals(123.456.toRawBits(), (123.456 + w / 2).toRawBits())
            assertEquals((-0.5).toRawBits(), (-0.5 - w * 0.8 / 2).toRawBits())
        }
    }

    @Test
    fun eachStepIsItsShareOfTheSize() {
        assertEquals(listOf(0.0, 0.01, 0.02, 0.03), BoldStroke.SHARE)
        assertEquals(1.8, BoldStroke.stroke(1, 180), 1e-12)
        assertEquals(3.6, BoldStroke.stroke(2, 180), 1e-12)
        assertEquals(5.4, BoldStroke.stroke(3, 180), 1e-12)
        assertEquals(0.88, BoldStroke.stroke(1, 88), 1e-12)
        for (step in 0..BoldStroke.MAX) {
            assertEquals(BoldStroke.SHARE[step] * 47, BoldStroke.stroke(step, 47), 0.0)
        }
    }

    @Test
    fun aStepOutsideZeroToThreeIsRefused() {
        for (step in listOf(-1, 4, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { BoldStroke.stroke(step, 88) }
        }
    }
}

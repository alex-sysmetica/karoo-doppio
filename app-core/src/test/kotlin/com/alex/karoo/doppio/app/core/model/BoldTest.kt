package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.field.BoldStroke
import org.junit.Assert.assertEquals
import org.junit.Test

class BoldTest {
    /** Each stored step is one the engine draws, and every step it draws can be stored. */
    @Test
    fun theStepsAreTheEnginesFromOffToItsHighest() =
        assertEquals((0..BoldStroke.MAX).toList(), Bold.entries.map { it.step })

    @Test
    fun aFreshStyleIsOff() {
        assertEquals(Bold.OFF, StyleSettings().mainBold)
        assertEquals(Bold.OFF, StyleSettings().secondBold)
    }
}

package com.alex.karoo.doppio.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingFadeTest {
    @Test
    fun theRingFadesOutInTheTimeAPillTakesToLeave() {
        assertEquals(PillMotion.LEAVE_MS, RingFade.MS)
        assertEquals("whole when it starts", 1.0, RingFade.opacity(0), 0.0)
        assertEquals("gone at the end", 0.0, RingFade.opacity(RingFade.MS), 1e-9)
        assertEquals("and after", 0.0, RingFade.opacity(RingFade.MS * 3), 1e-9)
        assertEquals("before is the start", 1.0, RingFade.opacity(-5), 0.0)
    }

    @Test
    fun itGoesQuickAtFirstAndNeverComesBack() {
        val steps = (0..RingFade.MS).map { RingFade.opacity(it) }
        assertTrue("never brighter again", steps.zipWithNext().all { (a, b) -> b <= a })
        val half = steps[(RingFade.MS / 2).toInt()]
        assertTrue("more than half gone halfway: $half", half < 0.5)
    }
}

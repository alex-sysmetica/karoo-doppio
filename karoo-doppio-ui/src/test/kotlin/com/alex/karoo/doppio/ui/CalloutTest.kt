package com.alex.karoo.doppio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a callout's texts go beside its arrow (KE-37). */
class CalloutTest {
    private val width = 206.0

    @Test
    fun theArrowTakesItsAdvanceAndTheGap() {
        assertEquals(46.09375, Callout.ARROW_ROOM, 0.0)
        assertEquals(width - 46.09375, Callout.textRoom(width), 0.0)
    }

    /** The texts end at the right edge, away from the arrow. */
    @Test
    fun withTheArrowOnTheLeftTheTextsStartAfterIt() {
        val left = Callout.textLeft(ArrowDir.LEFT)
        assertEquals(Callout.ARROW_ROOM, left, 0.0)
        assertEquals(width, left + Callout.textRoom(width), 0.0)
    }

    /** The texts start at the left edge and end before the arrow. */
    @Test
    fun withTheArrowOnTheRightTheTextsEndBeforeIt() {
        val left = Callout.textLeft(ArrowDir.RIGHT)
        assertEquals(0.0, left, 0.0)
        assertEquals(width - Callout.ARROW_ROOM, left + Callout.textRoom(width), 0.0)
    }
}

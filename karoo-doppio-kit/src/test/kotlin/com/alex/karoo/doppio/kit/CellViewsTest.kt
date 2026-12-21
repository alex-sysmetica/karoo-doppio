package com.alex.karoo.doppio.kit

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a cell's picture is cut. The views themselves are checked on the emulator. */
class CellViewsTest {
    @Test
    fun theStripIsAsTallAsAsked() {
        assertEquals(46, CellViews.cutAt(asked = 46, height = 142))
        assertEquals(1, CellViews.cutAt(asked = 1, height = 142))
    }

    @Test
    fun noStripAskedLeavesThePictureWhole() {
        assertEquals(0, CellViews.cutAt(asked = 0, height = 142))
        assertEquals(0, CellViews.cutAt(asked = -5, height = 142))
    }

    @Test
    fun theBodyKeepsTwoRows() {
        assertEquals(140, CellViews.cutAt(asked = 142, height = 142))
        assertEquals(140, CellViews.cutAt(asked = 1_000, height = 142))
        assertEquals(1, CellViews.cutAt(asked = 46, height = 3))
    }

    @Test
    fun aCellTooLowForBothStaysWhole() {
        assertEquals(0, CellViews.cutAt(asked = 46, height = 2))
        assertEquals(0, CellViews.cutAt(asked = 46, height = 1))
    }
}

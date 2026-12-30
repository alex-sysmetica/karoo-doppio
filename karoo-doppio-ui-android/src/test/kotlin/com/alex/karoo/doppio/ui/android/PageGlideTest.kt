package com.alex.karoo.doppio.ui.android

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where an eased move of the page starts ([glideStart]). The screen is 800 px high. */
class PageGlideTest {
    @Test
    fun aMoveStartsWhereThePageIs() {
        assertEquals(300, glideStart(shown = 300, goal = 500, height = 2600, oldHeight = 2600))
        assertEquals("one that got longer", 300, glideStart(300, 500, 2600, oldHeight = 1600))
    }

    @Test
    fun aPageThatGetsShorterStartsFromItsNewEnd() {
        assertEquals(800, glideStart(shown = 1450, goal = 0, height = 1600, oldHeight = 2600))
        assertEquals("over the new end", 300, glideStart(300, 0, height = 1600, oldHeight = 2600))
    }

    /** Past its end before, and longer now, but not as long as it was scrolled. */
    @Test
    fun aPageThatGetsLongerStartsFromItsEndToo() {
        assertEquals(896, glideStart(shown = 1014, goal = 0, height = 1696, oldHeight = 1428))
    }

    @Test
    fun aFoldThatLeavesThePagePastItsEndMovesNothing() {
        assertEquals(1450, glideStart(shown = 1450, goal = 1450, height = 1600, oldHeight = 2600))
    }

    @Test
    fun aPageThatStandsPastItsEndMovesOnFromThere() {
        assertEquals("to the margin", 1450, glideStart(1450, 1434, height = 1600, oldHeight = 1600))
        assertEquals("up a row", 1434, glideStart(1434, 1034, height = 1600, oldHeight = 1600))
    }

    /** The page follows a stop that its own press moved: nothing is to be seen of that (KE-223). */
    @Test
    fun aPageThatFollowedItsStopIsThereAtOnce() {
        assertEquals("rows came over it", 906, glideStart(700, 906, 2200, 1994, anchored = 206))
        assertEquals("they went", 700, glideStart(906, 700, 1994, 2200, anchored = -206))
        assertEquals("as far as the page goes", 0, glideStart(150, 0, 1994, 2200, anchored = -150))
        assertEquals("on its way before", 500, glideStart(294, 906, 2200, 1994, anchored = 206))
    }
}

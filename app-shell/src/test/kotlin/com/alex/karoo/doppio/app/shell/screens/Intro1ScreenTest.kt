package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.ArrowDir
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `intro1` against its fixture lines: among them the state `pins`, whose rider's Main size,
 * Secondary size and Long names must not reach the two examples.
 */
class Intro1ScreenTest {
    @Test
    fun everyLineOfIntro1IsTheDesignsPage() {
        val lines = ScreenParity.check(ScreenId.INTRO1)
        println("intro1: $lines fixture lines equal")
    }

    /** What no line holds: the mark and tone of Next, and the side of each callout's arrow. */
    @Test
    fun nextIsAnArrowAndEachCalloutPointsAtItsExample() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO1 }
        assertTrue("no line of intro1", lines.isNotEmpty())
        lines.forEach { line ->
            val elements = Intro1Screen.build(line.ctx()).elements.associateBy { it.id.id }
            val next = elements.getValue("next") as Pill
            assertEquals(line.where, MarkIds.NEXT, next.icon)
            assertEquals(line.where, PillTone.ACTION, next.tone)
            assertEquals(line.where, ArrowDir.LEFT, (elements.getValue("ca") as Callout).arrow)
            assertEquals(line.where, ArrowDir.RIGHT, (elements.getValue("cb") as Callout).arrow)
        }
    }
}

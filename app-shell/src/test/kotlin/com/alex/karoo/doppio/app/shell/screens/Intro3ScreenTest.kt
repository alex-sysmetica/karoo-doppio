package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `intro3` against its fixture lines. */
class Intro3ScreenTest {
    @Test
    fun everyLineOfIntro3IsTheDesignsPage() {
        val lines = ScreenParity.check(ScreenId.INTRO3)
        assertExportedStates(
            ScreenId.INTRO3, "fresh", "arrows_on", "text_on", "header", "intro_again",
        )
        println("intro3: $lines fixture lines equal")
    }

    /** What no line holds: the mark and tone of Next, and the padding of the two rows. */
    @Test
    fun nextIsAnArrowAndTheRowsStand12PxFromTheEdges() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO3 }
        assertTrue("no line of intro3", lines.isNotEmpty())
        lines.forEach { line ->
            val elements = Intro3Screen.build(line.ctx()).elements.associateBy { it.id.id }
            val next = elements.getValue("next") as Pill
            assertEquals(line.where, MarkIds.NEXT, next.icon)
            assertEquals(line.where, PillTone.ACTION, next.tone)
            listOf("r1", "r2").forEach { id ->
                val row = elements.getValue(id) as FieldPair
                assertEquals("${line.where} · $id", 12, row.pad)
                assertNull("${line.where} · $id", row.loop)
            }
        }
    }
}

package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `intro2` against its fixture lines, the state `lap_bar_on` among them. */
class Intro2ScreenTest {
    @Test
    fun everyLineOfIntro2IsTheDesignsPage() {
        val lines = ScreenParity.check(ScreenId.INTRO2)
        assertExportedStates(
            ScreenId.INTRO2,
            "fresh", "arrows_on", "text_on", "header", "lap_bar_on", "intro_again",
        )
        println("intro2: $lines fixture lines equal")
    }

    /** What no line holds: the mark and tone of Next, and the two cards without a chevron. */
    @Test
    fun nextIsAnArrowAndTheCardsHaveNoChevron() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO2 }
        assertTrue("no line of intro2", lines.isNotEmpty())
        lines.forEach { line ->
            val elements = Intro2Screen.build(line.ctx()).elements.associateBy { it.id.id }
            val next = elements.getValue("next") as Pill
            assertEquals(line.where, MarkIds.NEXT, next.icon)
            assertEquals(line.where, PillTone.ACTION, next.tone)
            listOf("c1", "c2").forEach { id ->
                val card = elements.getValue(id) as FieldCard
                assertFalse("${line.where} · $id", card.chevron)
                assertFalse("${line.where} · $id", card.selected)
            }
        }
    }
}

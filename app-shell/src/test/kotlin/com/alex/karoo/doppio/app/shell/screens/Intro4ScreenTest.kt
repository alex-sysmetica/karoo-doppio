package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.Tape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `intro4` against its fixture lines: the two fields with their extras, turns and shadows in
 * every state, `header` among them, where the line's layout is Header and the engine draws both
 * in Baseline.
 */
class Intro4ScreenTest {
    @Test
    fun everyLineOfIntro4EqualsThePage() {
        val lines = ScreenParity.check(ScreenId.INTRO4)
        assertRecordedStates(
            ScreenId.INTRO4, "fresh", "arrows_on", "text_on", "header", "intro_again",
        )
        println("intro4: $lines fixture lines equal")
    }

    /**
     * What no line holds: the mark and tone of Next and the turn of the tape. Only the two fields
     * on the paper have a shadow; the panel holds no field of its own.
     */
    @Test
    fun nextIsAnArrowTheTapeIsTurnedAndOnlyTheTwoCardsHaveAShadow() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO4 }
        assertTrue("no line of intro4", lines.isNotEmpty())
        lines.forEach { line ->
            val elements = Intro4Screen.build(line.ctx()).elements
            val byId = elements.associateBy { it.id.id }
            val next = byId.getValue("next") as Pill
            // Shown alone to a rider who is set up, the introduction ends on Home.
            val mark = if (line.ui.state.introDone) MarkIds.HOME else MarkIds.NEXT
            assertEquals(line.where, mark, next.icon)
            assertEquals(line.where, PillTone.ACTION, next.tone)
            assertEquals(line.where, -4.0, (byId.getValue("tape") as Tape).angleDeg, 0.0)
            assertNull(line.where, (byId.getValue("panel") as Panel).inner)
            val shadowed = elements.filterIsInstance<Field>().filter { it.shadow }.map { it.id.id }
            assertEquals(line.where, listOf("wind", "axs"), shadowed)
        }
    }

    /**
     * Next takes the outcome Skip takes from the first-run block (`leaveIntroduction`). In the
     * first run both go to the language and drop the same entries, whichever screen an entry
     * shows; shown alone to a rider who is set up, both end on Home.
     */
    @Test
    fun nextLeavesTheIntroductionAsSkipDoes() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO4 }
        assertTrue("no line of intro4", lines.isNotEmpty())
        lines.forEach { line ->
            val ctx = line.ctx()
            val stops = Intro4Screen.build(ctx).stops.associateBy { it.id.id }
            val next = stops.getValue("next").press(ctx)!!
            val skip = stops.getValue("skip").press(ctx)!!
            if (line.ui.state.introDone) {
                assertEquals(line.where, Outcome(reset = Route(ScreenId.HOME)), next)
                assertEquals(line.where, next, skip)
                return@forEach
            }
            assertEquals(line.where, Route(ScreenId.LANG), next.go)
            assertEquals(line.where, skip.go, next.go)
            assertTrue(line.where, next.drop!!(Route(ScreenId.WELCOME)))
            ScreenId.entries.forEach { screen ->
                val entry = Route(screen)
                assertEquals("${line.where} · ${screen.id}", skip.drop!!(entry), next.drop!!(entry))
            }
        }
    }
}

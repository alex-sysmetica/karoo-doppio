package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** `done` and `howto`, the two pages of one file, against their fixture lines. */
class HowToScreenTest {
    @Test
    fun everyLineOfDoneIsTheDesignsPage() {
        val lines = ScreenParity.check(ScreenId.DONE)
        assertExportedStates(ScreenId.DONE, "fresh", "arrows_on", "text_on")
        println("done: $lines fixture lines equal")
    }

    @Test
    fun everyLineOfHowtoIsTheDesignsPage() {
        val lines = ScreenParity.check(ScreenId.HOWTO)
        assertExportedStates(ScreenId.HOWTO, "fresh", "arrows_on", "text_on")
        println("howto: $lines fixture lines equal")
    }

    /** What no line varies: the colour. `done`'s picture wears the rider's, whichever it is. */
    @Test
    fun allSetWearsTheRidersColour() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.DONE }
        assertTrue("no line of done", lines.isNotEmpty())
        lines.forEach { line ->
            listOf(ColourIds.KAROO, ColourIds.COBALT, ColourIds.PUMPKIN).forEach { colour ->
                val rider = line.ui.copy(style = line.ui.style.copy(colour = colour))
                val ill = HowToScreen.build(line.ctx(FakeEditor(rider))).elements
                    .single { it.id.id == "ill" } as Picture
                val tinted = PictureRef(PictureIds.ALL_SET.value, ColourRef(colour.value))
                assertEquals("${line.where} · ${colour.value}", tinted, ill.picture)
            }
        }
    }

    /**
     * What no line holds: Home on `done` is the house in the rider's colour, the one pill that
     * finishes the first run; Got it on `howto` is the tick in the routine tone.
     */
    @Test
    fun homeIsTheHouseInTheAccentAndGotItTheTick() {
        val lines = ScreenFixtures.lines()
            .filter { it.screen == ScreenId.DONE || it.screen == ScreenId.HOWTO }
        assertTrue("no line of done or howto", lines.isNotEmpty())
        lines.forEach { line ->
            val next = HowToScreen.build(line.ctx()).elements.single { it.id.id == "next" } as Pill
            if (line.screen == ScreenId.DONE) {
                assertEquals(line.where, MarkIds.HOME, next.icon)
                assertEquals(line.where, PillTone.ACCENT, next.tone)
            } else {
                assertEquals(line.where, MarkIds.TICK, next.icon)
                assertEquals(line.where, PillTone.ACTION, next.tone)
            }
        }
    }
}

package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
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
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Heights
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

    /**
     * `done`'s eyebrow is one caps line at 23 px, its box as high as that line; the heading is
     * 2 px under it, the steps 12 px under the heading and the footer 12 px under the steps.
     */
    @Test
    fun theEyebrowHoldsItsLineAndWhatIsUnderItFollows() {
        val line = ScreenFixtures.line(Lang("en"), "done__fresh")
        val byId = HowToScreen.build(HomeFieldChecks.measuredByLength(line.ctx(), 8.0)).elements
            .associateBy { it.id.id }
        val eyebrow = byId.getValue("step") as Text
        assertEquals(TextStyle.EYEBROW, eyebrow.style)
        assertEquals(1, eyebrow.lines.size)
        assertEquals(Heights.text(TextStyle.EYEBROW, 1), eyebrow.rect.h, 0.0)
        val heading = byId.getValue("h").rect
        assertEquals(eyebrow.rect.y + eyebrow.rect.h + 2, heading.y, 0.0)
        assertEquals(heading.y + heading.h + 12, byId.getValue("s1").rect.y, 0.0)
        val last = byId.getValue("s3").rect
        assertEquals(last.y + last.h + 12, byId.getValue("p").rect.y, 0.0)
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

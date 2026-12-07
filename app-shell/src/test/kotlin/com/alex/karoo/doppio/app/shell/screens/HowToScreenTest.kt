package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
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
        println("done: $lines fixture lines equal")
    }

    @Test
    fun everyLineOfHowtoIsTheDesignsPage() {
        val lines = ScreenParity.check(ScreenId.HOWTO)
        println("howto: $lines fixture lines equal")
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

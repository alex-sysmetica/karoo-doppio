package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `setupZones` against every fixture line of it, and that it is the page about zones of the pages
 * after an update, under the setup's own top (KE-237).
 */
class ZonesScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.SETUP_ZONES)
        println("setupZones: $lines fixture lines equal")
    }

    /**
     * In every language, state and voice both pages have the same bar, settings and note, in the
     * same order, each as far under the one before; and the same stops.
     */
    @Test
    fun itHoldsWhatThePageAfterAnUpdateHolds() {
        var compared = 0
        ScreenFixtures.langs.forEach { lang ->
            val lines = ScreenFixtures.lines(lang)
            val after = lines.filter { it.screen == ScreenId.ZONES_NEW }.associateBy { it.state }
            lines.filter { it.screen == ScreenId.SETUP_ZONES }.forEach line@{ line ->
                val other = after[line.state] ?: return@line
                val setup = ZonesScreen.build(line.ctx())
                val update = NewZonesScreen.build(other.ctx(root = false))
                assertEquals(line.where, body(update.elements), body(setup.elements))
                val pills = setOf("next", "skip")
                assertEquals(
                    line.where,
                    update.stops.map { it.id.id } - pills, setup.stops.map { it.id.id } - pills,
                )
                compared++
            }
        }
        assertTrue("$compared pages compared", compared >= 2 * ScreenFixtures.langs.size)
    }

    /** It scrolls under the blur, with the setup's dots and Skip on top. */
    @Test
    fun itScrollsUnderTheBlurOfTheFirstRunPages() = eachLine(ScreenId.SETUP_ZONES) { line, frame ->
        assertTrue(line.where, frame.contentHeight > Dims.SCREEN_H)
        assertTrue(line.where, frame.blursEdges)
        assertEquals(line.where, 1, frame.elements.filterIsInstance<Dots>().count { it.fixed })
        assertEquals(line.where, 1, frame.elements.filterIsInstance<SkipPill>().count { it.fixed })
    }

    /** The buttons come in at Zone look, and until they do ● goes on: a new rider can pass by. */
    @Test
    fun itStartsAtItsFirstSetting() = eachLine(ScreenId.SETUP_ZONES) { line, frame ->
        assertEquals(line.where, StopId("zl"), frame.start)
        val ctx = line.ctx()
        val next = ZonesScreen.build(ctx).stops.single { it.isNext }
        assertEquals(line.where, Outcome(go = Route(ScreenId.DONE)), next.press(ctx))
    }

    @Test
    fun theNextPillGoesOnWithAnArrow() = eachLine(ScreenId.SETUP_ZONES) { _, frame ->
        frame.assertNext(MarkIds.NEXT)
    }

    /** From the zone bar on, each element with its place under the bar. */
    private fun body(elements: List<Element>): List<Pair<String, Double>> {
        val bar = elements.single { it.id.id == "bar" }
        assertTrue(bar is ZoneRows)
        val from = elements.indexOf(bar)
        return elements.drop(from).filter { !it.fixed }.map { it.id.id to it.rect.y - bar.rect.y }
    }
}

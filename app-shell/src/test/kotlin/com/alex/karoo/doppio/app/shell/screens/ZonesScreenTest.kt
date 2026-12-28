package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.ScreenFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `setupZones` against every fixture line of it, and what no line holds: the zone loop and the
 * pair's padding, Zone tint greyed by each of its two reasons alone, and the Next pill.
 */
class ZonesScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.SETUP_ZONES)
        println("setupZones: $lines fixture lines equal")
    }

    /** While examples may move: every zone of each example, in one 3.5 s cycle. */
    @Test
    fun theExamplesAlwaysLoopThroughTheirZones() {
        val line = fresh()
        val moving = build(line, line.ui.style)
        assertTrue(line.animate && line.ui.app.animateExamples)
        val loop = requireNotNull((moving.element("pv") as FieldPair).loop)
        assertEquals(3500, loop.cycleMs)
        assertEquals((1..5).map { "zone $it of 5" }, loop.a.map(::zoneOf))
        assertEquals((1..7).map { "zone $it of 7" }, loop.b.map(::zoneOf))
        assertEquals(12, (moving.element("pv") as FieldPair).pad)

        // The loop is how the step explains zones: neither switch stills it (KE-94).
        val still = line.ui.copy(
            app = line.ui.app.copy(animateExamples = false, reduceAnimation = true),
        )
        val pair = ZonesScreen.build(line.ctx(FakeEditor(still))).element("pv") as FieldPair
        assertEquals(loop, pair.loop)
    }

    /** On the recorded widths, in every language and voice there is a recording of (KE-206). */
    @Test
    fun thePageFitsOneScreenInEveryLanguageAndVoice() {
        val lines = ScreenFixtures.langs.flatMap { ScreenFixtures.lines(it) }
            .filter { it.screen == ScreenId.SETUP_ZONES }
        assertTrue("both voices", lines.map { it.ui.app.mechanicTexts }.toSet().size == 2)
        for (line in lines) {
            ZoneLookPagesTest.assertFits(line.where, Screens.screen(line.route).build(line.ctx()))
        }
    }

    @Test
    fun zoneTintIsGreyedWithTheKarooZoneColoursAlone() =
        assertGreyed(fresh().ui.style.copy(zoneColours = ZoneColours.KAROO))

    @Test
    fun zoneTintIsGreyedWithHighlightOnTheSecondValueAlone() =
        assertGreyed(fresh().ui.style.copy(highlight = Highlight.SECONDARY))

    @Test
    fun zoneTintIsAStopWithShadesOrOneColourAndHighlightOnMain() {
        listOf(ZoneColours.SHADES, ZoneColours.ONE).forEach { zones ->
            val frame = build(fresh(), fresh().ui.style.copy(zoneColours = zones))
            assertTrue((frame.element("sZt") as Row).enabled)
            assertTrue(frame.stops.any { it.id.id == "sZt" })
            assertTrue(frame.touch.isEmpty())
        }
    }

    @Test
    fun theNextPillGoesOnWithAnArrow() = eachLine(ScreenId.SETUP_ZONES) { _, frame ->
        frame.assertNext(MarkIds.NEXT)
    }

    /** Zone tint, tapped while greyed, says why; a key press never lands on it. */
    @Test
    fun theGreyedZoneTintWalkPassesOverTheRealScreen() {
        assertEquals(RecordPlan.LANGS.size, replayWalks("greyed_zone_tint"))
    }

    private fun assertGreyed(style: StyleSettings) {
        val frame = build(fresh(), style)
        val row = frame.element("sZt") as Row
        assertFalse(row.enabled)
        assertEquals("unavailable", row.spoken?.state)
        assertTrue(frame.stops.none { it.id.id == "sZt" })
        assertEquals(listOf(ElementId("sZt")), frame.touch.map { it.element })
    }

    private fun fresh(): ScreenLine = ScreenFixtures.line(Lang("en"), "setupZones__fresh")

    private fun build(line: ScreenLine, style: StyleSettings): ScreenFrame<BuildCtx> =
        ZonesScreen.build(line.ctx(FakeEditor(line.ui.copy(style = style))))

    private fun zoneOf(shot: FieldShot): String {
        val zone = (shot.content as FieldContent.Values).second as Second.Zone
        return "zone ${zone.n} of ${zone.of}"
    }
}

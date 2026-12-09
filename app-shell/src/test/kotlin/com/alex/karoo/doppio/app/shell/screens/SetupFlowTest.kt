package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.PresetIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The setup's order since 2026-12-09 (KE-105): Which cup is yours? before When a name runs long,
 * which only a Baseline style asks; the dots that count it from the cup on; and the cup's cards,
 * 12 px from the edges, that never make the page scroll.
 */
class SetupFlowTest {
    @Test
    fun theCupComesAfterTheKitAndLongNamesOnlyAfterABaselineCup() {
        assertEquals(Route(ScreenId.SETUP1), next(ScreenId.TINT, BASELINE))
        assertEquals(Route(ScreenId.SETUP2), next(ScreenId.SETUP1, BASELINE))
        assertEquals(Route(ScreenId.SETUP_ZONES), next(ScreenId.SETUP1, HEADER))
        assertEquals(Route(ScreenId.SETUP_ZONES), next(ScreenId.SETUP2, BASELINE))
    }

    /**
     * Six dots until the cup; from the cup on, seven for a Baseline style and six for a Header
     * one. Where the page is not counted, its place (the fourth) is [Dots.gone].
     */
    @Test
    fun theDotsCountLongNamesFromTheCupOnForBaselineOnly() {
        val six = listOf(6, 3)
        assertEquals(listOf(0) + six, dots(ScreenId.LANG, BASELINE))
        assertEquals(listOf(1) + six, dots(ScreenId.TINT, BASELINE))
        assertEquals(listOf(1) + six, dots(ScreenId.TINT, HEADER))
        assertEquals(listOf(2, 7, -1), dots(ScreenId.SETUP1, BASELINE))
        assertEquals(listOf(2) + six, dots(ScreenId.SETUP1, HEADER))
        assertEquals(listOf(3, 7, -1), dots(ScreenId.SETUP2, BASELINE))
        assertEquals(listOf(4, 7, -1), dots(ScreenId.SETUP_ZONES, BASELINE))
        assertEquals(listOf(3) + six, dots(ScreenId.SETUP_ZONES, HEADER))
    }

    @Test
    fun theDotsKnowTheirPlaceInTheFullRow() {
        val tint = Dots(dotsId, rect, count = 6, current = 1, gone = 3)
        assertEquals(7, tint.full)
        assertEquals(listOf(0, 1, 2, 4, 5, 6), (0 until 6).map(tint::place))
        val cup = Dots(dotsId, rect, count = 7, current = 2)
        assertEquals(7, cup.full)
        assertEquals((0 until 7).toList(), (0 until 7).map(cup::place))
    }

    /**
     * The cards run 12 px from the screen's edges and 8 px apart both ways, their ticks by the
     * name, their fields at one scale of 80 % at most; and the page ends above the pills even
     * when every word is wide, at 12 px a character.
     */
    @Test
    fun theCupsCardsStand12PxFromTheEdgesAndNeverScroll() {
        for (px in listOf(8.0, 12.0)) {
            val line = ScreenFixtures.line(Lang("en"), "setup1__fresh")
            val frame = PresetsScreen.build(HomeFieldChecks.measuredByLength(line.ctx(), px))
            val cards = frame.elements.filterIsInstance<FieldOptionCard>()
            assertEquals(6, cards.size)
            assertEquals(setOf(12.0, 244.0), cards.map { it.rect.x }.toSet())
            assertTrue(cards.all { it.rect.w == 224.0 && it.tickAt == TickAt.BY_NAME })
            assertEquals(1, cards.map { it.scale }.toSet().size)
            assertTrue(cards.first().scale in 0.5..0.8)
            cards.chunked(2).zipWithNext { a, b ->
                assertEquals(a[0].rect.y + a[0].rect.h + 8, b[0].rect.y, 0.0)
            }
            val bottom = frame.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
            assertTrue("$px px: ends at $bottom", bottom <= Dims.BOTTOM)
            assertEquals(Dims.SCREEN_H, frame.contentHeight)
        }
    }

    /**
     * Baseline and Header over the columns, centred, in the rider's colour; each card's short
     * name, the spoken one in full.
     */
    @Test
    fun theCupsColumnsAreNamedAndEachCardHasAShortName() {
        val line = ScreenFixtures.line(Lang("en"), "setup1__fresh")
        val ctx = HomeFieldChecks.measuredByLength(line.ctx())
        val frame = PresetsScreen.build(ctx)
        val heads = frame.elements.filterIsInstance<Text>().filter { it.id.id.startsWith("col") }
        assertEquals(listOf("Baseline", "Header"), heads.map { it.lines.single() })
        assertEquals(listOf(12.0, 244.0), heads.map { it.rect.x })
        assertTrue(heads.all { it.rect.w == 224.0 && it.align == TextAlign.CENTER && it.accent })
        val cards = frame.elements.filterIsInstance<FieldOptionCard>()
        assertEquals(
            listOf(
                "Classic", "Classic", "Second in colour", "Second in colour", "Second first",
                "Above the name",
            ),
            cards.map { it.caption.single() },
        )
        val spoken = frame.stops.single { it.id == StopId("p4") }.spoken.label
        assertTrue(spoken, spoken.startsWith("Baseline, second first"))
    }

    private fun frame(
        screen: ScreenId,
        style: StyleSettings,
    ): Pair<ScreenFrame<BuildCtx>, BuildCtx> {
        // Widths by length: the fixtures' widths predate the pages' newer words.
        val line = ScreenFixtures.line(Lang("en"), "${screen.id}__fresh")
        val stored = FakeEditor(line.ui.copy(style = style))
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(stored))
        return Screens.screen(line.route).build(ctx) to ctx
    }

    private fun next(screen: ScreenId, style: StyleSettings): Route? {
        val (frame, ctx) = frame(screen, style)
        return frame.stops.single { it.id == StopId("next") }.press(ctx)?.go as Route?
    }

    private fun dots(screen: ScreenId, style: StyleSettings): List<Int> {
        val dots = frame(screen, style).first.elements.filterIsInstance<Dots>().single()
        return listOf(dots.current, dots.count, dots.gone)
    }

    private companion object {
        val BASELINE = StyleSettings()
        val HEADER = Presets.apply(StyleSettings(), PresetIds.HEADER_RIGHT)
        val dotsId = ElementId("dots")
        val rect = RectPx(0.0, 0.0, 0.0, 0.0)
    }
}

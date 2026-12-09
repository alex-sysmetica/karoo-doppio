package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.PresetIds
import com.alex.karoo.doppio.app.shell.BoldTrial
import com.alex.karoo.doppio.app.shell.BoldTrials
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Segmented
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
        assertEquals(Route(ScreenId.SETUP_SIZE), next(ScreenId.SETUP1, BASELINE))
        assertEquals(Route(ScreenId.SETUP_SIZE), next(ScreenId.SETUP1, HEADER))
        assertEquals(Route(ScreenId.SETUP_FONT), next(ScreenId.SETUP_SIZE, BASELINE))
        assertEquals(Route(ScreenId.SETUP2), next(ScreenId.SETUP_FONT, BASELINE))
        assertEquals(Route(ScreenId.SETUP_ZONES), next(ScreenId.SETUP_FONT, HEADER))
        assertEquals(Route(ScreenId.SETUP_ZONES), next(ScreenId.SETUP2, BASELINE))
    }

    /**
     * Eight dots until the cup; from the cup on, nine for a Baseline style and eight for a
     * Header one. Where Long names is not counted, its place (the sixth) is [Dots.gone].
     */
    @Test
    fun theDotsCountLongNamesFromTheCupOnForBaselineOnly() {
        val eight = listOf(8, 5)
        assertEquals(listOf(0) + eight, dots(ScreenId.LANG, BASELINE))
        assertEquals(listOf(1) + eight, dots(ScreenId.TINT, BASELINE))
        assertEquals(listOf(1) + eight, dots(ScreenId.TINT, HEADER))
        assertEquals(listOf(2, 9, -1), dots(ScreenId.SETUP1, BASELINE))
        assertEquals(listOf(2) + eight, dots(ScreenId.SETUP1, HEADER))
        assertEquals(listOf(3, 9, -1), dots(ScreenId.SETUP_SIZE, BASELINE))
        assertEquals(listOf(4, 9, -1), dots(ScreenId.SETUP_FONT, BASELINE))
        assertEquals(listOf(4) + eight, dots(ScreenId.SETUP_FONT, HEADER))
        assertEquals(listOf(5, 9, -1), dots(ScreenId.SETUP2, BASELINE))
        assertEquals(listOf(6, 9, -1), dots(ScreenId.SETUP_ZONES, BASELINE))
        assertEquals(listOf(5) + eight, dots(ScreenId.SETUP_ZONES, HEADER))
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

    /**
     * Main size: Per field and Same for all, each with two fields, 12 px from the edges; the page
     * fits one screen; a pick moves the focus to Next; the trial strip writes the bold trial's
     * main weight and leaves the focus where it is.
     */
    @Test
    fun mainSizeOffersBothSizesAndATrialSwitch() {
        val kept = KeptBold()
        val (frame, ctx) = frame(ScreenId.SETUP_SIZE, BASELINE, kept)
        val cards = frame.elements.filterIsInstance<FieldOptionCard>()
        assertEquals(listOf("Per field", "Same for all"), cards.map { it.caption.single() })
        assertTrue(cards.all { it.fields.size == 2 && it.rect.x == 12.0 && it.rect.w == 456.0 })
        // A new rider starts at Per field, which comes first.
        assertEquals(listOf(true, false), cards.map { it.selected })
        val bottom = frame.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
        assertTrue("ends at $bottom", bottom <= Dims.BOTTOM)
        assertEquals(NEXT, frame.stops.single { it.id == StopId("ms-1") }.press(ctx)?.focus)
        assertEquals(null, frame.stops.single { it.id == StopId("bold-2") }.press(ctx))
        assertEquals(BoldTrial(main = 2), kept.now)
    }

    /**
     * The second value's page: the example pair, then Bold second value, Off to +3, which writes
     * the bold trial's second weight; with the second value in colour also Main name and icon,
     * the stored setting. The page fits one screen.
     */
    @Test
    fun theSecondValuesPageShowsItsBoldAndTheMainsTone() {
        val kept = KeptBold()
        val (frame, ctx) = frame(ScreenId.SETUP_FONT, BASELINE, kept)
        val strips = frame.elements.filterIsInstance<Segmented>()
        assertEquals(listOf("weightSecond"), strips.map { it.id.id })
        assertEquals(listOf("Off", "+1", "+2", "+3"), strips.single().options)
        assertEquals(null, frame.stops.single { it.id == StopId("weightSecond-2") }.press(ctx))
        assertEquals(BoldTrial(second = 2), kept.now)

        val coloured = BASELINE.copy(highlight = Highlight.SECONDARY)
        val (toned, _) = frame(ScreenId.SETUP_FONT, coloured)
        val both = toned.elements.filterIsInstance<Segmented>()
        assertEquals(listOf("weightSecond", "mainTone"), both.map { it.id.id })
        val bottom = toned.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
        assertTrue("ends at $bottom", bottom <= Dims.BOTTOM)
    }

    /**
     * Both bold picks stay with the rider through the setup (owner, 2026-12-09, KE-105): Main
     * size's and the second value's page's strips show the picks, every preview of the cup, Main
     * size and the second value's page paints both, and Back to the cup and a new cup keep them.
     * Home's Presets paints neither: the trial is the setup's.
     */
    @Test
    fun theBoldPicksStayThroughTheSetup() {
        val kept = KeptBold()
        val (size, sizeCtx) = frame(ScreenId.SETUP_SIZE, BASELINE, kept)
        size.stops.single { it.id == StopId("bold-2") }.press(sizeCtx)
        val (font, fontCtx) = frame(ScreenId.SETUP_FONT, BASELINE, kept)
        assertEquals(listOf(2, 0), font.pairWeights())
        font.stops.single { it.id == StopId("weightSecond-3") }.press(fontCtx)
        assertEquals(BoldTrial(main = 2, second = 3), kept.now)

        val again = frame(ScreenId.SETUP_FONT, BASELINE, kept).first
        assertEquals(listOf(2, 3), again.pairWeights())
        assertEquals(3, again.elements.filterIsInstance<Segmented>().single().selected)

        val back = frame(ScreenId.SETUP_SIZE, BASELINE, kept).first
        assertEquals(2, back.elements.filterIsInstance<Segmented>().single().selected)
        assertEquals(setOf(listOf(2, 3)), back.cardWeights())

        val (cup, cupCtx) = frame(ScreenId.SETUP1, BASELINE, kept)
        assertEquals(setOf(listOf(2, 3)), cup.cardWeights())
        cup.stops.single { it.id == StopId("p1") }.press(cupCtx)
        assertEquals(BoldTrial(main = 2, second = 3), kept.now)
        assertEquals(setOf(listOf(2, 3)), frame(ScreenId.SETUP1, HEADER, kept).first.cardWeights())

        val home = frame(ScreenId.PRESETS, BASELINE, kept).first
        assertEquals(setOf(listOf(0, 0)), home.cardWeights())
    }

    /** The setup's bold trial as the app keeps it: in memory, written by a press. */
    private class KeptBold : BoldTrials {
        var now = BoldTrial()

        override fun bold(f: (BoldTrial) -> BoldTrial) {
            now = f(now)
        }
    }

    /** The main and second weights of the example pair's fields, a's then b's, if alike. */
    private fun ScreenFrame<BuildCtx>.pairWeights(): List<Int> {
        val pair = elements.filterIsInstance<FieldPair>().single()
        assertEquals(pair.a.mainWeight, pair.b.mainWeight)
        assertEquals(pair.a.secondWeight, pair.b.secondWeight)
        return listOf(pair.a.mainWeight, pair.a.secondWeight)
    }

    /** The main and second weights of every card's fields. */
    private fun ScreenFrame<BuildCtx>.cardWeights(): Set<List<Int>> =
        elements.filterIsInstance<FieldOptionCard>()
            .flatMap { it.fields }
            .map { listOf(it.mainWeight, it.secondWeight) }
            .toSet()

    /** The frame of [screen] with the stored [style] and the bold trial [kept] holds now. */
    private fun frame(
        screen: ScreenId,
        style: StyleSettings,
        kept: KeptBold = KeptBold(),
    ): Pair<ScreenFrame<BuildCtx>, BuildCtx> {
        // Widths by length: the fixtures' widths predate the pages' newer words. Main size and
        // Font have no fixture line yet: they borrow the cup's.
        val fixture = if (screen in NEW_PAGES) ScreenId.SETUP1 else screen
        val line = ScreenFixtures.line(Lang("en"), "${fixture.id}__fresh")
        val stored = FakeEditor(line.ui.copy(style = style))
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(stored, route = Route(screen)))
            .keeping(kept)
        return Screens.screen(Route(screen)).build(ctx) to ctx
    }

    /** [this] context with the bold trial [kept] holds now, written through [kept]. */
    private fun BuildCtx.keeping(kept: KeptBold) = BuildCtx(
        ui = ui, route = route, view = view, t = t, valueNames = valueNames, names = names,
        measure = measure, fieldProbe = fieldProbe, catalogue = catalogue, env = env,
        root = root, editor = editor, texts = texts, debug = debug,
        bold = kept.now, boldTrial = kept,
    )

    private fun next(screen: ScreenId, style: StyleSettings): Route? {
        val (frame, ctx) = frame(screen, style)
        return frame.stops.single { it.id == StopId("next") }.press(ctx)?.go as Route?
    }

    private fun dots(screen: ScreenId, style: StyleSettings): List<Int> {
        val dots = frame(screen, style).first.elements.filterIsInstance<Dots>().single()
        return listOf(dots.current, dots.count, dots.gone)
    }

    private companion object {
        val NEW_PAGES = setOf(ScreenId.SETUP_SIZE, ScreenId.SETUP_FONT)
        val BASELINE = StyleSettings()
        val HEADER = Presets.apply(StyleSettings(), PresetIds.HEADER_RIGHT)
        val dotsId = ElementId("dots")
        val rect = RectPx(0.0, 0.0, 0.0, 0.0)
    }
}

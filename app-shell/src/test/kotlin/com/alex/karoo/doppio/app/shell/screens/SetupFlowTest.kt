package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.PresetIds
import com.alex.karoo.doppio.app.shell.BoldTrial
import com.alex.karoo.doppio.app.shell.BoldTrialKeeper
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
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
 * The setup's two branches since 2026-12-09 (KE-105): after Which cup is yours? a Baseline style
 * asks Main size, the second value's page and When a name runs long; a Header style only the
 * second value's page, which then holds both bold strips. The dots that count the Baseline pages
 * from the cup on; the cup's cards, 12 px from the edges, that never make the page scroll; and
 * the bold trial that stays through one run of the setup.
 */
class SetupFlowTest {
    @Test
    fun theCupComesAfterTheKitAndMainSizeAndLongNamesOnlyAfterABaselineCup() {
        assertEquals(Route(ScreenId.SETUP1), next(ScreenId.TINT, BASELINE))
        assertEquals(Route(ScreenId.SETUP_SIZE), next(ScreenId.SETUP1, BASELINE))
        assertEquals(Route(ScreenId.SETUP_FONT), next(ScreenId.SETUP1, HEADER))
        assertEquals(Route(ScreenId.SETUP_FONT), next(ScreenId.SETUP_SIZE, BASELINE))
        assertEquals(Route(ScreenId.SETUP2), next(ScreenId.SETUP_FONT, BASELINE))
        assertEquals(Route(ScreenId.SETUP_ZONES), next(ScreenId.SETUP_FONT, HEADER))
        assertEquals(Route(ScreenId.SETUP_ZONES), next(ScreenId.SETUP2, BASELINE))
    }

    /**
     * Seven dots until the cup; from the cup on, nine for a Baseline style and seven for a
     * Header one. Where the Baseline pages are not counted, their places (the fourth and the
     * sixth) are [Dots.gone].
     */
    @Test
    fun theDotsCountTheBaselinePagesFromTheCupOnForBaselineOnly() {
        val seven = listOf(7, 3, 5)
        val nine = listOf(9)
        assertEquals(listOf(0) + seven, dots(ScreenId.LANG, BASELINE))
        assertEquals(listOf(1) + seven, dots(ScreenId.TINT, BASELINE))
        assertEquals(listOf(1) + seven, dots(ScreenId.TINT, HEADER))
        assertEquals(listOf(2) + nine, dots(ScreenId.SETUP1, BASELINE))
        assertEquals(listOf(2) + seven, dots(ScreenId.SETUP1, HEADER))
        assertEquals(listOf(3) + nine, dots(ScreenId.SETUP_SIZE, BASELINE))
        assertEquals(listOf(4) + nine, dots(ScreenId.SETUP_FONT, BASELINE))
        assertEquals(listOf(3) + seven, dots(ScreenId.SETUP_FONT, HEADER))
        assertEquals(listOf(5) + nine, dots(ScreenId.SETUP2, BASELINE))
        assertEquals(listOf(6) + nine, dots(ScreenId.SETUP_ZONES, BASELINE))
        assertEquals(listOf(4) + seven, dots(ScreenId.SETUP_ZONES, HEADER))
    }

    @Test
    fun theDotsKnowTheirPlaceInTheFullRow() {
        val tint = Dots(dotsId, rect, count = 7, current = 1, gone = listOf(3, 5))
        assertEquals(9, tint.full)
        assertEquals(listOf(0, 1, 2, 4, 6, 7, 8), (0 until 7).map(tint::place))
        val one = Dots(dotsId, rect, count = 6, current = 1, gone = listOf(3))
        assertEquals(listOf(0, 1, 2, 4, 5, 6), (0 until 6).map(one::place))
        val cup = Dots(dotsId, rect, count = 9, current = 2)
        assertEquals(9, cup.full)
        assertEquals((0 until 9).toList(), (0 until 9).map(cup::place))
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
     * Every cup card draws the setup's example, SPEED 27.8 over 21.5, the same field Main size's
     * Per field card and the second value's page start with; Home's Presets keeps its own.
     */
    @Test
    fun theCupsCardsDrawTheSetupsSpeed() {
        val cup = frame(ScreenId.SETUP1, BASELINE).first.elements
            .filterIsInstance<FieldOptionCard>().map { it.fields.single().content }
        val size = frame(ScreenId.SETUP_SIZE, BASELINE).first.elements
            .filterIsInstance<FieldOptionCard>().first().fields.first().content
        val font = frame(ScreenId.SETUP_FONT, BASELINE).first.elements
            .filterIsInstance<FieldPair>().single().a.content
        val speed = (size as FieldContent.Values)
        assertEquals("27.8", (speed.main as MainText.Text).text)
        assertEquals("21.5", (speed.second as Second.Text).text)
        assertEquals(List(6) { size }, cup)
        assertEquals(size, font)
        val (home, _) = frame(ScreenId.PRESETS, BASELINE)
        assertTrue(home.cardMains().toString(), "27.8" !in home.cardMains())
    }

    /**
     * Main size: Per field and Same for all, each with two fields, 12 px from the edges; the page
     * fits one screen; a pick moves the focus to Next; the trial strip writes the bold trial's
     * main weight and leaves the focus where it is.
     */
    @Test
    fun mainSizeOffersBothSizesAndATrialSwitch() {
        val kept = BoldTrialKeeper()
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
        val kept = BoldTrialKeeper()
        val (frame, ctx) = frame(ScreenId.SETUP_FONT, BASELINE, kept)
        val strips = frame.elements.filterIsInstance<Segmented>()
        assertEquals(listOf("weightSecond"), strips.map { it.id.id })
        assertEquals(listOf("Off", "+1", "+2", "+3"), strips.single().options)
        // It starts on its strip's pick, not on Skip setup.
        assertEquals(StopId("weightSecond-0"), frame.start)
        assertEquals(null, frame.stops.single { it.id == StopId("weightSecond-2") }.press(ctx))
        assertEquals(BoldTrial(second = 2), kept.now)

        val coloured = BASELINE.copy(highlight = Highlight.SECONDARY)
        val (toned, _) = frame(ScreenId.SETUP_FONT, coloured)
        val both = toned.elements.filterIsInstance<Segmented>()
        assertEquals(listOf("weightSecond", "mainTone"), both.map { it.id.id })
        // Muted first, and a new rider's (owner, 2026-12-09, KE-105).
        assertEquals(listOf("Muted", "Default"), both[1].options)
        assertEquals(0, both[1].selected)
        val bottom = toned.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
        assertTrue("ends at $bottom", bottom <= Dims.BOTTOM)
    }

    /**
     * For a Header style the page is The values: Bold main value above Bold second value, and
     * Main name and icon under them with the second value in colour. Three strips still end
     * above the pills.
     */
    @Test
    fun headersPageHoldsBothBoldStrips() {
        val kept = BoldTrialKeeper()
        val (frame, ctx) = frame(ScreenId.SETUP_FONT, HEADER, kept)
        assertEquals("The values", frame.elements.filterIsInstance<Text>().first().lines.single())
        val strips = frame.elements.filterIsInstance<Segmented>()
        assertEquals(listOf("weightMain", "weightSecond"), strips.map { it.id.id })
        assertEquals(StopId("weightMain-0"), frame.start)
        frame.stops.single { it.id == StopId("weightMain-1") }.press(ctx)
        assertEquals(BoldTrial(main = 1), kept.now)

        val coloured = Presets.apply(StyleSettings(), PresetIds.HEADER_SECOND_COLOUR)
        val (toned, _) = frame(ScreenId.SETUP_FONT, coloured)
        val three = toned.elements.filterIsInstance<Segmented>()
        assertEquals(listOf("weightMain", "weightSecond", "mainTone"), three.map { it.id.id })
        val bottom = toned.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
        assertTrue(
            "ends at $bottom: " + toned.elements.filter { !it.fixed }
                .joinToString { "${it.id.id}@${it.rect.y}+${it.rect.h}" },
            bottom <= Dims.BOTTOM,
        )
    }

    /**
     * Both bold picks stay with the rider through one run of the setup (owner, 2026-12-09,
     * KE-105): the strips show the picks, every preview of the cup, Main size and the second
     * value's page paints both, and Back to the cup and a new cup keep them, also on Header's
     * page. Home's Presets paints neither. The setup's end sets them back to Off.
     */
    @Test
    fun theBoldPicksStayThroughTheSetup() {
        val kept = BoldTrialKeeper()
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

        // Back to the cup: a Header cup now. The picks stay, on its cards and on Header's page.
        val (cup, cupCtx) = frame(ScreenId.SETUP1, BASELINE, kept)
        assertEquals(setOf(listOf(2, 3)), cup.cardWeights())
        cup.stops.single { it.id == StopId("p1") }.press(cupCtx)
        val picked = (cupCtx.editor as FakeEditor).ui.style
        assertEquals(Layout.HEADER, picked.layout)
        assertEquals(setOf(listOf(2, 3)), frame(ScreenId.SETUP1, picked, kept).first.cardWeights())
        val header = frame(ScreenId.SETUP_FONT, picked, kept).first
        assertEquals(listOf(2, 3), header.pairWeights())
        val strips = header.elements.filterIsInstance<Segmented>()
        assertEquals(listOf(2, 3), strips.map { it.selected })

        val home = frame(ScreenId.PRESETS, BASELINE, kept).first
        assertEquals(setOf(listOf(0, 0)), home.cardWeights())

        // Skip setup ends the run: the next one starts at Off.
        val (end, endCtx) = frame(ScreenId.SETUP_FONT, picked, kept)
        end.stops.single { it.id == StopId("skip") }.press(endCtx)
        assertEquals(BoldTrial(), kept.now)
        assertTrue((endCtx.editor as FakeEditor).ui.state.introDone)
    }

    /**
     * The bold trial is Off at both ends of a run of the setup: All set's Home pill sets it back,
     * and so does the way in from the introduction, after a run left with ◀.
     */
    @Test
    fun aRunOfTheSetupStartsAndEndsAtOff() {
        val kept = BoldTrialKeeper(BoldTrial(main = 3, second = 2))
        val (done, doneCtx) = frame(ScreenId.DONE, BASELINE, kept)
        done.stops.single { it.id == StopId("next") }.press(doneCtx)
        assertEquals(BoldTrial(), kept.now)
        assertTrue((doneCtx.editor as FakeEditor).ui.state.introDone)

        for (way in listOf("next", "skip")) {
            kept.bold { BoldTrial(main = 2, second = 1) }
            val (intro, introCtx) = frame(ScreenId.INTRO4, BASELINE, kept)
            val go = intro.stops.single { it.id == StopId(way) }.press(introCtx)?.go
            assertEquals(way, Route(ScreenId.LANG), go)
            assertEquals(way, BoldTrial(), kept.now)
        }
    }

    /** The main value's text of each card's field. */
    private fun ScreenFrame<BuildCtx>.cardMains(): List<String> =
        elements.filterIsInstance<FieldOptionCard>().map { it.fields.single().main() }

    /** The main value's text of [this] shot. */
    private fun FieldShot.main(): String =
        ((content as FieldContent.Values).main as MainText.Text).text

    /**
     * Zones and Icons build their strip as the bold strips (owner, 2026-12-09, KE-105): the box
     * 12 px from the screen's edges, its name 12 px in from the box; their switches show no
     * On / Off word; and the page ends above the pills.
     */
    @Test
    fun zonesAndIconsStripsStand12PxFromTheEdgesAndTheirSwitchesHaveNoWord() {
        for ((screen, key) in listOf(ScreenId.SETUP_ZONES to "zc", ScreenId.SETUP_ICONS to "mp")) {
            val (frame, _) = frame(screen, BASELINE)
            val strip = frame.elements.single { it.id == ElementId("seg-$key") }
            assertEquals("$screen", RectPx(12.0, strip.rect.y, 456.0, strip.rect.h), strip.rect)
            val name = frame.elements.single { it.id == ElementId("l-$key") }
            assertEquals("$screen", 24.0, name.rect.x, 0.0)
            assertEquals("$screen", strip.rect.y - 6, name.rect.y + name.rect.h, 0.0)
            val switches = frame.elements.filterIsInstance<Row>()
                .filter { it.kind == RowKind.SWITCH }
            assertTrue("$screen", switches.isNotEmpty())
            assertTrue("$screen", switches.all { it.toggleWord.isNullOrEmpty() })
        }
        for (screen in listOf(ScreenId.SETUP_ZONES, ScreenId.SETUP_ICONS)) {
            val (frame, _) = frame(screen, BASELINE)
            val bottom = frame.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
            assertTrue("$screen ends at $bottom", bottom <= Dims.BOTTOM)
        }
        // Icons says what moves in two lines of one line each (owner, 2026-12-09, KE-105).
        val (icons, _) = frame(ScreenId.SETUP_ICONS, BASELINE)
        val lines = listOf("desc", "desc2").map { id ->
            icons.elements.filterIsInstance<Text>().single { it.id == ElementId(id) }.lines
        }
        assertEquals(
            listOf(listOf("You can move single marks."), listOf("Icons with two marks stay put.")),
            lines,
        )
        // The icons' panel as wide as Icon marks, 12 px from the edges, with a border.
        val panel = icons.elements.filterIsInstance<Panel>().single { it.id == ElementId("pv") }
        assertEquals(RectPx(12.0, panel.rect.y, 456.0, 196.0), panel.rect)
        assertTrue(panel.border)
    }

    /**
     * Bold main value and Bold second value in the style of the example pair's fields, a's then
     * b's, if alike.
     */
    private fun ScreenFrame<BuildCtx>.pairWeights(): List<Int> {
        val pair = elements.filterIsInstance<FieldPair>().single()
        assertEquals(pair.a.style.mainBold, pair.b.style.mainBold)
        assertEquals(pair.a.style.secondBold, pair.b.style.secondBold)
        return listOf(pair.a.style.mainBold, pair.a.style.secondBold)
    }

    /** Bold main value and Bold second value in the style of every card's fields. */
    private fun ScreenFrame<BuildCtx>.cardWeights(): Set<List<Int>> =
        elements.filterIsInstance<FieldOptionCard>()
            .flatMap { it.fields }
            .map { listOf(it.style.mainBold, it.style.secondBold) }
            .toSet()

    /** The frame of [screen] with the stored [style] and the bold trial [kept] holds now. */
    private fun frame(
        screen: ScreenId,
        style: StyleSettings,
        kept: BoldTrialKeeper = BoldTrialKeeper(),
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

    /**
     * [this] context with the bold trial [kept] holds now, written through [kept], and the names
     * under the icons shortened by length ([ShortByLength]).
     */
    private fun BuildCtx.keeping(kept: BoldTrialKeeper) = BuildCtx(
        ui = ui, route = route, view = view, t = t, valueNames = valueNames, names = names,
        measure = measure, fieldProbe = ShortByLength(fieldProbe), catalogue = catalogue,
        env = env, root = root, editor = editor, texts = texts, debug = debug,
        bold = kept.now, boldTrials = kept,
    )

    /**
     * [inner], but a name's short form by length, [PX] a character: the first of the full name
     * and its short forms that fits, else the last. The fixtures' probe answers hold only the
     * widths the design asked, not the icons page's own (KE-105).
     */
    private class ShortByLength(private val inner: FieldProbe) : FieldProbe by inner {
        override fun shortOf(name: FieldName, sizePx: Double, maxW: Double): String {
            val forms = listOf(name.full) + name.shorts
            return forms.firstOrNull { it.length * PX <= maxW } ?: forms.last()
        }

        private companion object {
            const val PX = 8.0
        }
    }

    private fun next(screen: ScreenId, style: StyleSettings): Route? {
        val (frame, ctx) = frame(screen, style)
        return frame.stops.single { it.id == StopId("next") }.press(ctx)?.go as Route?
    }

    private fun dots(screen: ScreenId, style: StyleSettings): List<Int> {
        val dots = frame(screen, style).first.elements.filterIsInstance<Dots>().single()
        return listOf(dots.current, dots.count) + dots.gone
    }

    private companion object {
        val NEW_PAGES = setOf(ScreenId.SETUP_SIZE, ScreenId.SETUP_FONT)
        val BASELINE = StyleSettings()
        val HEADER = Presets.apply(StyleSettings(), PresetIds.HEADER_RIGHT)
        val dotsId = ElementId("dots")
        val rect = RectPx(0.0, 0.0, 0.0, 0.0)
    }
}

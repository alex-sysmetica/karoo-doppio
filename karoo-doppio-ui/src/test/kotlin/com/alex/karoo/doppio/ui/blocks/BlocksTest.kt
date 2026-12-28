package com.alex.karoo.doppio.ui.blocks

import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.Announcement
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.TestUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each generic block on hand-made input, sized as the kit's blocks are. */
class BlocksTest {
    private val ui = TestUi()

    private fun stop(id: String, pill: PillWord? = PillWord.SELECT) =
        Stop<Unit>(StopId(id), ElementId(id), pill = pill, spoken = Speak.button(id)) { null }

    private fun row(
        id: String,
        kind: RowKind = RowKind.NAV,
        on: Boolean? = null,
        enabled: Boolean = true,
    ) = Row(
        ElementId(id), Column.rect(103.0, x = 0.0, w = 480.0), kind = kind, icon = null,
        swatch = null, title = listOf(id), sub = emptyList(), on = on, toggleWord = null,
        count = null, open = null, enabled = enabled,
    )

    private fun text(id: String, h: Double, style: TextStyle = TextStyle.BODY) =
        Text(ElementId(id), Column.rect(h), style = style, lines = listOf(id))

    @Test
    fun menuPageHasABarABackPillAndTheBody() {
        val frame = menuPage<Unit>(ui, "STYLE", top = 76) {
            add(row("rPre"), 24)
            stop(stop("rPre", PillWord.OPEN))
        }
        val bar = frame.elements.first { it.id.id == "bar" } as TitleBar
        assertEquals("STYLE", bar.text)
        assertEquals(Spoken("spoken:Style", null, SpokenRole.HEADING), bar.spoken)
        assertTrue(frame.elements.any { it.id.id == "back" })
        assertEquals(76.0, frame.elements.first { it.id.id == "rPre" }.rect.y, 0.0)
        assertTrue(frame.hasBar)
        assertEquals(StopId("rPre"), frame.start)
        assertNull(frame.onBack)
        val bare = menuPage<Unit>(ui, "X", 76, back = false) {}
        assertFalse(bare.elements.any { it.id.id == "back" })
    }

    @Test
    fun textPageHasNoStopsAndStartsAt76() {
        val frame = textPage<Unit>(ui, "LICENCES") {
            add(text("p", 300.0))
        }
        assertEquals(76.0, frame.elements.first { it.id.id == "p" }.rect.y, 0.0)
        assertTrue(frame.stops.isEmpty())
        assertNull(frame.start)
        assertEquals(800, frame.contentHeight)
    }

    @Test
    fun introPageAddsTheScaffoldAndPutsNextLast() {
        val press: (Unit) -> Outcome? = { Outcome(focus = StopId("x")) }
        val frame = introPage(
            TestUi(buttonText = true),
            dots = PageDots(7, 1, "Setup"),
            skip = IntroSkip("Skip setup", PillWord.HOME, "Skip setup, keep the defaults", press),
            next = NextPill("Next", MarkIds.NEXT, tone = PillTone.ACCENT, press = press),
            version = "1.0.0",
            start = null,
        ) {
            add(text("h", 40.0, TextStyle.H2))
            stop(stop("c0"))
        }
        val byId = frame.elements.associateBy { it.id.id }
        assertEquals(72.0, byId.getValue("h").rect.y, 0.0)
        val dots = byId.getValue("dots") as Dots
        // Centred on the Skip pill's row (KE-93): 10 + (52 - 30) / 2.
        assertEquals(RectPx(24.0, 21.0, 170.0, 30.0), dots.rect)
        assertTrue("the dots stay at the top (KE-205)", dots.fixed)
        assertEquals(Spoken("Setup, page 2 of 7", null, SpokenRole.TEXT), dots.spoken)
        // The Skip pill's room: the pill is drawn at its right, 150 wide or as its word needs.
        assertEquals(RectPx(278.0, 10.0, 190.0, 52.0), (byId.getValue("skip") as SkipPill).rect)
        val ver = byId.getValue("appver") as VersionLabel
        assertEquals(RectPx(140.0, 752.0, 200.0, 24.0), ver.rect)
        assertEquals("Version 1.0.0", ver.spoken?.label)
        val next = byId.getValue("next") as Pill
        assertEquals(RectPx(380.0, 683.0, 100.0, 100.0), next.rect)
        assertTrue(next.isStatic && next.showWord && next.fixed)
        assertEquals("Next", next.word)
        assertEquals(PillTone.ACCENT, next.tone)
        assertTrue(byId.getValue("back") is Pill)
        assertEquals(listOf("skip", "c0", "next"), frame.stops.map { it.id.id })
        val skip = frame.stops.first()
        assertEquals(PillWord.HOME, skip.pill)
        assertEquals("Skip setup, keep the defaults", skip.spoken.label)
        val nextStop = frame.stops.last()
        assertTrue(nextStop.isNext)
        assertNull(nextStop.pill)
        assertEquals(Spoken("Next", null, SpokenRole.BUTTON), nextStop.spoken)
        assertEquals(StopId("skip"), frame.start)
        assertNull(frame.onBack)
    }

    @Test
    fun skipIsPressedOverTheTopBandAndKeepsItsLook() {
        val frame = introPage<Unit>(
            ui,
            dots = PageDots(7, 1, "Setup"),
            skip = IntroSkip("Skip setup", PillWord.HOME, "Skip setup, keep the defaults") { null },
            next = NextPill("Next", MarkIds.NEXT) { null },
            version = "1.0.0",
            start = null,
        ) {
            add(text("h", 40.0, TextStyle.H2))
        }
        val byId = frame.elements.associateBy { it.id.id }
        val skip = byId.getValue("skip") as SkipPill
        val touch = checkNotNull(skip.touch)
        assertEquals("the pill's room", RectPx(278.0, 10.0, 190.0, 52.0), skip.rect)
        assertEquals(RectPx(278.0, 0.0, 202.0, 72.0), touch)
        val pill = skip.rect
        assertTrue(
            "the tap area holds the pill",
            touch.x <= pill.x && touch.y <= pill.y &&
                touch.x + touch.w >= pill.x + pill.w && touch.y + touch.h >= pill.y + pill.h,
        )
        assertEquals("from the screen's top", 0.0, touch.y, 0.0)
        assertEquals("to the screen's right edge", 480.0, touch.x + touch.w, 0.0)
        val heading = byId.getValue("h").rect
        assertEquals("down to the heading, never into the body", heading.y, touch.y + touch.h, 0.0)
        val dots = byId.getValue("dots").rect
        assertTrue("clear of the dots", dots.x + dots.w < touch.x)

        val moved = skip.at(pill.copy(x = 300.0, y = 20.0)) as SkipPill
        assertEquals("it moves with the pill", RectPx(300.0, 10.0, 202.0, 72.0), moved.touch)
    }

    @Test
    fun introPageWithoutBackDotsOrSkip() {
        val frame = introPage<Unit>(ui, null, null, NextPill("Go", MarkIds.NEXT) { null }, "1.0.0",
            start = StopId("next"), back = false) {}
        assertEquals(setOf("appver", "next"), frame.elements.map { it.id.id }.toSet())
        assertFalse((frame.elements.first { it.id.id == "next" } as Pill).showWord)
        assertEquals(StopId("next"), frame.start)
    }

    /** A first-run page that fits: the version stays between the pills, fixed. */
    @Test
    fun theVersionStaysBetweenThePillsWhileThePageFits() {
        val frame = introPage<Unit>(ui, null, null, NextPill("Go", MarkIds.NEXT) { null }, "1.0.0",
            start = null) {
            add(text("h", 591.0, TextStyle.H2))
        }
        val ver = frame.elements.first { it.id.id == "appver" }
        assertEquals(RectPx(140.0, 752.0, 200.0, 24.0), ver.rect)
        assertTrue(ver.fixed)
        assertFalse(frame.blursEdges)
        assertNull(frame.topInset)
        assertEquals(800, frame.contentHeight)
    }

    /**
     * A first-run page that scrolls: the dots and the version stay where they are, and the page
     * goes under a blur at both ends (KE-205). A focused element is never in a blur: the page
     * scrolls it 16 px clear of the top inset, where the head ends, and over the foot.
     */
    @Test
    fun theDotsAndTheVersionStayAndTheEdgesBlurOnAPageThatScrolls() {
        val frame = introPage<Unit>(
            ui, PageDots(7, 1, "Setup"), null, NextPill("Go", MarkIds.NEXT) { null }, "1.0.0",
            start = null,
        ) {
            add(text("h", 700.0, TextStyle.H2))
        }
        val ver = frame.elements.first { it.id.id == "appver" }
        assertEquals(RectPx(140.0, 752.0, 200.0, 24.0), ver.rect)
        assertTrue(ver.fixed)
        assertTrue(frame.elements.first { it is Dots }.fixed)
        assertTrue(frame.blursEdges)
        assertEquals(Dims.HEAD_H, checkNotNull(frame.topInset) + EngineDims.FOCUS_MARGIN)
        assertEquals(772 + 136, frame.contentHeight)
        assertEquals(Dims.BOTTOM, Dims.FOOT_Y)
        assertEquals(800, Dims.FOOT_Y + Dims.FOOT_H)
    }

    /** A body text that grows past 664 makes the page scroll, and its edges blur. */
    @Test
    fun aBodyTextThatGrowsDecidesWhetherTheEdgesBlur() {
        fun page(lines: List<String>) = introPage<Unit>(
            ui, null, null, NextPill("Go", MarkIds.NEXT) { null }, "1.0.0", start = null,
        ) {
            put(Text(ElementId("p"), RectPx(24.0, 574.0, 432.0, 66.0), style = TextStyle.BODY,
                lines = lines))
        }
        val grown = page(listOf("a", "b", "c"))
        assertEquals(100.0, grown.elements.first { it.id.id == "p" }.rect.h, 0.0)
        assertTrue(grown.blursEdges)
        assertFalse(page(listOf("a")).blursEdges)
    }

    /**
     * A body text and a step take the room of their lines when the frame is made: 3 lines of
     * body text 100 (3 × 33.12), what starts below them moves down as much, an inner element with
     * its panel and an option's lead with its option. Other text, a fixed body text (whose lines
     * need more than its box) and what is above stay. The inner element and the lead are made in
     * their container as made, at y 0, and the column moves them with it (KE-69).
     */
    @Test
    fun bodyTextGrowsWithItsLinesAndMovesWhatIsBelow() {
        val col = Column<Unit>(ui, 100)
        col.add(text("above", 20.0, TextStyle.LABEL))
        col.add(Text(ElementId("p"), Column.rect(64.0), style = TextStyle.BODY,
            lines = listOf("a", "b", "c")))
        col.add(Text(ElementId("small"), Column.rect(20.0), style = TextStyle.LABEL,
            lines = listOf("a", "b", "c")))
        val inner = text("inner", 10.0, TextStyle.LABEL).at(RectPx(30.0, 20.0, 10.0, 10.0))
        val added = col.add(Panel(ElementId("panel"), Column.rect(50.0), inner = inner)) as Panel
        assertEquals(RectPx(30.0, 224.0, 10.0, 10.0), added.inner!!.rect)
        val lead = text("lead", 29.0, TextStyle.LABEL).at(RectPx(44.0, 29.5, 29.0, 29.0))
        col.add(option("option", 88.0).copy(lead = lead))
        col.put(Text(ElementId("pill"), RectPx(0.0, 683.0, 100.0, 20.0), fixed = true,
            style = TextStyle.BODY, lines = listOf("a", "b", "c")))
        val y = col.y
        val byId = col.frame().elements.associateBy { it.id.id }
        assertEquals(RectPx(24.0, 100.0, 432.0, 20.0), byId.getValue("above").rect)
        assertEquals(RectPx(24.0, 120.0, 432.0, 100.0), byId.getValue("p").rect)
        assertEquals(RectPx(24.0, 220.0, 432.0, 20.0), byId.getValue("small").rect)
        val panel = byId.getValue("panel") as Panel
        assertEquals(240.0, panel.rect.y, 0.0)
        assertEquals(RectPx(30.0, 260.0, 10.0, 10.0), panel.inner!!.rect)
        val option = byId.getValue("option") as Option
        assertEquals(RectPx(24.0, 290.0, 432.0, 88.0), option.rect)
        assertEquals(RectPx(44.0, 319.5, 29.0, 29.0), option.lead!!.rect)
        assertEquals(RectPx(0.0, 683.0, 100.0, 20.0), byId.getValue("pill").rect)
        assertEquals(y + 36, col.y, 0.0)
        // Made again, nothing moves.
        assertEquals(col.frame().elements, col.frame().elements)
    }

    /**
     * A small text grows as body text does, at its own pitch: 2 lines of 23 × 1.38 to 64 (a box
     * of 26, the design's for one line of the old size), and what is below moves 38. A text at a
     * size of its own takes that size's pitch: one line of 18 × 1.38 keeps its 30 px box.
     */
    @Test
    fun smallTextGrowsWithItsLinesAtItsOwnPitch() {
        val col = Column<Unit>(ui, 114)
        col.put(Text(ElementId("ver"), RectPx(330.0, 60.0, 126.0, 30.0), style = TextStyle.SMALL,
            lines = listOf("Version 1.0.0"), sizePx = 18.0))
        col.add(Text(ElementId("desc"), Column.rect(26.0), style = TextStyle.SMALL,
            lines = listOf("a", "b")), 14)
        col.add(text("list", 88.0, TextStyle.LABEL))
        val byId = col.frame().elements.associateBy { it.id.id }
        assertEquals(30.0, byId.getValue("ver").rect.h, 0.0)
        assertEquals(RectPx(24.0, 114.0, 432.0, 64.0), byId.getValue("desc").rect)
        assertEquals(192.0, byId.getValue("list").rect.y, 0.0)
        assertEquals(280.0, col.y, 0.0)
    }

    /**
     * Two body texts side by side, at one top: each grows by its own lines (2 to 67, 3 to 100),
     * and what is below them moves once, by the larger growth (50), not by the sum of both.
     */
    @Test
    fun bodyTextsSideBySideMoveWhatIsBelowByTheLargerGrowth() {
        val col = Column<Unit>(ui, 100)
        col.put(Text(ElementId("left"), RectPx(24.0, 100.0, 200.0, 50.0), style = TextStyle.BODY,
            lines = listOf("a", "b")))
        col.put(Text(ElementId("right"), RectPx(256.0, 100.0, 200.0, 50.0), style = TextStyle.BODY,
            lines = listOf("a", "b", "c")))
        col.y = 150.0
        col.add(text("under", 20.0, TextStyle.LABEL))
        val byId = col.frame().elements.associateBy { it.id.id }
        assertEquals(RectPx(24.0, 100.0, 200.0, 67.0), byId.getValue("left").rect)
        assertEquals(RectPx(256.0, 100.0, 200.0, 100.0), byId.getValue("right").rect)
        assertEquals(200.0, byId.getValue("under").rect.y, 0.0)
        assertEquals(220.0, col.y, 0.0)
    }

    /** A switch row gets its word and its pill; a greyed row and a plain band are no stops. */
    @Test
    fun rowListLaysOutRowsBandsAndSwitches() {
        val col = Column<Unit>(ui, 76)
        val band = Row(
            ElementId("hAcc"), Column.rect(64.0, x = 0.0, w = 480.0), kind = RowKind.SECTION,
            icon = null, swatch = null, title = listOf("ACCESSIBILITY"), sub = emptyList(),
            on = null, toggleWord = null, count = null, open = null,
            spoken = Speak.heading("Accessibility"),
        )
        rowList(
            col,
            listOf(
                PickerItem(row("rLang"), stop("rLang", PillWord.OPEN)),
                PickerItem(row("sUpd", RowKind.SWITCH, on = true), stop("sUpd", null)),
                PickerItem(band, null),
                PickerItem(row("sTabs", RowKind.SWITCH, on = false), stop("sTabs", null)),
                PickerItem(row("rTap", RowKind.SWITCH, on = false, enabled = false), stop("rTap")),
            ),
            gap = 0,
        )
        assertEquals(listOf(76.0, 179.0, 282.0, 346.0, 449.0), col.elements.map { it.rect.y })
        assertEquals(552.0, col.y, 0.0)
        assertEquals(listOf("rLang", "sUpd", "sTabs"), col.stops.map { it.id.id })
        val pills = col.stops.map { it.pill }
        assertEquals(listOf(PillWord.OPEN, PillWord.TURN_OFF, PillWord.TURN_ON), pills)
        assertEquals("On", (col.elements[1] as Row).toggleWord)
        assertEquals("Off", (col.elements[3] as Row).toggleWord)
    }

    @Test
    fun optionListPlacesOptionsTheGapApart() {
        val col = Column<Unit>(ui, 154)
        optionList(
            col,
            (0..4).map { i ->
                PickerItem(option("L$i", 88.0), stop("L$i"))
            },
            gap = 8,
        )
        assertEquals((0..4).map { 154.0 + 96 * it }, col.elements.map { it.rect.y })
        assertEquals(154.0 + 5 * 96, col.y, 0.0)
        assertEquals(5, col.stops.size)
    }

    /** An option that grows with its lines moves the ones under it down. */
    @Test
    fun aTallerOptionMovesTheNextDown() {
        val col = Column<Unit>(ui, 290)
        optionList(
            col,
            listOf(
                PickerItem(option("n0", 154.0), stop("n0")),
                PickerItem(option("n1", 118.0), stop("n1")),
            ),
            gap = 12,
        )
        assertEquals(listOf(290.0, 456.0), col.elements.map { it.rect.y })
        assertEquals(listOf(154.0, 118.0), col.elements.map { it.rect.h })
        assertEquals(586.0, col.y, 0.0)
    }

    @Test
    fun swatchTilesFourToARow() {
        val col = Column<Unit>(ui, 292)
        swatchTiles(
            col,
            (0..11).map { i ->
                val tile = Swatch(
                    ElementId("c$i"), RectPx(0.0, 0.0, 100.0, 116.0), colour = ColourRef("c$i"),
                    name = "c$i", selected = false,
                )
                PickerItem(tile, stop("c$i"))
            },
            perRow = 4, pitchX = 108, pitchY = 124,
        )
        assertEquals(RectPx(24.0, 292.0, 100.0, 116.0), col.elements[0].rect)
        assertEquals(RectPx(132.0, 292.0, 100.0, 116.0), col.elements[1].rect)
        assertEquals(RectPx(348.0, 540.0, 100.0, 116.0), col.elements[11].rect)
        assertEquals(292.0 + 3 * 124, col.y, 0.0)
    }

    @Test
    fun swatchTilesStartWhereTheyAreAsked() {
        val col = Column<Unit>(ui, 300)
        swatchTiles(
            col,
            (0..3).map { i ->
                val tile = Swatch(
                    ElementId("c$i"), RectPx(0.0, 0.0, 108.0, 110.0), colour = ColourRef("c$i"),
                    name = "c$i", selected = false,
                )
                PickerItem(tile, stop("c$i"))
            },
            perRow = 4, pitchX = 116, pitchY = 114, x = 12,
        )
        assertEquals(RectPx(12.0, 300.0, 108.0, 110.0), col.elements[0].rect)
        assertEquals(RectPx(360.0, 300.0, 108.0, 110.0), col.elements[3].rect)
    }

    @Test
    fun numberedStepsByTheirHeightAndGapAndNoStops() {
        val col = Column<Unit>(ui, 326)
        val steps = (1..3).map {
            Step(ElementId("s$it"), Column.rect(76.0), n = it, picture = null, lines = listOf("x"))
        }
        numberedSteps(col, steps, 12)
        assertEquals(listOf(326.0, 414.0, 502.0), col.elements.map { it.rect.y })
        assertTrue(col.stops.isEmpty())
        assertEquals(326.0 + 3 * 88, col.y, 0.0)
    }

    /** A step of three lines grows to 94 (3 × 31.2) as the frame is made; the next moves down. */
    @Test
    fun aStepOfThreeLinesGrowsAndMovesTheNextDown() {
        val col = Column<Unit>(ui, 326)
        val steps = listOf(3, 1).mapIndexed { i, n ->
            val lines = List(n) { "x" }
            Step(ElementId("s$i"), Column.rect(76.0), n = i, picture = null, lines = lines)
        }
        numberedSteps(col, steps, 12)
        val frame = col.frame()
        assertEquals(RectPx(24.0, 326.0, 432.0, 94.0), frame.elements[0].rect)
        assertEquals(RectPx(24.0, 432.0, 432.0, 76.0), frame.elements[1].rect)
    }

    private data class Said(val text: String) : Announcement

    private val sections = listOf("speed", "power", "hr")
        .map { PickerSection(it, it.replaceFirstChar(Char::uppercase), null, "2 items") }

    private fun option(id: String, h: Double) = Option(
        ElementId(id), Column.rect(h), variant = OptionVariant.VALUE, title = listOf(id),
        sub = emptyList(),
        lead = null, flag = null, sample = emptyList(), selected = false, enabled = true,
    )

    private fun item(id: String) = PickerItem(option(id, 84.0), stop(id))

    private fun picker(view: ViewState, lead: PickerItem<Unit>? = null) = chipPicker(
        ui, "MAIN VALUE", view, sections, lead, leadGap = 16,
        items = { s -> (0..1).map { item("v-${sections.indexOf(s)}-$it") } }, itemGap = 8,
        tagged = { filter, other ->
            PickerBand("1 item", listOf(item("v-2-0")))
                .takeIf { other.id == "hr" && filter.id == "speed" }
        },
        closing = text("note", 60.0, TextStyle.SMALL),
        start = listOf(StopId("none"), StopId("v-1-1")),
        announce = { s -> Said(s?.id ?: "all") },
        announceFold = { s, open -> Said("${s.id} $open") },
    )

    @Test
    fun chipPickerWithoutAFilter() {
        val frame = picker(ViewState(), lead = item("none"))
        val byId = frame.elements.associateBy { it.id.id }
        assertTrue(byId.getValue("chips") is ChipBand)
        assertEquals(RectPx(0.0, 56.0, 480.0, 94.0), byId.getValue("chips").rect)
        assertEquals(listOf(30.0, 115.0, 200.0), (0..2).map { byId.getValue("c$it").rect.x })
        assertFalse(byId.containsKey("cx"))
        assertEquals(166.0, byId.getValue("none").rect.y, 0.0)
        val h0 = byId.getValue("h0") as Row
        assertEquals(166.0 + 84 + 16, h0.rect.y, 0.0)
        assertEquals(listOf("SPEED"), h0.title)
        assertEquals(true, h0.open)
        assertEquals(h0.rect.y + 64 + 12, byId.getValue("v-0-0").rect.y, 0.0)
        assertEquals(byId.getValue("v-0-1").rect.y + 84 + 8 + 4, byId.getValue("h1").rect.y, 0.0)
        assertTrue(byId.containsKey("note"))
        assertTrue(byId.containsKey("v-2-0"))
        assertEquals(150, frame.topInset)
        assertTrue(frame.centreStart)
        assertEquals(StopId("none"), frame.start)
        val stops = frame.stops.associateBy { it.id.id }
        assertEquals(StopId("c0"), stops.getValue("none").up)
        assertEquals(StopId("none"), stops.getValue("c0").up)
        assertEquals(PillWord.FILTER, stops.getValue("c1").pill)
        assertEquals(PillWord.COLLAPSE, stops.getValue("h0").pill)
        val button = SpokenRole.BUTTON
        assertEquals(Spoken("Speed, 2 items", "expanded", button), stops.getValue("h0").spoken)
        assertEquals(Spoken("Power", null, button, "category 2 of 3"), stops.getValue("c1").spoken)
        val filter = stops.getValue("c1").press(Unit)!!
        assertEquals(StopId("v-1-0"), filter.focus)
        assertEquals(0, filter.scroll)
        assertEquals(ViewState(filter = "power"), filter.view)
        assertEquals(Said("power"), filter.say)
        val fold = stops.getValue("h0").press(Unit)!!
        assertEquals(ViewState(folded = setOf("speed")), fold.view)
        assertEquals(Said("speed false"), fold.say)
    }

    @Test
    fun chipPickerWithAFilterShowsItsItemsThenTheTaggedOnes() {
        val frame = picker(ViewState(filter = "speed"), lead = item("none"))
        val byId = frame.elements.associateBy { it.id.id }
        val cx = byId.getValue("cx") as Chip
        assertTrue(cx.isClear)
        assertEquals(RectPx(34.0, 85.0, 36.0, 36.0), cx.rect)
        assertEquals(listOf(86.0, 171.0, 256.0), (0..2).map { byId.getValue("c$it").rect.x })
        assertTrue((byId.getValue("c0") as Chip).picked)
        assertFalse(byId.containsKey("none"))
        assertFalse(byId.containsKey("note"))
        assertFalse(byId.containsKey("h0"))
        assertEquals(166.0, byId.getValue("v-0-0").rect.y, 0.0)
        val band = byId.getValue("h2") as Row
        assertEquals(166.0 + 84 + 8 + 84 + 8 + 4, band.rect.y, 0.0)
        assertNull(band.open)
        assertEquals("1 item", band.count)
        assertEquals(Spoken("Hr, 1 item", null, SpokenRole.HEADING), band.spoken)
        assertFalse(byId.containsKey("h1"))
        val stops = frame.stops.associateBy { it.id.id }
        assertFalse(stops.containsKey("h2"))
        assertEquals(StopId("v-0-0"), stops.getValue("cx").up)
        assertEquals(StopId("c0"), stops.getValue("v-0-0").up)
        assertEquals(PillWord.SHOW_ALL, stops.getValue("cx").pill)
        assertEquals(PillWord.SHOW_ALL, stops.getValue("c0").pill)
        val all = stops.getValue("cx").press(Unit)!!
        assertEquals(StopId("c0"), all.focus)
        assertEquals(ViewState(), all.view)
        assertEquals(Said("all"), all.say)
        // The start list names no stop of this page: the first stop.
        assertEquals(StopId("cx"), frame.start)
    }

    /**
     * Under a filter the sections keep their order: a section with tagged items before the
     * filter's own shows its band and items first, and the filter's own items follow under a band
     * of their own: they would stand under the other section's heading without it.
     */
    @Test
    fun chipPickerWithAFilterKeepsTheSectionsInTheirOrder() {
        val frame = chipPicker(
            ui, "MAIN VALUE", ViewState(filter = "hr"), sections, lead = null, leadGap = 16,
            items = { s -> (0..1).map { item("v-${sections.indexOf(s)}-$it") } }, itemGap = 8,
            tagged = { filter, other ->
                PickerBand("1 item", listOf(item("v-0-0")))
                    .takeIf { other.id == "speed" && filter.id == "hr" }
            },
            closing = null, start = emptyList(), announce = { null },
        )
        val list = frame.elements.filter { it.id.id.matches(Regex("h\\d|v-.*")) }
        assertEquals(listOf("h0", "v-0-0", "h2", "v-2-0", "v-2-1"), list.map { it.id.id })
        val ys = list.take(4).map { it.rect.y }
        // The band, 12 px, its item, 8 px and the section's tail, 4 px, then the own ones.
        val own = 166.0 + 64 + 12 + 84 + 8 + 4
        assertEquals(listOf(166.0, 166.0 + 64 + 12, own, own + 64 + 12), ys)
        val bands = list.filterIsInstance<Row>()
        assertTrue(bands.all { it.open == null })
        assertEquals(listOf("1 item", "2 items"), bands.map { it.count })
        assertEquals(Spoken("Hr, 2 items", null, SpokenRole.HEADING), bands[1].spoken)
        val stops = frame.stops.filterNot { it.inStrip }.map { it.id.id }
        assertEquals(listOf("v-0-0", "v-2-0", "v-2-1"), stops)
    }

    /** One more filter, first in the strip, that has no section: only what is tagged with it. */
    @Test
    fun chipPickerWithAnExtraFilter() {
        val auto = PickerSection("auto", "Auto", IconRef("cat_auto"), "")
        fun page(view: ViewState) = chipPicker(
            ui, "MAIN VALUE", view, sections, lead = null, leadGap = 16,
            items = { s -> (0..1).map { item("v-${sections.indexOf(s)}-$it") } }, itemGap = 8,
            tagged = { filter, other ->
                PickerBand("1 item", listOf(item("v-${sections.indexOf(other)}-1")))
                    .takeIf { filter === auto && other.id != "speed" }
            },
            closing = text("note", 60.0, TextStyle.SMALL), start = emptyList(),
            announce = { s -> Said(s?.id ?: "all") }, extra = auto,
        )
        val all = page(ViewState())
        val chips = all.elements.filterIsInstance<Chip>()
        assertEquals(listOf("ca", "c0", "c1", "c2"), chips.map { it.id.id })
        assertEquals(listOf(30.0, 115.0, 200.0, 285.0), chips.map { it.rect.x })
        assertEquals("no section of its own", 3, all.elements.count { it.id.id.startsWith("h") })
        val stops = all.stops.associateBy { it.id.id }
        val button = SpokenRole.BUTTON
        assertEquals(Spoken("Auto", null, button, "category 1 of 4"), stops.getValue("ca").spoken)
        assertEquals(Spoken("Power", null, button, "category 3 of 4"), stops.getValue("c1").spoken)
        val pick = stops.getValue("ca").press(Unit)!!
        assertEquals(ViewState(filter = "auto"), pick.view)
        assertEquals("the first item it finds", StopId("v-1-1"), pick.focus)
        assertEquals(Said("auto"), pick.say)

        val frame = page(ViewState(filter = "auto"))
        val picked = frame.elements.filterIsInstance<Chip>().filter { it.picked }
        assertEquals(listOf("ca"), picked.map { it.id.id })
        val list = frame.elements.filter { it.id.id.matches(Regex("h\\d|v-.*|note")) }
        assertEquals(listOf("h1", "v-1-1", "h2", "v-2-1"), list.map { it.id.id })
        assertTrue(list.filterIsInstance<Row>().all { it.open == null && it.count == "1 item" })
        val back = frame.stops.single { it.id.id == "cx" }.press(Unit)!!
        assertEquals(ViewState(), back.view)
        assertEquals(StopId("ca"), back.focus)
    }

    /** Filters after the sections: their chips go on in the count, and they have no section. */
    @Test
    fun chipPickerWithFiltersAfterTheSections() {
        val lap = PickerSection("lap", "Lap", IconRef("cat_lap"), "")
        val auto = PickerSection("auto", "Auto", IconRef("cat_auto"), "")
        fun page(view: ViewState) = chipPicker(
            ui, "MAIN VALUE", view, sections, lead = null, leadGap = 16,
            items = { s -> (0..1).map { item("v-${sections.indexOf(s)}-$it") } }, itemGap = 8,
            tagged = { filter, other ->
                PickerBand("1 item", listOf(item("v-${sections.indexOf(other)}-1")))
                    .takeIf { filter == lap && other.id != "speed" }
            },
            closing = null, start = emptyList(), announce = { null }, extra = auto,
            after = listOf(lap),
        )
        val all = page(ViewState())
        val chips = all.elements.filterIsInstance<Chip>()
        assertEquals(listOf("ca", "c0", "c1", "c2", "c3"), chips.map { it.id.id })
        assertEquals("no section of its own", 3, all.elements.count { it.id.id.startsWith("h") })
        val chip = all.stops.single { it.id.id == "c3" }
        assertEquals(Spoken("Lap", null, SpokenRole.BUTTON, "category 5 of 5"), chip.spoken)
        val pick = chip.press(Unit)!!
        assertEquals("lap", pick.view?.filter)
        assertEquals("the first item it finds", StopId("v-1-1"), pick.focus)
        val list = page(pick.view!!).elements.filter { it.id.id.matches(Regex("h\\d|v-.*")) }
        assertEquals(listOf("h1", "v-1-1", "h2", "v-2-1"), list.map { it.id.id })
    }

    /** The strip scroll is clamped to the strip; a chip's press moves the strip to keep it in. */
    @Test
    fun theStripScrollIsClampedAndFollowsThePickedChip() {
        val many = (0..10).map { PickerSection("g$it", "G$it", null, "1") }
        fun page(view: ViewState) = chipPicker<Unit>(
            ui, "T", view, many, null, 0, { emptyList() }, 8,
            closing = null, start = emptyList(), announce = { null },
        )
        // 11 chips from 30: the last ends at 30 + 850 + 66 = 946, so 496 at most.
        val far = page(ViewState(stripScroll = 9999))
        assertEquals(30.0 - 496, far.elements.first { it.id.id == "c0" }.rect.x, 0.0)
        assertEquals(30, (far.elements.first { it.id.id == "c0" } as Chip).stripX)
        val press = page(ViewState()).stops.first { it.id.id == "c8" }.press(Unit)!!
        // Chip 8 after ✕ at 86 + 680 = 766: whole at 450 needs 766 + 66 - 450.
        assertEquals(382, press.view?.stripScroll)
        assertEquals(StopId("c8"), press.focus)
    }
}

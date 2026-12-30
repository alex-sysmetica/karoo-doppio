package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.OptionGroup
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.WHOLE
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.partOf
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `style` against every fixture line of it and the walk that stays on it, and what no line holds:
 * the focus order of both layouts, Zone tint left out by each of its two reasons, the Presets row
 * without a match, a colour without a name, the Layout that starts the Secondary font, the two
 * strips of Secondary size and Secondary font with their example and its demo row, the two bold
 * strips with theirs, each strip one stop with its options inside, the patch of every card, and the
 * zone examples, as bars and as chips with the number alone (KE-202, KE-206).
 *
 * A page built in a style that no line holds may lay out texts the run never measured, so the
 * tests of what no line holds build it with widths of their own ([AnyText]) and check what does
 * not depend on them.
 */
class StyleScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.STYLE)
        println("style: $lines fixture lines equal")
    }

    /** Rule 13: ▼ and ▲ through the long page, which scrolls to keep the focus whole. */
    @Test
    fun theLongPageWalkPassesOverTheRealScreen() {
        val walks = ScreenFixtures.walks.filter { it.name == "long_page" }
        assertTrue("no walk long_page", walks.isNotEmpty())
        walks.forEach { walk ->
            val fixture = FixtureWalk(walk)
            val engine = ShellEngine(StyleOnly)
            var state = fixture.start
            walk.steps.forEachIndexed { i, step ->
                fixture.step = i
                val reduced = engine.reduce(state, step.event, fixture::ctx)
                assertEquals("${walk.where}, step ${i + 1}", step.frame, fixture.frameOf(reduced))
                state = reduced.state
            }
        }
    }

    @Test
    fun theFocusFollowsThePageInBaseline() {
        val frame = build(fresh().ui.style.copy(layout = Layout.BASELINE))
        assertEquals(StopId("rPre"), frame.start)
        assertEquals(
            listOf("rPre", "rCol") + cards("hl") + cards("sty") + cards("io") +
                BASELINE_FONT + ZONES + ICONS,
            frame.stops.map { it.id.id },
        )
        assertInPageOrder(
            frame,
            listOf("rPre", "h-col", "rCol", "l-hl", "hl-0", "h-style", "l-sty", "sty-0", "l-io") +
                BASELINE_FONT_ELEMENTS + ZONE_ELEMENTS + ICON_ELEMENTS,
        )
        listOf("l-sd", "l-sl", "sd-0", "sl-0").forEach { assertAbsent(frame, it) }
        // Baseline draws the second value in the main's font: no Secondary font to pick.
        listOf("l-sf", "d-sf", "seg-sf").forEach { assertAbsent(frame, it) }
    }

    @Test
    fun theFocusFollowsThePageInHeader() {
        val frame = build(fresh().ui.style.copy(layout = Layout.HEADER))
        assertEquals(
            listOf("rPre", "rCol") + cards("hl") + cards("sty") + cards("sl") +
                HEADER_FONT + ZONES + ICONS,
            frame.stops.map { it.id.id },
        )
        assertInPageOrder(
            frame,
            listOf("l-sty", "sty-0", "l-sl", "sl-0") + HEADER_FONT_ELEMENTS,
        )
        // No Secondary side: Header's second value always stands on the right (KE-99).
        listOf("l-io", "io-0", "l-sd", "sd-0", "sd-1").forEach { assertAbsent(frame, it) }
    }

    /**
     * Header's Lap average bar is its own (KE-141): on by default, ● writes Header's key and
     * leaves Baseline's as it is; its cards draw Header's bar.
     */
    @Test
    fun headersLapAverageBarIsItsOwn() {
        val header = StyleSettings(layout = Layout.HEADER)
        assertEquals(header.copy(headerLapAvgBar = false), pressed(header, "lb-0"))
        val off = header.copy(headerLapAvgBar = false)
        assertEquals(header, pressed(off, "lb-1"))
        val frame = build(header)
        listOf("lb-0" to false, "lb-1" to true).forEach { (id, bar) ->
            (frame.element(id) as FieldOptionCard).fields.forEach { shot ->
                assertEquals(id, bar, shot.style.lapAvgBar)
            }
        }
    }

    /**
     * The example of Lap average bar has one icon with a bar to show, the lap average's, and only
     * where the bar is on: an average of the ride beside it would have a bar on both cards.
     */
    @Test
    fun onlyTheLapAverageOfItsExampleHasABar() {
        for (layout in Layout.entries) {
            val frame = build(StyleSettings(layout = layout))
            val fields = listOf("lb-0", "lb-1").map { id ->
                val shot = (frame.element(id) as FieldOptionCard).fields.single()
                shot.content as FieldContent.Values
            }
            assertEquals("the same field on both", fields[0], fields[1])
            assertEquals(listOf(IconIds.LAP_AVG_SPEED), fields[0].icons)
            val second = (fields[0].second as Second.Text).icon
            assertEquals("the plain gauge", IconIds.SPEED, second)
        }
    }

    @Test
    fun zoneTintIsLeftOutWithTheKarooZoneColours() =
        assertNoZoneTint(fresh().ui.style.copy(zoneColours = ZoneColours.KAROO))

    @Test
    fun zoneTintIsLeftOutWithHighlightOnTheSecondValue() =
        assertNoZoneTint(fresh().ui.style.copy(highlight = Highlight.SECONDARY))

    @Test
    fun zoneTintIsShownWithShadesOrOneColourAndHighlightOnMain() {
        listOf(ZoneColours.SHADES, ZoneColours.ONE).forEach { zones ->
            val frame = build(fresh().ui.style.copy(zoneColours = zones))
            assertEquals(cards("zt"), frame.stops.map { it.id.id }.filter { "zt" in it })
            frame.element("l-zt")
        }
    }

    @Test
    fun thePresetsRowNamesTheMatchingPresetElseYourOwn() {
        val matching = build(StyleSettings())
        val row = matching.element("rPre") as Row
        assertEquals(listOf("Baseline"), row.sub)
        assertEquals(RowSlots.PRESETS.ref(), row.icon)
        val stop = matching.stop("rPre")
        assertEquals(PillWord.OPEN, stop.pill)
        assertEquals("Presets. Baseline", stop.spoken.label)
        assertEquals(Route(ScreenId.PRESETS), stop.press(ctxOf(fresh(), StyleSettings()))?.go)

        val own = StyleSettings(
            layout = Layout.HEADER,
            secondaryLine = Line.ABOVE,
        )
        assertEquals(listOf("Your own"), (build(own).element("rPre") as Row).sub)
        // The font is no key of a preset: the other face keeps the match.
        val narrow = StyleSettings(secondaryFont = SecondaryFont.NARROW)
        assertEquals(listOf("Baseline"), (build(narrow).element("rPre") as Row).sub)
    }

    /** A colour only a later build offers keeps its swatch and has no name on the row. */
    @Test
    fun aColourWithoutANameKeepsItsSwatchAndLeavesTheLineOut() {
        listOf(ColourIds.MOKA_POT, ColourIds.STARLIGHT).forEach { reserved ->
            val frame = build(StyleSettings(colour = reserved))
            val row = frame.element("rCol") as Row
            assertEquals(reserved.ref(), row.swatch)
            assertNull(row.icon)
            assertTrue(row.sub.isEmpty())
            assertEquals("Colour", frame.stop("rCol").spoken.label)
        }
        val named = build(StyleSettings(colour = ColourIds.COBALT))
        assertEquals(listOf("Cobalt"), (named.element("rCol") as Row).sub)
        assertEquals("Colour. Cobalt", named.stop("rCol").spoken.label)
        val go = named.stop("rCol").press(ctxOf(fresh(), StyleSettings()))?.go
        assertEquals(Route(ScreenId.COLOUR), go)
    }

    /** A new layout starts the font; the layout already set keeps the rider's. */
    @Test
    fun aNewLayoutStartsTheSecondaryFontAndTheCurrentOneKeepsIt() {
        assertEquals(
            StyleSettings(layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW),
            pressed(StyleSettings(), "sty-1"),
        )
        val header = StyleSettings(layout = Layout.HEADER, secondaryFont = SecondaryFont.VALUE)
        assertEquals(header, pressed(header, "sty-1"))
        assertEquals(StyleSettings(), pressed(header, "sty-0"))
        val baseline = StyleSettings(secondaryFont = SecondaryFont.NARROW)
        assertEquals(baseline, pressed(baseline, "sty-0"))

        // Each Header card draws the font its pick gives: the current layout the rider's font,
        // the other layout its start font. Where the two differ, a card that drops either fails.
        // Baseline always draws the Value font, whatever is stored (KE-88).
        val frame = build(baseline)
        assertEquals(SecondaryFont.VALUE, card(frame, "sty-0").style.secondaryFont)
        assertEquals(Layout.BASELINE, card(frame, "sty-0").style.layout)
        assertEquals(SecondaryFont.NARROW, card(frame, "sty-1").style.secondaryFont)
        assertEquals(Layout.HEADER, card(frame, "sty-1").style.layout)
        val other = build(header)
        assertEquals(SecondaryFont.VALUE, card(other, "sty-0").style.secondaryFont)
        assertEquals(SecondaryFont.VALUE, card(other, "sty-1").style.secondaryFont)
        val baselineValue = build(StyleSettings())
        assertEquals(SecondaryFont.VALUE, card(baselineValue, "sty-0").style.secondaryFont)
        assertEquals(SecondaryFont.NARROW, card(baselineValue, "sty-1").style.secondaryFont)
        val headerNarrow = build(header.copy(secondaryFont = SecondaryFont.NARROW))
        assertEquals(SecondaryFont.VALUE, card(headerNarrow, "sty-0").style.secondaryFont)
        assertEquals(SecondaryFont.NARROW, card(headerNarrow, "sty-1").style.secondaryFont)
    }

    @Test
    fun theSecondarySizeStripHasSevenStepsAndEachPickStays() {
        SecondarySize.entries.forEachIndexed { current, size ->
            val style = StyleSettings(secondarySize = size)
            val frame = build(style)
            val strip = frame.element("seg-ss") as Segmented
            assertEquals(SIZE_WORDS, strip.options)
            assertEquals(current, strip.selected)
            val stops = frame.stops.filter { it.id.id.startsWith("ss-") }
            assertEquals((0..6).map { "ss-$it" }, stops.map { it.id.id })
            assertGoesInside(frame, "ss", current, "Secondary size. ${SIZE_WORDS[current]}")
            stops.forEachIndexed { k, stop ->
                assertEquals(strip.id, stop.element)
                assertEquals(StopId("ss"), stop.within)
                assertEquals(PillWord.SELECT, stop.pill)
                assertEquals(SIZE_WORDS[k], stop.spoken.label)
                assertEquals("option ${k + 1} of 7 in Secondary size", stop.spoken.position)
                assertEquals(if (k == current) "selected" else null, stop.spoken.state)
                val editor = FakeEditor(uiOf(style))
                assertNull(stop.press(ctxOf(fresh(), style, editor)))
                assertEquals(style.copy(secondarySize = SecondarySize.entries[k]), editor.ui.style)
            }
        }
    }

    /** Main size: Baseline's only, as Header is always Per field (KE-105). */
    @Test
    fun mainSizeShowsOnlyForBaseline() {
        val header = StyleSettings(layout = Layout.HEADER)
        listOf("l-ms", "ms-0", "ms-1").forEach { assertAbsent(build(header), it) }
        val ids = build(StyleSettings()).stops.map { it.id.id }
        assertTrue(ids.toString(), ids.containsAll(listOf("ms-0", "ms-1")))
        // Per field, the default, comes first (KE-118).
        val cards = listOf("ms-0", "ms-1").map {
            build(StyleSettings()).element(it) as FieldOptionCard
        }
        assertEquals(listOf("Per field", "Same for all"), cards.map { it.caption.single() })
        assertEquals(listOf(true, false), cards.map { it.selected })
    }

    /** Long names: Baseline's only, as Header always shortens (KE-163). */
    @Test
    fun longNamesShowsOnlyForBaseline() {
        LongNames.entries.forEach { stored ->
            val header = StyleSettings(layout = Layout.HEADER, longNames = stored)
            listOf("l-ln", "ln-0", "ln-1").forEach { assertAbsent(build(header), it) }
            val baseline = build(StyleSettings(longNames = stored))
            val cards = listOf("ln-0", "ln-1").map { baseline.element(it) as FieldOptionCard }
            assertEquals(LongNames.entries.map { it == stored }, cards.map { it.selected })
        }
    }

    /**
     * No setting offers two options that draw one and the same field, in either layout and
     * whatever the settings the page leaves out hold: every option of a setting, written by its ●,
     * gives a field style or a palette of its own, or another text: Tenths is Text with one more
     * digit (KE-206).
     */
    @Test
    fun everyOptionOfASettingDrawsAFieldOfItsOwn() {
        Layout.entries.forEach { layout ->
            LongNames.entries.forEach { names ->
                Highlight.entries.forEach { highlight ->
                    val style = StyleSettings(
                        layout = layout,
                        longNames = names,
                        mainSize = MainSize.SAME,
                        highlight = highlight,
                    )
                    val frame = build(style)
                    val settings = frame.stops
                        .filter { it.within != null }
                        .groupBy({ it.within!!.id }, { it.id.id })
                    assertTrue(settings.toString(), settings.size > 5)
                    settings.forEach { (setting, options) ->
                        val drawn = options.map { option ->
                            val after = pressed(style, option)
                            val card = frame.elements.firstOrNull { it.id.id == option }
                            Triple(
                                FieldAssembler.style(after, AppSettings()),
                                FieldAssembler.palette(after, Theme.LIGHT),
                                (card as? FieldOptionCard)?.fields?.map { it.content },
                            )
                        }
                        val where = "$layout, $names, $highlight: $setting $options"
                        assertEquals(where, options.size, drawn.toSet().size)
                    }
                }
            }
        }
    }

    /** Main name and icon (KE-100): under Highlight, only while the second value leads. */
    @Test
    fun mainNameAndIconShowsOnlyUnderHighlightSecondary() {
        val main = StyleSettings(highlight = Highlight.MAIN)
        listOf("l-mt", "mt-0", "mt-1").forEach { assertAbsent(build(main), it) }

        val secondary = StyleSettings(highlight = Highlight.SECONDARY)
        val frame = build(secondary)
        val ids = frame.stops.map { it.id.id }
        val picked = ids.filter { it.startsWith("hl") || it.startsWith("mt") }
        assertEquals(cards("hl") + cards("mt"), picked)
        assertEquals(ids.indexOf("hl-1") + 1, ids.indexOf("mt"))
        assertInPageOrder(frame, listOf("l-hl", "hl-0", "l-mt", "mt-0"))
        // Muted first, and the default (KE-105).
        assertEquals(MainTone.MUTED, secondary.mainTone)
        val plain = secondary.copy(mainTone = MainTone.DEFAULT)
        assertEquals(plain, pressed(secondary, "mt-1"))
        assertEquals(secondary, pressed(plain, "mt-0"))
    }

    @Test
    fun theSecondaryFontStripPicksValueOrHeaderAndStays() {
        val header = StyleSettings(layout = Layout.HEADER, secondaryFont = SecondaryFont.VALUE)
        val narrow = header.copy(secondaryFont = SecondaryFont.NARROW)
        val frame = build(narrow)
        val strip = frame.element("seg-sf") as Segmented
        assertEquals(listOf("Value", "Header"), strip.options)
        assertEquals(1, strip.selected)
        assertGoesInside(frame, "sf", 1, "Secondary font. Header")
        val pills = listOf("sf-0", "sf-1").map { frame.stop(it).pill }
        assertEquals(listOf(PillWord.SELECT, PillWord.SELECT), pills)
        assertEquals("option 1 of 2 in Secondary font", frame.stop("sf-0").spoken.position)
        assertEquals(header, pressed(narrow, "sf-0"))
        assertEquals(narrow, pressed(header, "sf-1"))
        assertTrue(frame.element("l-sf").rect.y > frame.element("seg-ss").rect.y)
        assertTrue(frame.element("seg-sf").rect.y > frame.element("d-sf").rect.y)
    }

    /**
     * Bold main value and Bold second value, in both layouts: the settings of the setup's strips,
     * Off to +3, each its own, under one example in the rider's style.
     */
    @Test
    fun theTwoBoldStripsStoreTheirOwnWeight() {
        Layout.entries.forEach { layout ->
            val style = StyleSettings(
                layout = layout, mainBold = Bold.PLUS_1, secondBold = Bold.PLUS_3,
            )
            val frame = build(style)
            listOf("bm" to 1, "bs" to 3).forEach { (key, current) ->
                val strip = frame.element("seg-$key") as Segmented
                assertEquals(BOLD_WORDS, strip.options)
                assertEquals(current, strip.selected)
            }
            assertGoesInside(frame, "bm", 1, "Bold main value. +1")
            assertGoesInside(frame, "bs", 3, "Bold second value. +3")
            assertEquals("option 1 of 4 in Bold main value", frame.stop("bm-0").spoken.position)
            Bold.entries.forEachIndexed { k, bold ->
                assertEquals(style.copy(mainBold = bold), pressed(style, "bm-$k"))
                assertEquals(style.copy(secondBold = bold), pressed(style, "bs-$k"))
            }
            val example = (frame.element("ex-bold") as Panel).inner as Field
            assertEquals(1, example.shot.style.mainBold)
            assertEquals(3, example.shot.style.secondBold)
            assertEquals(layout, example.shot.style.layout)
            assertInPageOrder(
                frame, listOf("seg-ss", "l-bm", "d-bm", "ex-bold", "seg-bm", "l-bs", "seg-bs"),
            )
        }
    }

    /** ▼ passes each setting in one step, cards (KE-147) and strips, in both layouts. */
    @Test
    fun theKeysPassEachSettingInOneStep() {
        fun wholes(layout: Layout) = build(StyleSettings(layout = layout)).stops
            .filter { it.within == null }.map { it.id.id }
        val last = listOf("bm", "bs", "zl", "zn", "ab", "zm", "zc", "lz", "bc", "zt", "lb")
        assertEquals(
            listOf("rPre", "rCol", "hl", "sty", "io", "ln", "ms", "ss") + last,
            wholes(Layout.BASELINE),
        )
        assertEquals(
            listOf("rPre", "rCol", "hl", "sty", "sl", "ss", "sf") + last,
            wholes(Layout.HEADER),
        )
    }

    /**
     * The cards of a setting are inside one stop, as a strip's options (KE-147): on a box round
     * them all, under them, that says the setting and its choice, changes nothing itself and goes
     * to the current card. Each card says Select, the current one too: ● there comes back out.
     */
    @Test
    fun theCardsOfASettingAreInsideOneStop() {
        val frame = build(StyleSettings(zoneColours = ZoneColours.KAROO))
        val keys =
            listOf("hl", "sty", "io", "ln", "ms", "zl", "zn", "ab", "zm", "bc", "zc", "lb")
        keys.forEach { key ->
            val cards = frame.stops.filter { it.within == StopId(key) }
            val rects = cards.map { frame.element(it.element.id).rect }
            val box = frame.element("box-$key")
            assertTrue(key, box is OptionGroup)
            assertEquals(key, 12.0, box.rect.x, 0.0)
            assertEquals(key, 456.0, box.rect.w, 0.0)
            assertEquals(key, rects.minOf { it.y }, box.rect.y, 0.0)
            assertEquals(key, rects.maxOf { it.y + it.h }, box.rect.y + box.rect.h, 1e-9)
            assertTrue(cards.all { frame.elements.indexOf(box) < frame.at(it.element.id) })
            assertTrue(key, cards.all { it.pill == PillWord.SELECT })
        }
        assertGoesInside(frame, "zc", 2, "Zone colours. Karoo", element = "box-zc")
        assertGoesInside(frame, "sty", 0, "Layout. Baseline", element = "box-sty")
        assertGoesInside(frame, "zl", 0, "Zone look. Zone bar", element = "box-zl")
        assertGoesInside(frame, "zn", 0, "Zone number. On", element = "box-zn")
        assertGoesInside(frame, "ab", 0, "Average bar. Off", element = "box-ab")
        assertGoesInside(frame, "zm", 0, "Main value in zone colour. Off", element = "box-zm")
        assertGoesInside(frame, "lz", 0, "Colour of numbers. Black and white")
        // In the Karoo's colours, whose bar is in one until the rider picks another.
        assertGoesInside(frame, "bc", 1, "Bar colour. Your zone", element = "box-bc")
    }

    /** One example over both strips, in the rider's own style, centred on the paper at 95 %. */
    @Test
    fun theExampleDrawsTheRidersSecondarySizeAndFont() {
        val style = StyleSettings(
            layout = Layout.HEADER,
            secondarySize = SecondarySize.MINUS_2,
            secondaryFont = SecondaryFont.NARROW,
        )
        val frame = build(style)
        val panel = frame.element("ex-sec") as Panel
        // A band across the screen, as on the Blend page (KE-147).
        assertEquals(0.0, panel.rect.x, 0.0)
        assertEquals(480.0, panel.rect.w, 0.0)
        assertEquals(150.0, panel.rect.h, 0.0)
        val field = panel.inner as Field
        assertEquals(0.95, field.scale, 0.0)
        assertEquals(panel.rect.x + (480 - PreviewCell.W * 0.95) / 2, field.rect.x, 1e-9)
        assertEquals(panel.rect.y + (150 - PreviewCell.H * 0.95) / 2, field.rect.y, 1e-9)
        assertEquals(-2, field.shot.style.secondarySize)
        assertEquals(SecondaryFont.NARROW, field.shot.style.secondaryFont)
        assertEquals(Layout.HEADER, field.shot.style.layout)
        assertEquals(SpokenRole.IMAGE, panel.spoken?.role)
        assertTrue(panel.spoken!!.label.endsWith("Secondary size −2, Secondary font Header"))
        assertInPageOrder(frame, listOf("l-ss", "d-ss", "ex-sec", "seg-ss", "l-sf"))
    }

    /**
     * Both examples draw Style's own demo row (KE-136), and their spoken labels, which name the
     * pair in words, say what the row draws: a changed row fails here until the words follow.
     */
    @Test
    fun bothExamplesSayTheirRowsPair() {
        val row = checkNotNull(DemoFieldsGen.all[EXAMPLE_ROW]) {
            "DemoFields has no $EXAMPLE_ROW, Style's example row"
        }
        assertEquals(ValueIds.SPEED to ValueIds.AVERAGE_SPEED, row.main to row.second)
        val frame = build(StyleSettings())
        val said = "Example field: speed ${row.mainText}, with average speed ${row.secondText}. "
        for (id in listOf("ex-sec", "ex-bold")) {
            val panel = frame.element(id) as Panel
            assertTrue(id, panel.spoken!!.label.startsWith(said))
        }
    }

    /** Every card draws its one option over the rider's other settings. */
    @Test
    fun everyCardPatchesItsOneOption() {
        val style = StyleSettings(
            colour = ColourIds.COBALT,
            secondarySize = SecondarySize.PLUS_1,
        )
        val frame = build(style)
        val checks = mapOf<String, (FieldShot) -> Any?>(
            "hl-1" to { it.palette.highlight },
            "io-1" to { it.style.iconOrder },
            "ln-1" to { it.style.longNames },
            "ms-1" to { it.style.mainSize },
            "zl-1" to { it.style.zoneBar },
            "zn-1" to { it.style.zoneNumber },
            "ab-1" to { it.style.averageBar },
            "zm-1" to { it.style.zoneMain },
            "bc-1" to { it.style.barOneColour },
            "zc-2" to { it.palette.zoneColours },
            "zt-0" to { it.palette.zoneTint },
            "lb-1" to { it.style.lapAvgBar },
        )
        val expected = mapOf(
            "hl-1" to Highlight.SECONDARY,
            "io-1" to IconOrder.SECONDARY_FIRST,
            "ln-1" to LongNames.WRAP,
            "ms-1" to MainSize.SAME,
            "zl-1" to false,
            "zn-1" to false,
            "ab-1" to true,
            "zm-1" to true,
            "bc-1" to true,
            "zc-2" to ZoneColours.KAROO,
            "zt-0" to ZoneTint.FOLLOW_HIGHLIGHT,
            "lb-1" to true,
        )
        checks.forEach { (id, of) ->
            val fields = (frame.element(id) as FieldOptionCard).fields
            fields.forEach { shot ->
                assertEquals(id, expected[id], of(shot))
                assertEquals(id, ColourIds.COBALT, shot.palette.colour)
                assertEquals(id, 1, shot.style.secondarySize)
            }
        }
        assertEquals(2, (frame.element("ms-0") as FieldOptionCard).fields.size)
        // Main size's cards stand one under the other: two fields need the whole width (KE-147).
        val (one, other) = listOf("ms-0", "ms-1").map { frame.element(it).rect }
        assertEquals(456.0, one.w, 0.0)
        assertEquals(12.0, other.y - one.y - one.h, 0.0)
        assertEquals(frame.element("hl-0").rect.y, frame.element("hl-1").rect.y, 0.0)
        assertEquals(frame.element("zc-0").rect.y, frame.element("zc-2").rect.y, 0.0)
    }

    /**
     * On grey, as the list pages (KE-147): the cards and the strips are white, 12 px from the
     * screen's sides, and the cards of a row 12 px from each other.
     */
    @Test
    fun theCardsAndStripsStandOnGreyAsAListsCards() {
        listOf(Layout.BASELINE, Layout.HEADER).forEach { layout ->
            val frame = build(StyleSettings(layout = layout))
            assertTrue(frame.onGrey)
            val cards = frame.elements.filterIsInstance<FieldOptionCard>()
            assertTrue(cards.isNotEmpty() && cards.all { it.onGrey })
            cards.groupBy { it.rect.y }.values.forEach { row ->
                assertEquals(12.0, row.first().rect.x, 0.0)
                assertEquals(468.0, row.last().let { it.rect.x + it.rect.w }, 1e-9)
                row.zipWithNext { a, b ->
                    assertEquals(12.0, b.rect.x - a.rect.x - a.rect.w, 1e-9)
                }
            }
            val strips = frame.elements.filterIsInstance<Segmented>()
            assertTrue(strips.isNotEmpty())
            strips.forEach {
                assertTrue(it.onGrey)
                assertEquals(12.0, it.rect.x, 0.0)
                assertEquals(456.0, it.rect.w, 0.0)
                val last = it.optionRect(it.options.lastIndex)
                assertEquals(463.0, last.x + last.w, 1e-6)
            }
        }
    }

    /** ● on a card writes its one setting, keeps the page and the focus. */
    @Test
    fun aCardWritesItsOneSettingAndThePageStays() {
        val start = StyleSettings()
        val writes = mapOf(
            "hl-1" to start.copy(highlight = Highlight.SECONDARY),
            "io-1" to start.copy(iconOrder = IconOrder.SECONDARY_FIRST),
            "ln-1" to start.copy(longNames = LongNames.WRAP),
            "ms-1" to start.copy(mainSize = MainSize.SAME),
            "zl-0" to start,
            "zl-1" to start.copy(zoneLook = ZoneLook.TEXT),
            "zl-2" to start.copy(zoneLook = ZoneLook.TENTHS),
            "zn-0" to start,
            "zn-1" to start.copy(zoneNumber = false),
            "ab-0" to start,
            "ab-1" to start.copy(averageBar = true),
            "zm-0" to start,
            "zm-1" to start.copy(zoneMain = true),
            "lz-0" to start,
            "lz-1" to start.copy(lastZones = false),
            "bc-0" to start,
            "bc-1" to start.copy(barOneColour = true),
            "zc-1" to start.copy(zoneColours = ZoneColours.ONE),
            "zt-0" to start.copy(zoneTint = ZoneTint.FOLLOW_HIGHLIGHT),
            "lb-1" to start.copy(lapAvgBar = true),
            "hl-0" to start,
        )
        writes.forEach { (id, after) -> assertEquals(id, after, pressed(start, id)) }
        val header = StyleSettings(layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW)
        assertEquals(header.copy(secondaryLine = Line.ABOVE), pressed(header, "sl-1"))
    }

    /**
     * A caption has the card less its left edge (14 px) and the tick by the name (36 px from the
     * right), 4 px clear of the tick: in a card 222 wide, 168 px of caption is one line, and a
     * caption any wider breaks.
     */
    @Test
    fun aCaptionHasTheCardUpTo4PxBeforeTheTickByTheName() {
        val style = fresh().ui.style
        val caption = (build(style).element("zt-0") as FieldOptionCard).caption.joinToString(" ")
        fun linesAt(width: Double): List<String> {
            val measure = object : TextMeasure {
                override fun width(text: String, style: TextStyle): Double = when {
                    style == TextStyle.CAPTION && text == caption -> width
                    else -> AnyText.width(text, style)
                }
            }
            val card = StyleScreen.build(ctxOf(fresh(), style, measure = measure)).element("zt-0")
            assertEquals(222.0, card.rect.w, 0.0)
            return (card as FieldOptionCard).caption
        }
        assertEquals(listOf(caption), linesAt(168.0))
        assertEquals(2, linesAt(168.5).size)
    }

    /**
     * Three cards in a row have 90 px for a caption, less than some words: no word of Zone look is
     * broken in its middle in any language, on the recorded widths (KE-206).
     */
    @Test
    fun noWordOfZoneLookIsBroken() {
        for (lang in ScreenFixtures.langs) for (state in listOf("fresh", "mechanic")) {
            val line = ScreenFixtures.line(lang, "style__$state")
            val frame = StyleScreen.build(line.ctx())
            val words = with(StringIds) { listOf(ZONE_LOOK_BAR, ZONE_LOOK_TEXT, ZONE_LOOK_TENTHS) }
            words.forEachIndexed { k, id ->
                val caption = (frame.element("zl-$k") as FieldOptionCard).caption
                assertEquals(line.where, line.ctx().t[id], caption.joinToString(" "))
            }
        }
    }

    /**
     * A zone row's label is small text on a line of 28 px, 1.2 times its size as the other one-line
     * texts; its chips start 6 px under it, its bar 8.
     */
    @Test
    fun aZoneRowsLabelIsSmallTextOverItsChips() {
        assertEquals(TextStyle.SMALL, ZoneRows.LABEL_STYLE)
        assertEquals(TextStyle.LABEL.pitch, ZoneRows.LABEL_PITCH, 0.0)
        assertEquals(TextStyle.CAPTION.pitch, ZoneRows.LABEL_PITCH, 0.0)
        assertEquals(28.0, ZoneRows.LABEL_LINE, 0.0)
        assertEquals(34.0, ZoneRows.CHIPS_DOWN, 0.0)
        assertEquals(36.0, ZoneRows.BAR_DOWN, 0.0)
    }

    /** The kind in the field-names language, the count and the template in the app's. */
    @Test
    fun theZoneExamplesTakeTheKindInTheFieldNamesLanguage() {
        val line = ScreenFixtures.line(Lang("de"), "style__fields_en")
        assertEquals(true, line.ui.app.fieldNamesEnglish)
        val zx = zoneExamples(line)
        assertEquals(listOf("Heart rate · 5 Zonen"), zx.rows.map { it.label })
        assertEquals("Zonenbeispiele: Heart rate · 5 Zonen", zx.spoken?.label)
    }

    /** In another colour the labels and the spoken text are the line's own. */
    @Test
    fun theZoneExamplesOfAnotherColourAreTheLinesOwn() {
        val line = ScreenFixtures.line(Lang("en"), "style__colour")
        val zx = zoneExamples(line)
        val drawn = line.elements.single { it.id == zx.id }
        assertEquals(drawn.text, zx.rows.map { it.label })
        assertEquals(drawn.spoken, zx.spoken)
    }

    /** Zones shown as a text have a chip each, in both looks that are a text (KE-206). */
    @Test
    fun theZoneExamplesOfATextAreChips() {
        for (id in listOf("style__zone_text", "style__zone_tenths")) {
            val zx = zoneExamples(ScreenFixtures.line(Lang("en"), id))
            assertTrue(id, zx.rows.all { it.bars.isEmpty() && it.chips.size == it.of })
        }
    }

    /** The headings of the five sections carry their own spoken text; none is a stop. */
    @Test
    fun theFiveHeadingsAreSpokenAsHeadings() {
        val frame = build(StyleSettings())
        listOf(
            "h-col" to "Colours",
            "h-style" to "Style",
            "h-font" to "Font",
            "h-zones" to "Zones",
            "h-icons" to "Icons",
        ).forEach { (id, label) ->
            val heading = frame.element(id)
            assertEquals(SpokenRole.HEADING, heading.spoken?.role)
            assertEquals(label, heading.spoken?.label)
            assertFalse(frame.stops.any { it.element == heading.id })
        }
    }

    /**
     * `zx` built from [line] with the line's own chip answers only. Its rows, its chips or bars,
     * its height and no stop, against the line. The chips per line and the height come from the
     * width the field answers for a chip.
     */
    private fun zoneExamples(line: ScreenLine): ZoneRows {
        val frame = StyleScreen.build(ctxOf(line, line.ui.style))
        val zx = frame.element("zx") as ZoneRows
        val drawn = line.elements.single { it.id == zx.id }
        assertEquals(25, zx.sizePx)
        val bar = line.ui.style.zoneLook == ZoneLook.BAR
        val kinds = if (bar) listOf(ZoneKind.HR) else listOf(ZoneKind.HR, ZoneKind.POWER)
        assertEquals(kinds, zx.rows.map { it.kind })
        assertEquals(drawn.rows.map { it.kind to it.of }, zx.rows.map { it.kind to it.of })
        assertEquals(drawn.rows.map { it.perLine }, zx.rows.map { it.perLine })
        assertEquals(drawn.rect.h, zx.rect.h, 0.0)
        assertTrue(frame.stops.none { it.element == zx.id })
        if (bar) {
            val row = zx.rows.single()
            assertEquals(emptyList<Any>(), row.chips)
            assertEquals("both kinds have three", listOf(1, 3, 5), row.bars.map { it.now.n })
            for (shot in row.bars) {
                assertEquals(row.kind to row.of, shot.kind to shot.of)
                assertEquals(432 to 32, shot.w to shot.h)
                assertEquals(line.ui.style.colour, shot.palette.colour)
                assertEquals(line.ui.style.lastZones, shot.palette.lastZones)
                assertEquals(line.ui.style.zoneNumber, shot.style.zoneNumber)
            }
            // 40 px from one bar to the next, and the element ends with the last one.
            assertEquals(ZoneRows.BAR_DOWN + 2 * 40 + 32, zx.rect.h, 0.0)
            return zx
        }
        zx.rows.forEach { row ->
            assertEquals((1..row.of).toList(), row.chips.map { it.zone.n })
            assertTrue(row.chips.all { it.zone.of == row.of && it.zone.kind == row.kind })
            assertTrue(row.chips.all { it.sizePx == 25 && it.zone.word == "ZONE" })
            val w = ScreenFixtures.probe(line.lang).chipWidth.single {
                it.word == "ZONE" && it.sizePx == 25 && it.of == row.of
            }.width
            assertEquals(maxOf(1, floor(440 / (w + 8)).toInt()), row.perLine)
        }
        val chipH = 25 * FieldTokensGen.type.number.digitHeight
        val h = zx.rows.sumOf {
            ZoneRows.CHIPS_DOWN + ceil(it.of / it.perLine.toDouble()) * (chipH + 8)
        } + 8
        assertEquals(ceil(h), zx.rect.h, 0.0)
        return zx
    }

    private fun assertNoZoneTint(style: StyleSettings) {
        val frame = build(style)
        listOf("l-zt", "d-zt", "zt-0", "zt-1").forEach { assertAbsent(frame, it) }
        assertTrue(frame.stops.none { it.id.id.startsWith("zt-") })
        frame.element("zx")
    }

    /**
     * The strip [key] is one stop as a whole, spoken as [label]: its pill is Change, and ● goes
     * inside it, to the option [current], and writes nothing.
     */
    private fun assertGoesInside(
        frame: ScreenFrame<BuildCtx>,
        key: String,
        current: Int,
        label: String,
        element: String = "seg-$key",
    ) {
        val whole = frame.stop(key)
        assertEquals(element, whole.element.id)
        assertEquals(WHOLE, frame.partOf(whole.id))
        // A strip's options are parts of its box; a card is an element of its own.
        val part = if (whole.element == frame.stop("$key-$current").element) current else 0
        assertEquals(part, frame.partOf(StopId("$key-$current")))
        assertEquals(PillWord.CHANGE, whole.pill)
        assertEquals(label, whole.spoken.label)
        val editor = FakeEditor(uiOf(StyleSettings()))
        val outcome = whole.press(ctxOf(fresh(), StyleSettings(), editor))
        assertEquals(StopId("$key-$current"), outcome?.focus)
        assertEquals(StyleSettings(), editor.ui.style)
    }

    private fun assertAbsent(frame: ScreenFrame<BuildCtx>, id: String) =
        assertTrue("$id is on the page", frame.elements.none { it.id.id == id })

    private fun assertInPageOrder(frame: ScreenFrame<BuildCtx>, ids: List<String>) {
        val ys = ids.map { frame.element(it).rect.y }
        ids.zipWithNext().zip(ys.zipWithNext()).forEach { (pair, y) ->
            assertTrue("${pair.first} is not over ${pair.second}", y.first < y.second)
        }
    }

    private fun ScreenFrame<BuildCtx>.at(id: String) = elements.indexOfFirst { it.id.id == id }

    private fun card(frame: ScreenFrame<BuildCtx>, id: String): FieldShot =
        (frame.element(id) as FieldOptionCard).fields.single()

    private fun ScreenFrame<BuildCtx>.stop(id: String) =
        stops.firstOrNull { it.id.id == id } ?: throw AssertionError("no stop $id")

    /** The style after ● on stop [id] of the page built in [style]; the press keeps the page. */
    private fun pressed(style: StyleSettings, id: String): StyleSettings {
        val editor = FakeEditor(uiOf(style))
        val ctx = ctxOf(fresh(), style, editor)
        assertNull(id, StyleScreen.build(ctx).stop(id).press(ctx))
        return editor.ui.style
    }

    private fun build(style: StyleSettings): ScreenFrame<BuildCtx> =
        StyleScreen.build(ctxOf(fresh(), style))

    private fun fresh(): ScreenLine = ScreenFixtures.line(Lang("en"), "style__fresh")

    private fun uiOf(style: StyleSettings): UiState = fresh().ui.copy(style = style)

    /** The context of [line] with [style] and text widths of its own. */
    private fun ctxOf(
        line: ScreenLine,
        style: StyleSettings,
        editor: FakeEditor = FakeEditor(line.ui.copy(style = style)),
        measure: TextMeasure = AnyText,
    ): BuildCtx {
        val c = line.ctx(editor)
        return BuildCtx(
            ui = c.ui, route = c.route, view = c.view, t = c.t, valueNames = c.valueNames,
            names = c.names, measure = measure, fieldProbe = c.fieldProbe,
            catalogue = c.catalogue, env = c.env, root = c.root, editor = c.editor, texts = c.texts,
        )
    }

    /** A width for every text: what no fixture measured lays out all the same. */
    private object AnyText : TextMeasure {
        override fun width(text: String, style: TextStyle): Double =
            text.length * style.sizePx * 0.5
    }

    private companion object {
        /** Style's own demo row for both examples (StyleScreen.EXAMPLE). */
        const val EXAMPLE_ROW = "style_ex-sec"

        val SIZE_WORDS = listOf("−3", "−2", "−1", "Default", "+1", "+2", "+3")

        val BOLD_WORDS = listOf("Off", "+1", "+2", "+3")

        /** The stops of a setting of [n] cards: the whole, then the cards inside it. */
        fun cards(key: String, n: Int = 2) = listOf(key) + (0 until n).map { "$key-$it" }

        val FONT = cards("ln") + cards("ms") + listOf("ss") + (0..6).map { "ss-$it" } +
            listOf("sf", "sf-0", "sf-1") +
            listOf("bm", "bs").flatMap { key -> listOf(key) + (0..3).map { "$key-$it" } }
        val ZONES = cards("zl", 3) + cards("zn") + cards("ab") + cards("zm") +
            cards("zc", 3) + cards("lz") + cards("bc") + cards("zt")

        /** The Icons section of both styles: Lap average bar alone (KE-145). */
        val ICONS = cards("lb")

        val FONT_ELEMENTS = listOf(
            "h-font", "l-ln", "ln-0", "l-ms", "ms-0", "l-ss", "d-ss", "ex-sec", "seg-ss", "l-sf",
            "d-sf", "seg-sf", "l-bm", "d-bm", "ex-bold", "seg-bm", "l-bs", "d-bs", "seg-bs",
        )

        /**
         * Header's Font section: no Long names and no Main size, as Header always shortens
         * (KE-163) and is always Per field (KE-105).
         */
        val HEADER_FONT = FONT - (cards("ln") + cards("ms")).toSet()
        val HEADER_FONT_ELEMENTS = FONT_ELEMENTS - setOf("l-ln", "ln-0", "l-ms", "ms-0")

        /** Baseline's Font section: Secondary size only, as Baseline has no font to pick. */
        val BASELINE_FONT = FONT - setOf("sf", "sf-0", "sf-1")
        val BASELINE_FONT_ELEMENTS = FONT_ELEMENTS - setOf("l-sf", "d-sf", "seg-sf")
        val ZONE_ELEMENTS = listOf(
            "h-zones", "l-zl", "zl-0", "l-zn", "zn-0", "l-ab", "ab-0", "l-zm", "zm-0",
            "l-zc", "zc-0", "l-lz", "d-lz", "zx", "seg-lz", "l-bc", "bc-0", "l-zt", "zt-0",
        )
        val ICON_ELEMENTS = listOf("h-icons", "l-lb", "lb-0")

        /** The real `style` and no other page: a walk that leaves it fails here. */
        val StyleOnly = ScreenRegistry<BuildCtx> { route ->
            when (val screen = (route as Route).screen) {
                ScreenId.STYLE -> StyleScreen
                else -> throw AssertionError("${screen.id} is not this test's screen")
            }
        }
    }
}

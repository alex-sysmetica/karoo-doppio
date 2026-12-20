package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldLoop
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.FieldSizes
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.WideFieldCard
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.shots
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Heart rate and Power, the specialty fields of one value (KE-206): the pages that offer them,
 * their own page with Power's strip, their own style and On tap. No test here needs a fixture.
 */
class ZoneFieldScreensTest {
    private val empty = RecordPlan.state("fresh").ui
    private val trio = RecordPlan.state("trio").ui.specials.first()

    /** The settings of the zones, in the order of the page. */
    private val zones = listOf("zn", "ab", "zc", "lz", "bc", "zt")

    /** The same of Power in Baseline, which has Over 1000 W too. */
    private val powerZones = listOf("zn", "ab", "ow", "zc", "lz", "bc", "zt")

    /** The records with [places] as the specialty fields and the style [shared] of all Blends. */
    private inner class Pages(
        vararg places: SpecialConfig,
        shared: StyleSettings = StyleSettings(),
        private val lang: String = "en",
        night: NightMode = NightMode.LIGHT,
    ) {
        private val before = empty.copy(
            specials = places.toList() + empty.specials.drop(places.size), style = shared,
            app = empty.app.copy(nightMode = night),
        )
        val editor = FakeEditor(before)

        fun ctx(
            route: Route,
            view: ViewState = ViewState(),
            root: Boolean = false,
        ): BuildCtx = RecordCtx.build(
            Lang(lang), editor, route, view, root, Measure, { Probe }, "",
        )

        fun build(route: Route): ScreenFrame<BuildCtx> = Screens.screen(route).build(ctx(route))

        fun press(route: Route, id: String, root: Boolean = false): Outcome? {
            val ctx = ctx(route, root = root)
            val frame = Screens.screen(route).build(ctx)
            return frame.stops.single { it.id.id == id }.press(ctx)
        }

        fun field(n: Int): SpecialConfig = editor.ui.specials[n - 1]

        /** Nothing but the place [n] is another than before. */
        fun assertOnly(n: Int) {
            val specials = before.specials.toMutableList().also { it[n - 1] = field(n) }
            assertEquals(before.copy(specials = specials), editor.ui)
        }
    }

    private fun of(kind: SpecialId, pair: FieldConfig, style: StylePatch? = null) =
        SpecialConfig(kind, style = style).withCard(0) { pair }

    private fun heart(style: StylePatch? = null) =
        of(SpecialIds.HEART_RATE, FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR), style)

    private fun power(style: StylePatch? = null) = of(
        SpecialIds.POWER,
        FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER), style,
    )

    private fun page(n: Int, screen: ScreenId = ScreenId.SPECIAL) =
        Route(screen, special = SpecialSlot(n))

    private fun title(frame: ScreenFrame<BuildCtx>): String =
        frame.elements.filterIsInstance<TitleBar>().single().text

    private operator fun ScreenFrame<BuildCtx>.get(id: String): Element =
        elements.single { it.id.id == id }

    /** The stops of the page itself, neither the options inside a setting nor the pill. */
    private fun ScreenFrame<BuildCtx>.settings(): List<String> =
        stops.filter { it.within == null && it.id.id != "back" }.map { it.id.id }

    private fun ScreenFrame<BuildCtx>.option(id: String): FieldShot =
        (this[id] as FieldOptionCard).fields.single()

    private fun ScreenFrame<BuildCtx>.onTop(): FieldShot =
        ((this["ex"] as Panel).inner as Field).shot

    private val FieldShot.values: FieldContent.Values get() = content as FieldContent.Values

    // The page that asks, and the list.

    /** A press on a kind makes the field, and the ring goes to the first stop of its page. */
    @Test
    fun aPickMakesAFieldThatIsReadyToRide() {
        val made = mapOf("heart_rate" to (heart() to "rStyle"), "power" to (power() to "span"))
        for ((kind, field) in made) {
            val pages = Pages()
            val (config, first) = field
            val card = pages.build(page(2))["k-$kind"] as FieldCard
            assertEquals(listOf("With its average and your zones"), card.sub.joined())
            val picked = Outcome(focus = StopId(first), scroll = 0)
            assertEquals(picked, pages.press(page(2), "k-$kind"))
            assertEquals(config, pages.field(2))
            assertTrue(pages.field(2).pours(RecordCtx.catalogue))
            pages.assertOnly(2)
            val after = pages.build(page(2))
            assertEquals(StopId(first), after.start)
            // What the card showed is what the page has.
            assertEquals(card.field, ((after["ex"] as Panel).inner as FieldStage).shot)
        }
    }

    private fun List<String>.joined() = listOf(joinToString(" "))

    /**
     * Clear goes back to the list, where the place is an empty cup, and not on to the page that
     * asks for another field. Opened alone, by a tap on the ride, the list takes the page's place.
     */
    @Test
    fun clearGoesBackToTheList() {
        val said = Said(StringIds.SAID_CLEARED)
        for (config in listOf(heart(), power(), trio)) {
            val pages = Pages(trio, config)
            assertEquals(Outcome(pop = 1, say = said), pages.press(page(2), "clear"))
            assertEquals(SpecialConfig(), pages.field(2))
            pages.assertOnly(2)
            val card = pages.build(Route(ScreenId.SPECIALS))["s1"] as FieldCard
            assertNull("an empty cup", card.field.content)

            val alone = Pages(trio, config)
            val list = Outcome(reset = Route(ScreenId.SPECIALS), say = said)
            assertEquals(list, alone.press(page(2), "clear", root = true))
            assertEquals(SpecialConfig(), alone.field(2))
        }
    }

    /** A number only for a kind that is there twice, by its place among its like. */
    @Test
    fun onlyAKindThatIsThereTwiceHasANumber() {
        fun names(vararg places: SpecialConfig) = Pages(*places).let { pages ->
            places.indices.map { title(pages.build(page(it + 1))) }
        }
        assertEquals(listOf("HEART RATE", "TRIO", "POWER"), names(heart(), trio, power()))
        assertEquals(
            listOf("POWER 1", "TRIO 1", "HEART RATE", "POWER 2", "TRIO 2"),
            names(power(), trio, heart(), power(), trio),
        )
    }

    /** A Trio beside the two others starts with the first set of values, as if it were alone. */
    @Test
    fun aNewTrioCountsTriosAlone() {
        val alone = Pages()
        alone.press(page(1), "k-trio")
        val beside = Pages(heart(), power())
        beside.press(page(3), "k-trio")
        assertEquals(alone.field(1), beside.field(3))
        val second = Pages(trio, heart())
        second.press(page(3), "k-trio")
        assertNotEquals(alone.field(1), second.field(3))
    }

    /** On the list a Trio is as wide as the list, the two others stand as a Blend on Fields. */
    @Test
    fun theListSaysWhatEachShows() {
        val now = power().withCard(0) { it.copy(main = ValueIds.POWER) }
        val list = Pages(trio, heart(), power(), now).build(Route(ScreenId.SPECIALS))
        assertTrue(list["s0"] is WideFieldCard)
        val cards = (1..3).map { list["s$it"] as FieldCard }
        assertEquals(listOf("Heart rate", "Power 1", "Power 2"), cards.map { it.title.single() })
        assertEquals(
            listOf("Average, zones", "3 seconds, average, zones", "Now, average, zones"),
            cards.map { it.sub.joinToString(" ") },
        )
        assertTrue(cards.all { it.field.cellKey == PreviewCell.KEY && it.field.style.zoneBar })
        val said = list.stops.single { it.id.id == "s1" }.spoken.label
        assertEquals("Heart rate. Average, zones", said)
    }

    /** A card says that its field has a style of its own, as a Trio's does (KE-211). */
    @Test
    fun aFieldWithAStyleOfItsOwnHasItsTag() {
        val own = heart().copy(style = StylePatch(colour = ColourIds.CHERRY))
        val list = Pages(own, heart()).build(Route(ScreenId.SPECIALS))
        val (tagged, plain) = listOf("s0", "s1").map { list[it] as FieldCard }
        assertEquals(listOf("Custom style"), tagged.tags.map { it.text })
        assertEquals(emptyList<Any>(), plain.tags)
        assertTrue(tagged.rect.h > plain.rect.h)
        val said = list.stops.single { it.id.id == "s0" }.spoken.label
        assertTrue(said, said.endsWith("Custom style"))
    }

    /** Polish has a form of its own for three seconds and one for ten. */
    @Test
    fun theSecondsAreInTheFormTheirLanguageNeeds() {
        val words = mapOf(
            "en" to listOf("Now", "3 seconds", "10 seconds"),
            "pl" to listOf("Teraz", "3 sekundy", "10 sekund"),
            "uk" to listOf("Зараз", "3 секунди", "10 секунд"),
        )
        for ((lang, expected) in words) {
            val strip = Pages(power(), lang = lang).build(page(1))["seg-span"] as Segmented
            assertEquals(lang, expected, strip.options)
        }
    }

    // Their own page.

    @Test
    fun thePageOfHeartRateHasItsFieldStyleOnTapZonesAndClear() {
        val pages = Pages(heart())
        val frame = pages.build(page(1))
        assertEquals(listOf("rStyle", "rTap", "sty") + zones + "clear", frame.settings())
        assertEquals(StopId("rStyle"), frame.start)
        val stage = (frame["ex"] as Panel).inner as FieldStage
        assertEquals("the first of a Blend's sizes", FieldSizes.keys.first(), stage.shot.cellKey)
        val next = frame.touch.single().press(pages.ctx(page(1)))?.view?.example
        assertEquals("a tap shows the next", FieldSizes.keys[1], next)
        assertEquals(ZoneKind.HR, stage.shot.values.bar?.kind)
        val said = (frame["ex"] as Panel).spoken?.label.orEmpty()
        assertTrue(said, "142" in said && "136" in said && "Heart rate" in said)
        val style = Route(ScreenId.STYLE, special = SpecialSlot(1))
        assertEquals(Outcome(go = style), pages.press(page(1), "rStyle"))
        val tap = Route(ScreenId.ON_TAP, special = SpecialSlot(1), card = 0)
        assertEquals(Outcome(go = tap), pages.press(page(1), "rTap"))
    }

    /** They have a layout to pick, so a style of their own is named with it, as a Blend's. */
    @Test
    fun theStyleRowNamesTheLayoutToo() {
        val row = Pages(heart(StylePatch(colour = ColourIds.CHERRY)))
            .build(page(1))["rStyle"] as Row
        assertEquals(listOf("Baseline · Cherry"), row.sub.map { it.replace('\u00a0', ' ') })
        assertEquals("Custom style", row.tag?.text)
        val same = Pages(heart()).build(page(1))["rStyle"] as Row
        assertEquals(listOf("Default style"), same.sub)
    }

    /** Power's strip writes the main value and nothing else; name, number and bar follow it. */
    @Test
    fun theStripPicksWhichPower() {
        val ringing = power().withCard(0) { it.copy(tap = TapIds.RING_BELL, bellVolume = 2) }
        val pages = Pages(heart(), ringing)
        val frame = pages.build(page(2))
        assertEquals(
            listOf("span", "rStyle", "rTap", "sty") + powerZones + "clear",
            frame.settings(),
        )
        assertEquals(StopId("span"), frame.start)
        assertEquals(1, (frame["seg-span"] as Segmented).selected)
        assertEquals("Power. 3 seconds", frame.stops.first().spoken.label)
        assertEquals(Outcome(focus = StopId("span-1")), pages.press(page(2), "span"))
        val shown = mapOf(
            0 to Triple(ValueIds.POWER, "POWER", "251"),
            2 to Triple(ValueIds.SMOOTHED_10S_AVERAGE_POWER, "10S POWER", "238"),
            1 to Triple(ValueIds.SMOOTHED_3S_AVERAGE_POWER, "3S POWER", "245"),
        )
        for ((k, now) in shown) {
            val (main, name, number) = now
            assertNull("the page stays", pages.press(page(2), "span-$k"))
            assertEquals(ringing.withCard(0) { it.copy(main = main) }, pages.field(2))
            pages.assertOnly(2)
            val after = pages.build(page(2))
            assertEquals(k, (after["seg-span"] as Segmented).selected)
            val field = ((after["ex"] as Panel).inner as FieldStage).shot.values
            assertEquals(name, field.name.full)
            assertEquals(MainText.Text(number, live = true), field.main)
        }
    }

    // Their zones and their own style.

    /**
     * The settings of the zones are on the field's own page: Zone number, Average bar, Zone colours,
     * Colour of numbers with a bar for each of its zones, and Zone tint. The look is no choice,
     * whatever the others have. Power has Over 1000 W too, in Baseline: in Header its bar has the
     * same place in any case.
     */
    @Test
    fun theirPageHasTheSettingsOfTheirZones() {
        for (field in listOf(heart(), power())) for (look in ZoneLook.entries) {
            for (layout in Layout.entries) {
                val shared = StyleSettings(layout = layout, zoneLook = look)
                val frame = Pages(field, shared = shared).build(page(1))
                val sprints = field.kind == SpecialIds.POWER && layout == Layout.BASELINE
                val all = (if (sprints) powerZones else zones) + "clear"
                assertEquals("$layout $look", all, frame.settings().takeLast(all.size))
                val ids = frame.elements.map { it.id.id }
                assertTrue("one section needs no title", "h-zones" !in ids)
                val bars = (frame["zx"] as ZoneRows).rows.single()
                assertEquals(field.kind == SpecialIds.HEART_RATE, bars.kind == ZoneKind.HR)
                assertEquals((1..bars.of).toList(), bars.bars.map { it.now.n })
                assertTrue(bars.chips.isEmpty())
            }
        }
        val karoo = StyleSettings(zoneColours = ZoneColours.KAROO)
        val untinted = Pages(heart(), shared = karoo).build(page(1)).settings()
        assertEquals("the Karoo's colours take no tint", zones - "zt" + "clear", untinted.drop(3))
    }

    /**
     * Their Style page has all a pair has, in the rider's layout, but the layout itself and the
     * zones: those are on the field's page.
     */
    @Test
    fun theirStyleHasNothingOfTheZones() {
        val rows = mapOf(
            Layout.BASELINE to listOf("rPre", "rCol", "hl", "io", "ss", "bm", "bs"),
            Layout.HEADER to listOf("rPre", "rCol", "hl", "sl", "ss", "sf", "bm", "bs"),
        )
        for (field in listOf(heart(), power())) for (look in ZoneLook.entries) {
            for ((layout, all) in rows) {
                val shared = StyleSettings(layout = layout, zoneLook = look)
                val frame = Pages(field, shared = shared).build(page(1, ScreenId.STYLE))
                assertEquals("$layout $look", all, frame.settings())
                assertEquals(StopId("rPre"), frame.start)
                assertEquals(layout, frame.onTop().style.layout)
                assertTrue(frame.onTop().style.zoneBar)
                assertTrue(frame.elements.none { it.id.id == "zx" || it.id.id == "h-zones" })
            }
        }
    }

    /** Each pick is the field's own, also while the zones of all Blends are a text. */
    @Test
    fun aPickIsThisFieldsAlone() {
        for (look in ZoneLook.entries) {
            val pages = Pages(heart(), heart(), shared = StyleSettings(zoneLook = look))
            val style = page(2, ScreenId.STYLE)
            pages.press(page(2), "zn-1")
            assertEquals("$look", StylePatch(zoneNumber = false), pages.field(2).style)
            pages.press(page(2), "ab-1")
            pages.press(page(2), "sty-1")
            val own = pages.field(2).style
            assertEquals(false to true, own?.zoneNumber to own?.averageBar)
            assertEquals(Layout.HEADER, own?.layout)
            assertNull("never the look", own?.zoneLook)
            pages.assertOnly(2)
            pages.press(page(2), "sty-0")
            for (id in listOf("ab-0", "zn-0")) pages.press(page(2), id)
            assertNull(pages.field(2).style)
        }
    }

    /**
     * Over 1000 W is the field's own: Rarely first, the default, each shown on an example where it
     * changes the bar. A press writes it, and the way back leaves nothing.
     */
    @Test
    fun over1000IsAChoiceOfThePowerField() {
        val pages = Pages(heart(), power())
        val frame = pages.build(page(2))
        val shots = listOf("ow-0", "ow-1").map { id ->
            frame.elements.single { it.id.id == id }.shots().single()
        }
        assertEquals(listOf(false, true), shots.map { it.style.over1000 })
        // A small field with less than 1000 watts: `ZoneBarPlaceTest` has its two bars.
        assertTrue(shots.all { it.cellKey == PreviewCell.KEY })
        for (shot in shots) {
            assertEquals(ZoneKind.POWER, shot.values.bar?.kind)
            assertEquals(MainText.Text("245", live = true), shot.values.main)
        }
        assertNull(pages.press(page(2), "ow-1"))
        assertEquals(StylePatch(over1000 = true), pages.field(2).style)
        pages.assertOnly(2)
        pages.press(page(2), "ow-0")
        assertNull(pages.field(2).style)
    }

    /**
     * Bar colour draws the field in one of its last zones, where the two differ in every part. With
     * one colour for all zones there is none to pick for the bar.
     */
    @Test
    fun barColourDrawsALastZone() {
        val samples = listOf(heart() to ("182" to 5), power() to ("380" to 6))
        for ((field, sample) in samples) {
            val pages = Pages(field)
            val shots = listOf("bc-0", "bc-1").map { pages.build(page(1)).option(it) }
            for (shot in shots) {
                val at = shot.values.bar?.now?.n
                assertEquals(sample, (shot.values.main as MainText.Text).text to at)
            }
            assertEquals(listOf(false, true), shots.map { it.style.barOneColour })
            pages.press(page(1), "bc-1")
            assertEquals(StylePatch(barOneColour = true), pages.field(1).style)
            pages.press(page(1), "zc-1")
            assertTrue("bc" !in pages.build(page(1)).settings())
        }
    }

    /**
     * Each zone in its own colour comes first and is there without a pick, but in the Karoo's
     * colours the bar has that of the rider's zone. A pick stays when the zone colours change, and
     * a press on the one that is drawn is no pick.
     */
    @Test
    fun barColourFollowsTheZoneColoursUntilThePick() {
        fun Pages.picked(): Int = build(page(1)).elements.filterIsInstance<FieldOptionCard>()
            .filter { it.id.id.startsWith("bc-") }.indexOfFirst { it.selected }
        for (field in listOf(heart(), power())) {
            val pages = Pages(field)
            assertEquals("Each zone", listOf("Each zone"), pages.caption("bc-0"))
            assertEquals(0, pages.picked())
            pages.press(page(1), "bc-0")
            assertNull(pages.field(1).style)
            pages.press(page(1), "zc-2")
            assertEquals("the Karoo's colours", 1, pages.picked())
            assertTrue(pages.build(page(1)).option("zc-2").style.barOneColour)
            assertFalse(pages.build(page(1)).option("zc-0").style.barOneColour)
            pages.press(page(1), "zc-0")
            assertEquals(0, pages.picked())
            pages.press(page(1), "bc-1")
            pages.press(page(1), "zc-2")
            pages.press(page(1), "bc-0")
            pages.press(page(1), "zc-0")
            pages.press(page(1), "zc-2")
            assertEquals("the pick stays", 0, pages.picked())
        }
    }

    private fun Pages.caption(id: String): List<String> =
        (build(page(1))[id] as FieldOptionCard).caption

    /**
     * No pick moves the cards or the strip it was made on: what comes and goes with it is under
     * them. So the page does not jump under a finger.
     */
    @Test
    fun aPickMovesNothingItWasMadeOn() {
        val starts = ZoneColours.entries.map { StyleSettings(zoneColours = it) }
        for (shared in starts) for (field in listOf(heart(), power())) {
            for (route in listOf(page(1), Route(ScreenId.STYLE))) {
                val frame = Pages(field, shared = shared).build(route)
                val options = frame.stops.filter { it.within?.id in powerZones + "zl" }
                assertTrue("${options.size}", options.size >= 11)
                for (option in options) {
                    val pages = Pages(field, shared = shared)
                    pages.press(route, option.id.id)
                    val after = pages.build(route)
                    val at = "$route ${option.id.id} ${shared.zoneColours}"
                    val id = option.element.id
                    assertEquals(at, frame[id].rect, after[id].rect)
                }
            }
        }
    }

    /**
     * Colour of numbers is a strip under a bar for each zone, which shows every number as picked.
     * The bars are over it: with ▼ on the strip they are all on the screen. Without the number
     * there is nothing to colour, and the bars stay.
     */
    @Test
    fun theColourOfNumbersIsShownInEveryZone() {
        for ((field, of) in listOf(heart() to 5, power() to 7)) {
            val pages = Pages(field)
            fun bars() = (pages.build(page(1))["zx"] as ZoneRows).rows.single().bars
            assertTrue(bars().all { it.palette.lastZones && it.style.zoneNumber })
            pages.press(page(1), "lz-1")
            assertEquals(StylePatch(lastZones = false), pages.field(1).style)
            assertTrue(bars().none { it.palette.lastZones })
            val frame = pages.build(page(1))
            val (name, strip) = frame["l-lz"].rect to frame["seg-lz"].rect
            assertTrue("over the strip", frame["zx"].rect.y in name.y..strip.y)
            val room = Dims.BOTTOM - Dims.BAR_H
            assertTrue("one screen has all", strip.y + strip.h - name.y < room)
            pages.press(page(1), "lz-0")
            assertNull(pages.field(1).style)
            pages.press(page(1), "zn-1")
            assertTrue("lz" !in pages.build(page(1)).settings())
            assertEquals((1..of).toList(), bars().map { it.now.n })
            assertTrue(bars().none { it.style.zoneNumber })
        }
    }

    /** Whatever a card draws, a press on it gives. */
    @Test
    fun aCardDrawsWhatItsPickGives() {
        val owns = listOf(null, StylePatch(highlight = Highlight.SECONDARY, zoneNumber = false))
        val fields = listOf(::heart, ::power)
        for (layout in Layout.entries) for (own in owns) for (field in fields) {
            for (screen in listOf(ScreenId.SPECIAL, ScreenId.STYLE, ScreenId.PRESETS)) {
                val shared = StyleSettings(layout = layout, zoneLook = ZoneLook.TEXT)
                val cards = Pages(field(own), shared = shared).build(page(1, screen)).elements
                    .filterIsInstance<FieldOptionCard>()
                assertTrue("$screen ${cards.size}", cards.size >= 4)
                for (card in cards) {
                    val pages = Pages(field(own), shared = shared)
                    pages.press(page(1, screen), card.id.id)
                    val after = pages.build(page(1, ScreenId.STYLE)).onTop()
                    val drawn = card.fields.single()
                    // Those of Bar colour draw the field in one of the last zones.
                    val ofLast = card.id.id.substringBefore('-') == "bc"
                    val gives = if (ofLast) Samples.inALastZone(after) else after
                    assertEquals("${card.id} $layout", gives, drawn.copy(cellKey = after.cellKey))
                }
            }
        }
    }

    /** Every card draws the field in the cell of a preview: a zone's number has room there too. */
    @Test
    fun everyCardDrawsThePreviewCell() {
        for (layout in Layout.entries) for (field in listOf(heart(), power())) {
            val pages = Pages(field, shared = StyleSettings(layout = layout))
            for (screen in listOf(ScreenId.SPECIAL, ScreenId.STYLE)) {
                val cards = pages.build(page(1, screen)).elements
                    .filterIsInstance<FieldOptionCard>()
                val cells = cards.map { it.fields.single().cellKey to it.fieldW }
                assertEquals(setOf(PreviewCell.KEY to PreviewCell.W), cells.toSet())
            }
        }
    }

    /** The pages under Style draw the field itself, and a pick on them is its alone. */
    @Test
    fun presetsAndColourAreTheFieldsOwn() {
        val pages = Pages(trio, power())
        val presets = pages.build(page(2, ScreenId.PRESETS))
        assertEquals("POWER · PRESETS", title(presets))
        val drawn = presets.elements.filterIsInstance<FieldOptionCard>().map { it.fields.single() }
        assertEquals(6, drawn.size)
        assertTrue(drawn.all { it.values.name.full == "3S POWER" && it.values.bar != null })
        assertEquals(1, pages.press(page(2, ScreenId.PRESETS), "p1")?.pop)
        assertEquals(Layout.HEADER, pages.field(2).style?.layout)
        pages.assertOnly(2)

        val colour = pages.build(page(2, ScreenId.COLOUR))
        assertEquals("POWER · COLOUR", title(colour))
        pages.press(page(2, ScreenId.COLOUR), "c5")
        assertTrue(pages.field(2).style?.colour != null)
        pages.assertOnly(2)
    }

    /**
     * The way back takes what the Style page has. The settings of the zones, which the rider does
     * not see there, stay as they are.
     */
    @Test
    fun theWayBackGivesTheSharedStyleBack() {
        val red = StylePatch(colour = ColourIds.CHERRY)
        val ofZones = StylePatch(averageBar = true, zoneColours = ZoneColours.ONE)
        val both = ofZones.copy(colour = ColourIds.CHERRY)
        for ((own, left) in listOf(red to null, both to ofZones)) {
            val pages = Pages(power(own))
            val style = page(1, ScreenId.STYLE)
            assertEquals(
                listOf("shared", "save", "rPre"), pages.build(style).settings().take(3),
            )
            assertEquals(StopId("rPre"), pages.press(style, "shared")?.focus)
            assertEquals(left, pages.field(1).style)
            assertTrue("shared" !in pages.build(style).settings())
        }
    }

    /**
     * Save as default style gives all fields what the Style page has, the layout too. The settings
     * of the zones, which the rider does not see there, stay this field's alone.
     */
    @Test
    fun itsStyleCanBecomeThatOfAllFieldsWithoutItsZones() {
        val ofZones = StylePatch(zoneNumber = false, zoneColours = ZoneColours.ONE)
        val own = ofZones.copy(colour = ColourIds.CHERRY, layout = Layout.HEADER)
        val shared = StyleSettings(zoneLook = ZoneLook.TEXT)
        val pages = Pages(power(own), heart(), shared = shared)
        val before = pages.build(page(1)).loop()
        assertEquals(StopId("rPre"), pages.press(page(1, ScreenId.STYLE), "save")?.focus)
        assertEquals(ofZones, pages.field(1).style)
        val saved = shared.copy(colour = ColourIds.CHERRY, layout = Layout.HEADER)
        assertEquals(saved, pages.editor.ui.style)
        assertEquals(before, pages.build(page(1)).loop())
        assertNull(pages.field(2).style)
    }

    /**
     * A look around the Style page and back leaves no style behind, also with zones of its own: a
     * setting that only shows under the other layout or highlight is gone with it. The zones stay,
     * Zone tint too, which is not to be seen while the second value is highlighted.
     */
    @Test
    fun aWayThroughTheStylePageAndBackLeavesTheZonesAlone() {
        val style = page(1, ScreenId.STYLE)
        val preset = page(1, ScreenId.PRESETS)
        val ways = listOf(
            listOf(page(1) to "sty-1", style to "sl-1", page(1) to "sty-0"),
            listOf(style to "hl-1", style to "mt-1", style to "hl-0"),
            listOf(preset to "p1", style to "sl-1", page(1) to "sty-0", style to "hl-0"),
            listOf(page(1) to "sty-1", style to "hl-1", preset to "p0"),
        )
        val ofZones = StylePatch(zoneNumber = false, zoneTint = ZoneTint.FOLLOW_HIGHLIGHT)
        for (own in listOf(null, ofZones)) for (way in ways) {
            for (field in listOf(heart(own), power(own))) {
                val pages = Pages(field)
                for ((at, id) in way) pages.press(at, id)
                assertEquals("${way.map { it.second }}", own, pages.field(1).style)
                assertTrue("shared" !in pages.build(style).settings())
            }
        }
    }

    /** The layout is part of the style: the row names it, and the way back takes it along. */
    @Test
    fun theLayoutPickedOnThePageIsAStyleOfItsOwn() {
        for (field in listOf(heart(), power())) {
            val pages = Pages(field)
            val before = pages.build(page(1))
            assertEquals(Layout.HEADER, before.option("sty-1").style.layout)
            assertNull("the page stays", pages.press(page(1), "sty-1"))
            val after = pages.build(page(1))
            assertEquals(Layout.HEADER, after.loop()?.still?.style?.layout)
            assertEquals("Custom style", (after["rStyle"] as Row).tag?.text)
            pages.press(page(1, ScreenId.STYLE), "shared")
            assertNull(pages.field(1).style)
        }
    }

    /** Zones of its own are no style of its own: no tag, and no way back on the Style page. */
    @Test
    fun zonesOfItsOwnAreNoCustomStyle() {
        val pages = Pages(heart(StylePatch(averageBar = true, zoneNumber = false)))
        val row = pages.build(page(1))["rStyle"] as Row
        assertNull(row.tag)
        assertEquals(listOf("Default style"), row.sub)
        val card = pages.build(Route(ScreenId.SPECIALS))["s0"] as FieldCard
        assertEquals(emptyList<Any>(), card.tags)
        assertTrue("shared" !in pages.build(page(1, ScreenId.STYLE)).settings())
    }

    // The ride through the zones.

    private fun ScreenFrame<BuildCtx>.loop(): FieldLoop? {
        val inner = (this["ex"] as Panel).inner
        return (inner as? FieldStage)?.loop ?: (inner as? Field)?.loop
    }

    /**
     * On the drafting paper of their page and of On tap both ride through every zone, from the
     * first one up to the top and back. It is the field that stands there, and only its number and
     * its zone change (`ZoneRides`).
     */
    @Test
    fun theirExampleRidesThroughEveryZone() {
        val now = power().withCard(0) { it.copy(main = ValueIds.POWER) }
        val onTap = Route(ScreenId.ON_TAP, special = SpecialSlot(1), card = 0)
        for ((field, zones) in listOf(heart() to 5, power() to 7, now to 7)) {
            val pages = Pages(field)
            pages.press(onTap, "tap-ring_bell")
            for (route in listOf(page(1), onTap)) {
                val frame = pages.build(route)
                val loop = checkNotNull(frame.loop()) { "$route stands still" }
                val inner = (frame["ex"] as Panel).inner
                val shot = (inner as? FieldStage)?.shot ?: (inner as Field).shot
                assertEquals(shot, loop.still)
                val frames = loop.steps.indices.map(loop::frame)
                val bars = frames.map { checkNotNull(it.values.bar) }
                val spots = bars.map { checkNotNull(it.now).n }
                assertEquals("it starts in the first zone", 1, spots.first())
                assertEquals((1..zones).toSet(), spots.toSet())
                assertTrue(bars.all { it.average == shot.values.bar?.average && it.of == zones })
                val same = frames.map {
                    val still = it.values.copy(main = shot.values.main, bar = shot.values.bar)
                    it.copy(content = still)
                }
                assertEquals("nothing else changes", setOf(shot), same.toSet())
            }
        }
    }

    /** The ride goes on at another size, in the field's own style, and at night in the dark. */
    @Test
    fun theRideHasTheSizeAndTheStyleOfTheExample() {
        val own = StylePatch(layout = Layout.HEADER, averageBar = true)
        val pages = Pages(heart(own), night = NightMode.DARK)
        val ctx = pages.ctx(page(1), ViewState(example = "478x148"))
        val frame = Screens.screen(page(1)).build(ctx)
        val loop = checkNotNull(frame.loop())
        val moving = loop.frame(1)
        assertEquals("478x148" to Theme.DARK, moving.cellKey to moving.palette.theme)
        assertEquals(true to Layout.HEADER, moving.style.averageBar to moving.style.layout)
    }

    /** The same page while the system's animations are off, which no setting of Doppio says. */
    private fun BuildCtx.withoutAnimations() = BuildCtx(
        ui, route, view, t, valueNames, names, measure, fieldProbe, catalogue,
        env.copy(animate = false), root, editor, texts, debug, voices,
    )

    /** Style's examples stand still, as every example with Reduce animation; so does a Trio. */
    @Test
    fun nothingMovesOnStyleNorWithReduceAnimation() {
        val onTap = Route(ScreenId.ON_TAP, special = SpecialSlot(1), card = 0)
        val pages = Pages(heart(StylePatch(averageBar = true)), trio)
        pages.press(onTap, "tap-ring_bell")
        assertNotNull(pages.build(onTap).loop())
        assertNull(pages.build(page(1, ScreenId.STYLE)).loop())
        assertNull(pages.build(page(2)).loop())
        for (route in listOf(page(1), onTap)) {
            val off = pages.ctx(route).withoutAnimations()
            assertNull("the system's animations off", Screens.screen(route).build(off).loop())
        }
        pages.editor.app { it.copy(reduceAnimation = true) }
        for (route in listOf(page(1), onTap)) assertNull(pages.build(route).loop())
    }

    // On tap.

    /** They have all of the bell's settings, on their own field; a Trio has its volume alone. */
    @Test
    fun onTapHasTheBellOfAFieldWithRoomForIt() {
        fun onTap(n: Int) = Route(ScreenId.ON_TAP, special = SpecialSlot(n), card = 0)
        val pages = Pages(heart(), trio)
        assertNull("a new pick stays", pages.press(onTap(1), "tap-ring_bell"))
        pages.press(onTap(2), "tap-ring_bell")
        assertTrue(pages.field(1).cards.first().tapIcon)
        val frame = pages.build(onTap(1))
        assertTrue(frame.settings().containsAll(listOf("bellIcon", "bellColour", "bellVolume")))
        assertEquals(TapIcon(TapMark.BELL), frame.onTop().tapIcon)
        assertEquals("the field itself", "HR", frame.onTop().values.name.full)
        assertNull(pages.press(onTap(1), "bellColour-2"))
        assertEquals(TapIconColour.COLOUR, pages.field(1).cards.first().tapIconColour)
        val marked = pages.build(page(1)).elements.flatMap { it.shots() }.map { it.tapIcon }
        val bell = TapIcon(TapMark.BELL, TapIconColour.COLOUR)
        assertEquals("on every example of its page", setOf(bell), marked.toSet())
        pages.press(onTap(1), "bellIcon")
        assertNull(pages.build(onTap(1)).onTop().tapIcon)
        assertTrue("bellColour" !in pages.build(onTap(1)).settings())

        // Power too, in both layouts: its name makes room for the bell.
        for (layout in Layout.entries) {
            val field = Pages(power(), shared = StyleSettings(layout = layout))
            field.press(onTap(1), "tap-ring_bell")
            val shot = field.build(onTap(1)).onTop()
            assertEquals(PreviewCell.KEY to TapIcon(TapMark.BELL), shot.cellKey to shot.tapIcon)
        }
        assertEquals(PreviewCell.KEY, frame.onTop().cellKey)

        val cards = pages.build(onTap(2))
        assertTrue("bellVolume" in cards.settings())
        assertTrue(cards.settings().none { it == "bellIcon" || it == "bellColour" })
        assertTrue(cards.elements.none { it is Panel })
        assertNull(pages.build(page(2)).elements.flatMap { it.shots() }.first().tapIcon)
    }

    /** The camera of a capture as well (KE-216); a Trio has the settings without the icon's. */
    @Test
    fun onTapHasTheCameraOfAFieldWithRoomForIt() {
        fun onTap(n: Int) = Route(ScreenId.ON_TAP, special = SpecialSlot(n), card = 0)
        for (tap in TapIds.CAPTURES) {
            val pages = Pages(heart(), trio)
            for (n in 1..2) assertNull("a new pick stays", pages.press(onTap(n), "tap-${tap.value}"))
            val own = if (tap == TapIds.RECORD_VIDEO) "videoLength" else "captureBeep"
            val frame = pages.build(onTap(1))
            val all = listOf("cameraIcon", "cameraColour", "captureBeep", own)
            assertTrue(tap.value, frame.settings().containsAll(all))
            val icon = if (tap == TapIds.RECORD_VIDEO) TapMark.VIDEO else TapMark.CAMERA
            assertEquals(TapIcon(icon), frame.onTop().tapIcon)
            val cards = pages.build(onTap(2)).settings()
            assertTrue(tap.value, cards.containsAll(listOf("captureBeep", own)))
            assertTrue(tap.value, cards.none { it.startsWith("camera") })
        }
    }

    /**
     * With Average bar off no example has the line under its zones but the card On, on the field's
     * page and on a Style page, whatever the rest of the style is and wherever it was switched off:
     * for all fields or for this one.
     */
    @Test
    fun withoutAnAverageBarNoExampleHasOne() {
        val off = StylePatch(averageBar = false)
        for (layout in Layout.entries) for (look in ZoneLook.entries) {
            for (highlight in Highlight.entries) for (shared in listOf(false, true)) {
                val all = StyleSettings(
                    layout = layout, zoneLook = look, highlight = highlight, averageBar = !shared,
                )
                val own = off.takeIf { !shared }
                val pages = Pages(heart(own), power(own), shared = all)
                val routes = (1..2).flatMap { listOf(page(it), page(it, ScreenId.STYLE)) } +
                    listOfNotNull(Route(ScreenId.STYLE).takeIf { shared })
                for (route in routes) for (element in pages.build(route).elements) {
                    val bars = element.shots()
                        .filter { (it.content as? FieldContent.Values)?.bar != null }
                    val at = "$layout $look $highlight $route ${element.id.id}"
                    val on = element.id.id == "ab-1"
                    for (shot in bars) assertEquals(at, on, shot.style.averageBar)
                }
            }
        }
    }

    // Night, and a place that is no field any more.

    /** Every example on these pages is in the theme of the page (KE-176). */
    @Test
    fun theExamplesAreDarkOnAPageInNightColours() {
        val routes = listOf(Route(ScreenId.SPECIALS), page(1), page(2), page(3)) +
            listOf(ScreenId.STYLE, ScreenId.PRESETS, ScreenId.COLOUR).map { page(2, it) }
        val looks = mapOf(NightMode.LIGHT to Theme.LIGHT, NightMode.DARK to Theme.DARK)
        for ((mode, theme) in looks) {
            val pages = Pages(heart(), power(), night = mode)
            for (route in routes) {
                val elements = pages.build(route).elements
                val themes = elements.flatMap { it.shots() }.map { it.palette.theme } +
                    elements.filterIsInstance<ZoneRows>().flatMap { it.rows }
                        .flatMap { it.bars }.map { it.palette.theme }
                assertEquals("$route", setOf(theme), themes.toSet())
            }
        }
    }

    /** A record with a pair its kind cannot have asks as an empty place, and stays as it is. */
    @Test
    fun aPairThatIsNoneOfItsKindAsksAgain() {
        val odd = heart().withCard(0) { it.copy(main = ValueIds.SPEED) }
        val pages = Pages(odd)
        assertEquals("SPECIALTY 1", title(pages.build(page(1))))
        assertTrue(pages.build(page(1)).stops.any { it.id.id == "k-heart_rate" })
        val style = pages.build(page(1, ScreenId.STYLE))
        assertEquals("SPECIALTY 1 · STYLE", title(style))
        assertEquals(listOf("rCol", "bm"), style.settings())
        assertEquals(odd, pages.field(1))
    }

    private object Measure : TextMeasure {
        override fun width(text: String, style: TextStyle): Double = text.length * style.sizePx * .5
    }

    private object Probe : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int): Double =
            word.length * sizePx * .5

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = listOf(name.full)

        override fun longNamesShow(name: FieldName, icons: Int): Boolean = false
    }
}

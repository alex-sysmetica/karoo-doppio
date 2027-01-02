package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.Trio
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
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.ViewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A Trio's Style row and the pages it opens (KE-209): what they offer, that every example is the
 * Trio itself, and that a pick is that Trio's alone.
 */
class OwnTrioStyleTest {
    private val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
    private val heart = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
    private val power = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)
    private val cadence = FieldConfig(ValueIds.CADENCE)

    /** The page [screen] of the Trio in place 1, beside another one in place 3. */
    private inner class Page(
        cards: List<FieldConfig> = listOf(speed, heart, cadence),
        own: StylePatch? = null,
        shared: StyleSettings = StyleSettings(),
        private val screen: ScreenId = ScreenId.STYLE,
        private val card: Int? = null,
        icon: Boolean = true,
        title: AverageTitle = AverageTitle.OFF,
    ) {
        private val before = RecordPlan.STATES.first { it.id == "trio" }.ui.let { ui ->
            val mine = SpecialConfig(
                SpecialIds.TRIO, cards, style = own, secondIcon = icon, averageTitle = title,
            )
            ui.copy(specials = listOf(mine) + ui.specials.drop(1), style = shared)
        }
        val editor = FakeEditor(before)
        val route = Route(screen, special = PLACE, card = card)
        val config: SpecialConfig get() = editor.ui.specials[0]
        val frame: ScreenFrame<BuildCtx> get() = Screens.screen(route).build(ctx)
        private val ctx: BuildCtx
            get() = RecordCtx.build(
                Lang("en"), editor, route, ViewState(), false, Measure, { Probe }, "",
            )

        fun press(id: String): Outcome? {
            val ctx = ctx
            val frame = Screens.screen(route).build(ctx)
            return frame.stops.single { it.id.id == id }.press(ctx)
        }

        operator fun get(id: String): Element = frame.elements.single { it.id.id == id }

        /** The stops of the page itself: neither the options inside a setting nor the pills. */
        fun settings(): List<String> =
            frame.stops.filter { it.within == null && !it.id.id.startsWith("back") }
                .map { it.id.id }

        fun onTop(): FieldShot = ((this["ex"] as Panel).inner as Field).shot

        fun assertOnlyThisTrioChanged() {
            assertEquals(before.copy(specials = editor.ui.specials), editor.ui)
            assertEquals(before.specials.drop(1), editor.ui.specials.drop(1))
            assertEquals(before.specials[0].copy(style = null), config.copy(style = null))
        }
    }

    // The row.

    @Test
    fun theRowStandsBetweenTheCardsAndOnTap() {
        val page = Page(screen = ScreenId.SPECIAL)
        val rows = page.settings()
        val expected = listOf("rTrio", "rCard0", "rCard1", "rCard2", "rStyle", "rTap")
        assertEquals(expected, rows.take(6))
        val row = page["rStyle"] as Row
        assertEquals(listOf("Default style"), row.sub)
        assertNull(row.tag)
        assertEquals(Outcome(go = Route(ScreenId.STYLE, special = PLACE)), page.press("rStyle"))
    }

    /** A style of its own has the tag, and the row names its colour: there is no layout to pick. */
    @Test
    fun theRowOfAStyleOfItsOwnNamesItsColour() {
        val cherry = StylePatch(colour = ColourIds.CHERRY)
        for (layout in Layout.entries) {
            val shared = StyleSettings(layout = layout)
            val page = Page(own = cherry, shared = shared, screen = ScreenId.SPECIAL)
            val row = page["rStyle"] as Row
            assertEquals(listOf("Cherry"), row.sub)
            assertEquals("Custom style", row.tag?.text)
        }
    }

    /** The house blends of a card look as a pick of them will: in the style of the Trio's cards. */
    @Test
    fun theHouseBlendsOfACardAreDrawnAsTheCardsAre() {
        for (on in listOf(true, false)) for (layout in Layout.entries) {
            val shared = StyleSettings(layout = layout)
            val page = Page(shared = shared, screen = ScreenId.BLENDS, card = 1, icon = on)
            val fields = page.frame.elements.filterIsInstance<FieldCard>().map { it.field.style }
            assertTrue("${fields.size}", fields.size > 5)
            val cards = Page(shared = shared, icon = on).onTop().style.copy(inRows = null)
            assertEquals(setOf(cards), fields.toSet())
            assertEquals(on, cards.secondIcon)
        }
    }

    /** With the average as the title those of heart rate and power have it, and their bar. */
    @Test
    fun theHouseBlendsOfACardHaveTheAverageAsTheTitle() {
        val title = AverageTitle.BAR_ABOVE
        val page = Page(screen = ScreenId.BLENDS, card = 1, title = title)
        val shots = page.frame.elements.filterIsInstance<FieldCard>().map { it.field }
        assertEquals(setOf(title), shots.map { it.style.averageTitle }.toSet())
        val bars = shots.mapNotNull { (it.content as? FieldContent.Values)?.bar?.kind }
        assertEquals(setOf(ZoneKind.HR, ZoneKind.POWER), bars.toSet())
        assertTrue(shots.size > bars.size)
    }

    // The page.

    /**
     * With the average as the title Zone number and Bar colour are there in every look, and a pick
     * is kept. Secondary line is there while a card has one, and each option shows such a card.
     */
    @Test
    fun theSettingsOfTheBarsOverAveragesAreKept() {
        val title = AverageTitle.BAR_BELOW
        for (look in ZoneLook.entries) {
            val shared = StyleSettings(zoneLook = look)
            val alone = Page(listOf(heart, heart, cadence), shared = shared, title = title)
            val zones = alone.settings().filter { it.startsWith("z") || it == "bc" }
            assertEquals("$look", listOf("zn", "zm", "zc", "bc", "zt"), zones)
            assertEquals("$look", false, "sl" in alone.settings())
            alone.press("zn-1")
            assertEquals(StylePatch(zoneNumber = false), alone.config.style)
            alone.press("bc-1")
            assertEquals(StylePatch(zoneNumber = false, barOneColour = true), alone.config.style)
            alone.assertOnlyThisTrioChanged()
            // Beside a zone that is no average the look is there too, and shows on that one.
            val apart = FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE)
            val mixed = Page(listOf(heart, apart, speed), shared = shared, title = title)
            val settings = mixed.settings()
            assertTrue("$look $settings", settings.containsAll(listOf("zl", "zn", "bc", "sl")))
            fun card(id: String) = mixed[id].shots().filterIsInstance<FieldShot>().single().card
            assertEquals(listOf(1, 0, 0, 1), listOf("zl-0", "zn-0", "bc-0", "sl-0").map(::card))
            mixed.press("zn-1")
            assertEquals(StylePatch(zoneNumber = false), mixed.config.style)
        }
    }

    /**
     * A Secondary line that the page does not show is not saved for all fields: with every average
     * as the title no card has one. The colour beside it is.
     */
    @Test
    fun aHiddenSecondaryLineIsNotSavedForAllFields() {
        val own = StylePatch(secondaryLine = Line.ABOVE, colour = ColourIds.CHERRY)
        for (title in AverageTitle.entries) {
            val page = Page(listOf(heart, power, cadence), own = own, title = title)
            val shown = title == AverageTitle.OFF
            assertEquals("$title", shown, "sl" in page.settings())
            page.press("save")
            val all = page.editor.ui.style
            assertEquals(ColourIds.CHERRY, all.colour)
            assertEquals("$title", if (shown) Line.ABOVE else Line.BELOW, all.secondaryLine)
        }
    }

    /** A Zone look of the Trio's own outlives the time in which its averages hide it. */
    @Test
    fun theZoneLookOfATrioIsKeptWhileNothingShowsIt() {
        val own = StylePatch(zoneLook = ZoneLook.BAR)
        val shared = StyleSettings(zoneLook = ZoneLook.TEXT)
        val page = Page(
            listOf(heart, speed, cadence), own = own, shared = shared,
            title = AverageTitle.BAR_BELOW,
        )
        assertEquals(false, "zl" in page.settings())
        page.press("hl-1")
        page.press("hl-0")
        assertEquals(own, page.config.style)
    }

    /** All that changes one of its cards, and neither a preset, a layout nor an icon order. */
    @Test
    fun thePageHasWhatChangesTheTrio() {
        for (layout in Layout.entries) {
            val page = Page(shared = StyleSettings(layout = layout))
            assertEquals(
                "$layout",
                listOf("rCol", "hl", "sl", "ss", "sf", "bm", "bs", "zl", "zn", "zm") +
                    listOf("zc", "lz", "bc", "zt"),
                page.settings(),
            )
            assertEquals(StopId("rCol"), page.frame.start)
        }
        assertEquals(listOf("rCol", "bm"), Page(List(3) { cadence }).settings())
        val lap = FieldConfig(ValueIds.AVERAGE_SPEED_LAP)
        assertEquals(listOf("rCol", "bm", "lb"), Page(listOf(cadence, lap, cadence)).settings())
        // The number of a zone's chip has a font and a weight of its own.
        assertEquals(
            listOf("rCol", "hl", "sl", "ss", "bm", "zl", "zn", "zm", "zc", "lz", "bc", "zt"),
            Page(listOf(heart, cadence, power)).settings(),
        )
        // One look for all its cards, and without a bar no number to switch off (KE-206).
        val text = Page(shared = StyleSettings(zoneLook = ZoneLook.TENTHS)).settings()
        assertEquals(listOf("zl", "zm", "zc", "zt"), text.filter { it.startsWith("z") })
    }

    @Test
    fun thePageSaysWhoseItIs() {
        fun title(screen: ScreenId) =
            Page(screen = screen).frame.elements.filterIsInstance<TitleBar>().single().text
        assertEquals("TRIO 1 · STYLE", title(ScreenId.STYLE))
        assertEquals("TRIO 1 · COLOUR", title(ScreenId.COLOUR))
        val spoken = (Page()["ex"] as Panel).spoken?.label.orEmpty().replace('\u00a0', ' ')
        assertTrue(spoken, "Trio 1" in spoken && "Speed · Heart rate · Cadence" in spoken)
    }

    /** The zones of all its cards have their examples: as bars three stand for both kinds. */
    @Test
    fun theZonesAreThoseOfItsCards() {
        fun rows(look: ZoneLook, vararg cards: FieldConfig) =
            (Page(cards.toList(), shared = StyleSettings(zoneLook = look))["zx"] as ZoneRows).rows
        fun kinds(vararg cards: FieldConfig) = rows(ZoneLook.TEXT, *cards).map { it.kind }
        fun bars(vararg cards: FieldConfig) =
            rows(ZoneLook.BAR, *cards).single().let { row -> row.kind to row.bars.map { it.now.n } }
        assertEquals(listOf(ZoneKind.HR), kinds(speed, heart, cadence))
        assertEquals(listOf(ZoneKind.HR, ZoneKind.POWER), kinds(power, speed, heart))
        assertEquals(ZoneKind.HR to (1..5).toList(), bars(speed, heart, cadence))
        assertEquals(ZoneKind.POWER to (1..7).toList(), bars(power, speed, cadence))
        assertEquals(ZoneKind.HR to listOf(1, 3, 5), bars(power, speed, heart))
    }

    /** The whole field stands on the paper as large as on its own page, clear of the edges. */
    @Test
    fun theFieldStandsOnThePaper() {
        for (screen in listOf(ScreenId.STYLE, ScreenId.COLOUR)) {
            val page = Page(screen = screen)
            val panel = page.frame.elements.filterIsInstance<Panel>().first()
            val field = panel.inner as Field
            assertEquals(3, (field.shot.content as FieldContent.Cards).cards.size)
            assertNull(field.shot.card)
            assertTrue("$field", field.rect.x >= 20 && field.rect.x + field.rect.w <= 460)
            assertTrue("$field", field.rect.y >= panel.rect.y + 20)
            assertTrue("$field", field.rect.y + field.rect.h <= panel.rect.y + panel.rect.h - 20)
        }
    }

    /** An option draws one card of the Trio, one that the setting shows on. */
    @Test
    fun anOptionDrawsACardItShowsOn() {
        val lap = FieldConfig(ValueIds.CADENCE, ValueIds.AVERAGE_SPEED_LAP)
        val page = Page(listOf(cadence, lap, heart))
        fun card(id: String) = (page[id] as FieldOptionCard).fields.single().card
        for (id in listOf("hl-0", "hl-1", "sl-0", "sl-1")) assertEquals(id, 1, card(id))
        val zones = listOf("zl-0", "zl-2", "zn-0", "zn-1", "zm-1", "zc-0", "zc-2", "zt-0")
        for (id in zones) assertEquals(id, 2, card(id))
        for (id in listOf("lb-0", "lb-1")) assertEquals(id, 1, card(id))
    }

    /** Whatever is its own already, a card shows what the pick gives: the field on top after it. */
    @Test
    fun aCardDrawsWhatAPickOfItGives() {
        val owns = listOf(
            null, StylePatch(colour = ColourIds.CHERRY, highlight = Highlight.SECONDARY),
            StylePatch(secondaryLine = Line.ABOVE),
        )
        for (layout in Layout.entries) for (own in owns) {
            val shared = StyleSettings(layout = layout)
            val cards = Page(own = own, shared = shared).frame.elements
                .filterIsInstance<FieldOptionCard>()
            assertTrue("${cards.size}", cards.size > 7)
            for (card in cards) {
                val after = Page(own = own, shared = shared)
                after.press(card.id.id)
                val drawn = card.fields.single()
                val top = after.onTop()
                assertEquals("${card.id} $own", top.palette, drawn.palette)
                assertEquals("${card.id} $own", top.style.copy(inRows = null), drawn.style)
            }
        }
    }

    // A pick.

    /**
     * Each pick is the Trio's alone, a setting of Header also while all Blends are laid out as
     * Baseline, where it shows on none of them.
     */
    @Test
    fun aPickIsTheTriosAlone() {
        for (layout in Layout.entries) {
            val page = Page(shared = StyleSettings(layout = layout))
            page.press("sl-1")
            assertEquals("$layout", StylePatch(secondaryLine = Line.ABOVE), page.config.style)
            page.press("ss-0")
            page.press("hl-1")
            val own = StylePatch(
                secondaryLine = Line.ABOVE, secondarySize = SecondarySize.MINUS_3,
                highlight = Highlight.SECONDARY,
            )
            assertEquals("$layout", own, page.config.style)
            page.assertOnlyThisTrioChanged()
            // Back at the option of all Blends it is not its own any more.
            for (id in listOf("hl-0", "ss-3", "sl-0")) page.press(id)
            assertNull(page.config.style)
        }
    }

    @Test
    fun aColourIsTheTriosAlone() {
        val page = Page(screen = ScreenId.COLOUR)
        val swatch = page.frame.stops.map { it.id.id }.last { it.startsWith("c") }
        page.press(swatch)
        val colour = checkNotNull(page.config.style?.colour)
        assertEquals(StylePatch(colour = colour), page.config.style)
        page.assertOnlyThisTrioChanged()
        val shots = page.frame.elements.flatMap { it.shots() }
        assertEquals(setOf(colour), shots.map { it.palette.colour }.toSet())
    }

    @Test
    fun aPressOnTheChosenOptionStoresNothing() {
        for (own in listOf(null, StylePatch(highlight = Highlight.SECONDARY))) {
            val page = Page(own = own)
            val chosen = page.frame.stops.filter { it.within != null && it.spoken.state != null }
            assertTrue("${chosen.size}", chosen.size >= 5)
            chosen.forEach { page.press(it.id.id) }
            assertEquals(own, page.config.style)
        }
    }

    /** What is not its own goes on following the style of all Blends. */
    @Test
    fun theRestFollowsTheStyleOfAllBlends() {
        val page = Page(own = StylePatch(colour = ColourIds.COBALT))
        page.editor.style { it.copy(colour = ColourIds.MINT, highlight = Highlight.SECONDARY) }
        assertEquals(ColourIds.COBALT, page.onTop().palette.colour)
        assertEquals(Highlight.SECONDARY, page.onTop().palette.highlight)
    }

    /** The first row gives the shared style back, and is there only for one of its own. */
    @Test
    fun theWayBackIsOnTop() {
        assertTrue("shared" !in Page().settings())
        val page = Page(own = StylePatch(colour = ColourIds.CHERRY))
        assertEquals(listOf("shared", "save", "rCol"), page.settings().take(3))
        val said = Said(StringIds.SAID_SHARED_STYLE)
        val back = Outcome(focus = StopId("rCol"), scroll = 0, say = said)
        assertEquals(back, page.press("shared"))
        assertNull(page.config.style)
        page.assertOnlyThisTrioChanged()
    }

    /** The second row gives its style to all Blends, but not that it is laid out as Header. */
    @Test
    fun itsStyleCanBecomeThatOfAllBlends() {
        val page = Page(own = StylePatch(colour = ColourIds.CHERRY, secondaryLine = Line.ABOVE))
        val before = page.onTop()
        val layout = page.editor.ui.style.layout
        val said = Said(StringIds.SAID_STYLE_SAVED)
        assertEquals(Outcome(focus = StopId("rCol"), scroll = 0, say = said), page.press("save"))
        assertNull(page.config.style)
        val shared = page.editor.ui.style
        assertEquals(ColourIds.CHERRY to Line.ABOVE, shared.colour to shared.secondaryLine)
        assertEquals(layout, shared.layout)
        assertEquals(before, page.onTop())
    }

    /** The pages of its cards show the Trio's own style too, and Clear takes it along. */
    @Test
    fun everyPageOfTheTrioIsInItsStyle() {
        val own = StylePatch(colour = ColourIds.CHERRY)
        val editor = Page(own = own).editor
        val routes = listOf(
            Route(ScreenId.SPECIAL, special = PLACE),
            Route(ScreenId.SPECIAL_CARD, special = PLACE, card = 1),
            Route(ScreenId.BLENDS, special = PLACE, card = 1),
        )
        for (route in routes) {
            val ctx = RecordCtx.build(
                Lang("en"), editor, route, ViewState(), false, Measure, { Probe }, "",
            )
            val shots = Screens.screen(route).build(ctx).elements.flatMap { it.shots() }
            assertEquals("$route", setOf(ColourIds.CHERRY), shots.map { it.palette.colour }.toSet())
        }
        val page = Page(own = own, screen = ScreenId.SPECIAL)
        page.press("clear")
        assertEquals("the style goes with the values", Trio.EMPTY, page.config)
    }

    /** A saved page whose field is gone draws the empty cup, under the name of its place. */
    @Test
    fun thePageOfAnEmptyPlaceOpens() {
        val page = Page()
        page.editor.special(SpecialSlot(2)) { page.config }
        page.editor.special(PLACE) { SpecialConfig() }
        assertNull(page.onTop().content)
        val title = page.frame.elements.filterIsInstance<TitleBar>().single().text
        assertEquals("SPECIALTY 1 · STYLE", title)
        assertEquals(listOf("rCol", "bm"), page.settings())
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

        /** Long names is on the Trio's own page: its Style page never asks. */
        override fun longNamesShow(name: FieldName, icons: Int): Boolean = error("not asked")
    }

    private companion object {
        val PLACE = SpecialSlot(1)
    }
}

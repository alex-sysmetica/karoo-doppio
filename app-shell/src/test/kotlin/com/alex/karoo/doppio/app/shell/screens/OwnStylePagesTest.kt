package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.core.model.withOwn
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `style`, `presets` and `colour` of one Blend (KE-199): what they show of it, what they leave
 * out, and that a pick is that Blend's alone, with the style of all Blends as it was.
 *
 * The widths are a stand-in, ten px a character: most of these pages are no fixture line's.
 */
class OwnStylePagesTest {
    private val pair = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
    private val single = FieldConfig(ValueIds.HEART_RATE)
    private val zone = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)

    /** The page [screen] of Blend 2, which is [config], beside a Blend 1 that never changes. */
    private inner class Page(
        config: FieldConfig,
        shared: StyleSettings = StyleSettings(),
        private val screen: ScreenId = ScreenId.STYLE,
        private val slot: Slot? = BLEND,
    ) {
        private val line = ScreenFixtures.line(Lang("en"), "field-1__filled")
        private val before = HomeFieldChecks.withBlend(line.ui, 2, config).copy(style = shared)
        val editor = FakeEditor(before)
        val config: FieldConfig get() = editor.ui.fields[1]
        val ctx: BuildCtx
            get() = HomeFieldChecks.measuredByLength(line.ctx(editor, Route(screen, slot)))
        val frame: ScreenFrame<BuildCtx> get() = Screens.screen(Route(screen, slot)).build(ctx)
        val ids: List<String> get() = frame.stops.map { it.id.id }

        fun press(id: String): Outcome? {
            val at = ctx
            return Screens.screen(at.route).build(at).stops.single { it.id.id == id }.press(at)
        }

        operator fun get(id: String): Element = frame.elements.single { it.id.id == id }

        /** Nothing but Blend 2 is another than before. */
        fun assertOnlyTheBlendChanged() {
            val blend = editor.ui.fields[1]
            assertEquals(HomeFieldChecks.withBlend(before, 2, blend), editor.ui)
        }
    }

    /** The settings of a page, without their options. */
    private fun Page.settings(): List<String> =
        frame.stops.filter { it.within == null }.map { it.id.id }

    @Test
    fun aPairHasTheSettingsThatChangeIt() {
        val page = Page(pair)
        assertEquals("BLEND 2 · STYLE", (page["bar"] as TitleBar).text)
        assertEquals(StopId("rPre"), page.frame.start)
        assertTrue(page.frame.onGrey)
        // No Main size, no Zones, and no button while nothing is its own.
        val number = listOf("ss", "bm", "bs")
        assertEquals(
            listOf("rPre", "rCol", "hl", "sty", "io") + "ln" + number,
            Page(pair.copy(main = ValueIds.AVERAGE_CADENCE)).settings(),
        )
        val header = Page(pair, StyleSettings(layout = Layout.HEADER))
        assertEquals(
            listOf("rPre", "rCol", "hl", "sty", "sl", "ss", "sf", "bm", "bs"),
            header.settings(),
        )
    }

    /** Only an average of a lap has a bar, and each layout has a bar setting of its own. */
    @Test
    fun aLapAverageHasItsBarAtTheEnd() {
        val lap = FieldConfig(ValueIds.AVERAGE_SPEED_LAP, ValueIds.AVERAGE_SPEED)
        val baseline = Page(lap)
        assertEquals("lb", baseline.settings().last())
        baseline.press("lb-1")
        assertEquals(StylePatch(lapAvgBar = true), baseline.config.style)
        val header = Page(lap, StyleSettings(layout = Layout.HEADER))
        assertEquals("lb", header.settings().last())
        header.press("lb-0")
        assertEquals(StylePatch(headerLapAvgBar = false), header.config.style)
    }

    /** Every option card draws the Blend as a press on it leaves it, the font included. */
    @Test
    fun aCardDrawsWhatItsPickGives() {
        val header = StyleSettings(layout = Layout.HEADER)
        val narrow = header.copy(secondaryFont = SecondaryFont.NARROW)
        val away = StylePatch(layout = Layout.BASELINE)
        val cases = listOf(
            StyleSettings() to pair,
            StyleSettings() to pair.copy(style = StylePatch(layout = Layout.HEADER)),
            header to pair.copy(style = away),
            narrow to pair.copy(style = away.copy(secondaryFont = SecondaryFont.VALUE)),
            header to zone.copy(style = StylePatch(highlight = Highlight.SECONDARY)),
        )
        for ((shared, config) in cases) for (screen in listOf(ScreenId.STYLE, ScreenId.PRESETS)) {
            val cards = Page(config, shared, screen).frame.elements
                .filterIsInstance<FieldOptionCard>()
            assertTrue(cards.size >= 6)
            for (card in cards) {
                val page = Page(config, shared, screen)
                page.press(card.id.id)
                val after = Page(page.config, shared)
                // Those of Bar colour draw the field in one of the last zones.
                val ofLast = card.id.id.substringBefore('-') == "bc"
                val top = after.fieldOnTop()
                assertEquals(
                    "$screen ${card.id} of ${config.style} over $shared",
                    if (ofLast) Samples.inALastZone(top) else top, card.fields.single(),
                )
            }
        }
    }

    /** One main size for all Blends holds for this one too, whatever is its own. */
    @Test
    fun sameForAllKeepsTheBlendAtTheSizeOfTheOthers() {
        val same = StyleSettings(mainSize = MainSize.SAME)
        val own = pair.copy(style = StylePatch(secondarySize = SecondarySize.PLUS_3))
        val all = Page(pair, same).fieldOnTop().style
        assertNull(all.ofAll)
        assertEquals(all, Page(own, same).fieldOnTop().style.ofAll)
        assertNull(Page(own).fieldOnTop().style.ofAll)
    }

    @Test
    fun aSingleValueHasOnlyWhatChangesIt() {
        val page = Page(single)
        assertEquals(StopId("rCol"), page.frame.start)
        assertEquals(listOf("rCol", "bm"), page.settings())
        // No heading over nothing.
        val gone = listOf("h-style", "h-zones", "h-icons", "ex-sec", "l-bs", "seg-bs")
        assertTrue(page.frame.elements.none { it.id.id in gone })
    }

    /** A zone chip has a face and a weight of its own, and its section shows its kind alone. */
    @Test
    fun aBlendWithAZoneHasTheZonesOfItsKind() {
        val page = Page(zone, StyleSettings(layout = Layout.HEADER))
        assertEquals(
            listOf("rPre", "rCol", "hl", "sty", "sl", "ss", "bm", "zl", "zn", "zc") +
                listOf("lz", "bc", "zt"),
            page.settings(),
        )
        // No bar, no number to switch off; and no Blend has a bar under an average (KE-206).
        val text = Page(zone, StyleSettings(zoneLook = ZoneLook.TEXT)).settings()
        assertEquals(listOf("zl", "zc", "zt"), text.filter { it.startsWith("z") || it == "ab" })
        val rows = (page["zx"] as ZoneRows).rows
        assertEquals(listOf(ZoneKind.POWER), rows.map { it.kind })
        val heart = Page(FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE))
        assertEquals(listOf(ZoneKind.HR), (heart["zx"] as ZoneRows).rows.map { it.kind })
    }

    /** The Blend's own field on top, on every card and in the examples, never the usual one. */
    @Test
    fun everyExampleIsTheBlendItself() {
        val page = Page(zone.copy(style = StylePatch(colour = ColourIds.CHERRY)))
        val frame = page.frame
        val top = page["ex"] as Panel
        assertEquals(RectPx(0.0, Dims.BAR_H.toDouble(), 480.0, 150.0), top.rect)
        assertEquals(top.rect.y + top.rect.h + 20, page["shared"].rect.y, 0.0)
        // Those of Bar colour have a number of a last zone ([Samples.inALastZone]).
        val cards = frame.elements.filterIsInstance<FieldOptionCard>()
            .filter { it.id.id.substringBefore('-') != "bc" }
        val drawn = frame.elements.filterIsInstance<Panel>().map { (it.inner as Field).shot } +
            cards.flatMap { it.fields }
        assertTrue("${drawn.size}", drawn.size > 10)
        val main = drawn.map { (it.content as FieldContent.Values).main }.toSet()
        assertEquals("one main value: $main", 1, main.size)
        assertEquals(setOf(ColourIds.CHERRY), drawn.map(::colourOf).toSet())
        // What a screen reader says of it names the Blend's values too.
        val said = frame.elements.filterIsInstance<Panel>().map { it.spoken?.label }.toSet()
        assertEquals(1, said.size)
        assertTrue("$said", "Power" in said.single().orEmpty())
    }

    @Test
    fun aPickIsTheBlendsAlone() {
        val page = Page(pair)
        page.press("hl-1")
        assertEquals(StylePatch(highlight = Highlight.SECONDARY), page.config.style)
        page.press("ss-0")
        val both = StylePatch(
            highlight = Highlight.SECONDARY, secondarySize = SecondarySize.MINUS_3,
        )
        assertEquals(both, page.config.style)
        page.assertOnlyTheBlendChanged()
        // Back at the option of all Blends it is not its own any more.
        page.press("hl-0")
        page.press("ss-3")
        assertNull(page.config.style)
        page.assertOnlyTheBlendChanged()
    }

    /** ● on the option already chosen stores nothing, whether it is the Blend's or all Blends'. */
    @Test
    fun aPressOnTheChosenOptionStoresNothing() {
        for (config in listOf(pair, pair.copy(style = StylePatch(layout = Layout.HEADER)))) {
            val page = Page(config)
            val chosen = page.frame.stops.filter { it.within != null && it.spoken.state != null }
            assertTrue(chosen.size >= 5)
            chosen.forEach { page.press(it.id.id) }
            assertEquals(config, page.config)
        }
    }

    /** A setting that is not the Blend's own goes on following the style of all Blends. */
    @Test
    fun theRestFollowsTheStyleOfAllBlends() {
        val page = Page(pair.copy(style = StylePatch(colour = ColourIds.COBALT)))
        page.editor.style { it.copy(layout = Layout.HEADER, colour = ColourIds.MINT) }
        val shot = ((page["ex"] as Panel).inner as Field).shot
        assertEquals(Layout.HEADER, shot.style.layout)
        assertEquals(ColourIds.COBALT, colourOf(shot))
        assertEquals(listOf("Cobalt"), (page["rCol"] as Row).sub)
    }

    /** The rows go to the pages of the same Blend, on the page of all Blends to theirs. */
    @Test
    fun theRowsOpenTheBlendsOwnPages() {
        val own = Page(pair)
        assertEquals(Route(ScreenId.PRESETS, BLEND), own.press("rPre")?.go)
        assertEquals(Route(ScreenId.COLOUR, BLEND), own.press("rCol")?.go)
        val all = Page(pair, slot = null)
        assertEquals(Route(ScreenId.PRESETS), all.press("rPre")?.go)
        assertEquals(Route(ScreenId.COLOUR), all.press("rCol")?.go)
    }

    /**
     * The way back is the first row, right under the example, and the way on the second, only while
     * something is the Blend's own. The page does not start on them: ▲ goes there.
     */
    @Test
    fun theFirstRowGivesTheSharedStyleBack() {
        assertTrue(Page(pair).ids.none { it in listOf("shared", "save") })
        val own = StylePatch(layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW)
        for ((config, first) in listOf(pair to "rPre", single to "rCol")) {
            val page = Page(config.copy(style = own))
            assertEquals(listOf("shared", "save", first), page.ids.take(3))
            assertEquals(StopId(first), page.frame.start)
            val rows = listOf("shared", "save").map { page[it] as Row }
            assertEquals(
                listOf(listOf("Use the default style"), listOf("Save as default style")),
                rows.map { it.title },
            )
            assertEquals(listOf(RowSlots.FIELDS.ref(), RowSlots.SAVE.ref()), rows.map { it.icon })
            for (row in rows) {
                assertEquals(RowKind.ACTION, row.kind)
                assertEquals(480.0, row.rect.w, 0.0)
                assertTrue("in sight", row.rect.y + row.rect.h < 480)
            }
            assertEquals("one list", rows[0].rect.y + rows[0].rect.h, rows[1].rect.y, 0.0)
            val example = page["ex"].rect
            assertEquals(example.y + example.h + 20, rows[0].rect.y, 0.0)
            assertEquals(PillWord.SELECT, page.frame.stops.first().pill)
            val outcome = page.press("shared")
            assertEquals(StopId(first), outcome?.focus)
            // The page goes back to its top, where the field is in its new look.
            assertEquals(0, outcome?.scroll)
            assertEquals(Said(StringIds.SAID_SHARED_STYLE), outcome?.say)
            assertEquals(config, page.config)
            page.assertOnlyTheBlendChanged()
            assertTrue(page.ids.none { it in listOf("shared", "save") })
        }
    }

    /**
     * Save as default style: all Blends have the style of this one, which looks as before and has
     * none of its own any more. What another Blend has of its own stays.
     */
    @Test
    fun theSecondRowMakesTheStyleThatOfAllBlends() {
        val zones = StylePatch(zoneColours = ZoneColours.KAROO, lastZones = false)
        val cases = listOf(
            Triple(pair, StylePatch(layout = Layout.HEADER, colour = ColourIds.CHERRY), "rPre"),
            Triple(zone, zones.copy(highlight = Highlight.SECONDARY), "rPre"),
            Triple(single, StylePatch(colour = ColourIds.CHERRY), "rCol"),
        )
        for ((config, own, first) in cases) {
            val shared = StyleSettings(mainBold = Bold.PLUS_1, colour = ColourIds.MINT)
            val page = Page(config.copy(style = own), shared)
            val other = StylePatch(colour = ColourIds.COBALT)
            page.editor.field(Slot(9)) { it.copy(style = other) }
            val before = ((page["ex"] as Panel).inner as Field).shot
            val outcome = page.press("save")
            assertEquals(StopId(first), outcome?.focus)
            assertEquals(0, outcome?.scroll)
            assertEquals(Said(StringIds.SAID_STYLE_SAVED), outcome?.say)
            assertEquals(shared.withOwn(own), page.editor.ui.style)
            assertEquals(config, page.config)
            assertEquals(before, ((page["ex"] as Panel).inner as Field).shot)
            assertEquals(other, page.editor.ui.fields[8].style)
            assertTrue(page.ids.none { it in listOf("shared", "save") })
        }
    }

    /** What is left from another value is on no page of the Blend, and is not saved with it. */
    @Test
    fun aSettingThePageDoesNotShowIsNotSaved() {
        val left = StylePatch(zoneLook = ZoneLook.TEXT, zoneColours = ZoneColours.KAROO)
        val page = Page(pair.copy(style = left.copy(colour = ColourIds.CHERRY)))
        val shared = page.editor.ui.style
        page.press("save")
        assertEquals(shared.copy(colour = ColourIds.CHERRY), page.editor.ui.style)
        assertEquals(pair, page.config)
    }

    /**
     * A single shot keeps the layout it had as a pair, though its page has no Layout. What the
     * rider picked there is saved, and the Blend goes on looking as it did.
     */
    @Test
    fun aSingleShotInALayoutOfItsOwnSavesWhatItShows() {
        val shared = StyleSettings(
            layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW,
        )
        val own = StylePatch(layout = Layout.BASELINE, mainBold = Bold.PLUS_2)
        val page = Page(single.copy(style = own), shared)
        val before = ((page["ex"] as Panel).inner as Field).shot
        page.press("save")
        assertEquals(shared.copy(mainBold = Bold.PLUS_2), page.editor.ui.style)
        assertEquals(StylePatch(layout = Layout.BASELINE), page.config.style)
        assertEquals(before, ((page["ex"] as Panel).inner as Field).shot)
    }

    /** What one Blend has of its own changes nothing on the pages of all Blends. */
    @Test
    fun thePagesOfAllBlendsAreTheSameWhateverABlendHasOfItsOwn() {
        val own = StylePatch(layout = Layout.HEADER, colour = ColourIds.CHERRY)
        for (screen in listOf(ScreenId.STYLE, ScreenId.PRESETS, ScreenId.COLOUR)) {
            val plain = Page(pair, screen = screen, slot = null).frame
            val beside = Page(pair.copy(style = own), screen = screen, slot = null).frame
            assertEquals(screen.id, plain.elements, beside.elements)
            fun said(frame: ScreenFrame<BuildCtx>) = frame.stops.map { it.id to it.spoken }
            assertEquals(said(plain), said(beside))
        }
    }

    @Test
    fun aPresetIsPouredIntoTheBlendAlone() {
        val page = Page(pair, screen = ScreenId.PRESETS)
        assertEquals("BLEND 2 · PRESETS", (page["bar"] as TitleBar).text)
        val cards = page.frame.elements.filterIsInstance<FieldOptionCard>()
        val main = cards.map { (it.fields.single().content as FieldContent.Values).main }.toSet()
        assertEquals(1, main.size)
        PresetTableGen.rows.forEachIndexed { i, def ->
            // Each card draws the field as the pick leaves it.
            val picked = Page(pair, screen = ScreenId.PRESETS)
            val shot = picked.frame.elements.filterIsInstance<FieldOptionCard>()[i].fields.single()
            val outcome = picked.press("p$i")
            assertEquals(1, outcome?.pop)
            picked.assertOnlyTheBlendChanged()
            val after = Page(picked.config)
            assertEquals(def.id.value, shot, ((after["ex"] as Panel).inner as Field).shot)
            assertEquals(def.id, Presets.match(StyleSettings().let { it.own(picked.config) }))
        }
        // The one all Blends have leaves nothing of the Blend's own.
        val same = Page(
            pair.copy(style = StylePatch(layout = Layout.HEADER)), screen = ScreenId.PRESETS,
        )
        val shared = PresetTableGen.rows.indexOfFirst { it.id == Presets.match(StyleSettings()) }
        same.press("p$shared")
        assertEquals(pair, same.config)
    }

    @Test
    fun aColourIsTheBlendsAlone() {
        val page = Page(pair, screen = ScreenId.COLOUR)
        assertEquals("BLEND 2 · COLOUR", (page["bar"] as TitleBar).text)
        assertEquals("Only this field wears it.", (page["desc"] as Text).lines.joinToString(" "))
        val swatches = page.frame.elements.filterIsInstance<Swatch>()
        assertEquals(12, swatches.size)
        val cherry = page.frame.stops.single { it.spoken.label == "Cherry" }
        page.press(cherry.id.id)
        assertEquals(StylePatch(colour = ColourIds.CHERRY), page.config.style)
        page.assertOnlyTheBlendChanged()
        val picked = page.frame.elements.filterIsInstance<Swatch>().single { it.selected }
        assertEquals("Cherry", picked.name)
        val shot = ((page.frame.elements.single { it is Panel } as Panel).inner as Field).shot
        assertEquals(ColourIds.CHERRY, colourOf(shot))
    }

    /** Long names is there only for a Blend with a name too long for a narrow field. */
    @Test
    fun longNamesIsThereForALongName() {
        val short = FieldConfig(ValueIds.SPEED, ValueIds.CADENCE)
        assertTrue("ln" !in Page(short).settings())
        val long = Page(FieldConfig(ValueIds.AVERAGE_CADENCE, ValueIds.CADENCE))
        assertTrue("ln" in long.settings())
        long.press("ln-1")
        assertEquals(StylePatch(longNames = LongNames.WRAP), long.config.style)
    }

    private fun Page.fieldOnTop(): FieldShot = ((this["ex"] as Panel).inner as Field).shot

    private fun colourOf(shot: FieldShot) = shot.palette.colour

    private fun StyleSettings.own(config: FieldConfig): StyleSettings =
        copy(
            layout = config.style?.layout ?: layout,
            iconOrder = config.style?.iconOrder ?: iconOrder,
            secondaryLine = config.style?.secondaryLine ?: secondaryLine,
            highlight = config.style?.highlight ?: highlight,
        )

    private companion object {
        val BLEND = Slot(2)
    }
}

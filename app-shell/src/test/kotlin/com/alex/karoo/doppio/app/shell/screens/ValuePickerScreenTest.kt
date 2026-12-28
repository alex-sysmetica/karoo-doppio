package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneDetail
import com.alex.karoo.doppio.app.core.model.gen.BaselineIconIds
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `pickValue`, for the main and the second value, against its fixture lines in every recorded
 * state and five languages, the walks that show it, and what no line holds. Skips without the
 * fixtures.
 */
class ValuePickerScreenTest {
    private val en = Lang("en")

    @Test
    fun everyLineOfThePickerEqualsThePage() {
        val lines = ScreenParity.check(ScreenId.PICK_VALUE)
        val roles = ScreenFixtures.lines().filter { it.screen == ScreenId.PICK_VALUE }
            .map { it.route.role }.toSet()
        assertEquals(setOf(PickRole.MAIN, PickRole.SECOND), roles)
        println("pickValue: $lines fixture lines equal the page")
    }

    /** `strip_drag` stays on the picker; `values` starts on `field`, which shows its lines. */
    @Test
    fun theWalksThroughThePickerPass() {
        val walks = ScreenFixtures.walks.filter { it.name in setOf("strip_drag", "values") }
        assertEquals(ScreenFixtures.langs.size * 2, walks.size)
        val real = mapOf(ScreenId.PICK_VALUE to ValuePickerScreen)
        val differences = walks.mapNotNull { replayOn(it, real) }
        println("pickValue: ${walks.size} walks replayed over the real screen")
        assertTrue(differences.joinToString("\n"), differences.isEmpty())
    }

    @Test
    fun thePageOpensCentredUnderTheChips() {
        val frame = build("pickValue-1-second__filled")
        assertTrue(frame.centreStart)
        assertEquals(150, frame.topInset)
        assertEquals("v-0-1", frame.start?.id)
    }

    /**
     * The last group, its header at the top of the list, folded: the page ends far above it. It
     * stays there, then goes with the finger and the keys, never to its end at once (KE-163).
     */
    @Test
    fun theLastGroupFoldedAtTheTopOfTheListLeavesNoJump() {
        val line = ScreenFixtures.line(en, "pickValue-1-second__filled")
        val editor = FakeEditor(line.ui)
        val engine = ShellEngine<BuildCtx>(ScreenRegistry { ValuePickerScreen })
        var state = ShellState(listOf(Entry(line.route)))
        fun send(event: ShellEvent): ShellFrame<BuildCtx> {
            val reduced = engine.reduce(state, event, { entry, root ->
                line.ctx(editor, entry.route as Route, entry.view, root)
            })
            state = reduced.state
            return reduced.frame
        }

        val open = send(ShellEvent.Refresh).screen
        val header = open.elements.filterIsInstance<Row>().last { it.kind == RowKind.SECTION }
        val atTop = header.rect.y.toInt() - Dims.PICKER_TOP
        send(ShellEvent.PageDrag(-atTop))
        val folded = send(ShellEvent.Tap(StopId(header.id.id)))
        assertEquals("the fold moves nothing", atTop, folded.scroll)
        val end = folded.screen.contentHeight - Dims.SCREEN_H
        assertTrue("the page ends at $end, above $atTop", end < atTop - 100)

        assertEquals(atTop - 1, send(ShellEvent.PageDrag(1)).scroll)
        val down = send(ShellEvent.Press(Key.DOWN))
        assertEquals(header.id.id, down.focus?.id)
        assertEquals("whole under the chips", atTop - EngineDims.FOCUS_MARGIN, down.scroll)
        assertEquals(down.scroll, send(ShellEvent.Press(Key.DOWN)).scroll)
    }

    /** The icons of the chips and the headers are no fact of a line. */
    @Test
    fun theChipsAndHeadersCarryTheIconsOfTheirGroups() {
        val ctx = ScreenFixtures.line(en, "pickValue-1-main__fresh").ctx()
        assertPickerIcons(ValuePickerScreen.build(ctx).elements, ctx.catalogue.groups)
    }

    /** No fixture state shows these bands, so the page is built for them alone. */
    @Test
    fun theDistanceFilterListsItsTaggedValuesUnderTheirBands() {
        val line = ScreenFixtures.line(en, "pickValue-1-main__fresh")
        val frame = ValuePickerScreen.build(line.ctx(view = ViewState(GroupIds.DISTANCE.value)))
        val list = frame.elements.filter { it is Option || it is Row }
        assertEquals(
            listOf("v-5-0", "h7", "v-7-0", "v-7-1", "v-7-2", "h10", "v-10-0", "v-10-1"),
            list.map { it.id.id },
        )
        assertEquals(
            listOf(
                "Distance", "To POI\u00A0/ destination", "To destination", "To POI",
                "Lap distance", "Last lap distance",
            ),
            list.filterIsInstance<Option>().map { it.name },
        )
        val bands = list.filterIsInstance<Row>()
        assertTrue(bands.all { it.kind == RowKind.SECTION && it.open == null })
        val groups = line.ctx().catalogue.groups
        assertEquals(listOf(groups[7], groups[10]).map { it.iconSlot.ref() }, bands.map { it.icon })
        assertEquals(listOf("3 values", "2 values"), bands.map { it.count })
        assertEquals(
            listOf("Navigation, 3 values", "Lap, 2 values"),
            bands.map { it.spoken?.label },
        )
        val stops = frame.stops.filterNot { it.inStrip }.map { it.id.id }
        assertEquals(listOf("v-5-0", "v-7-0", "v-7-1", "v-7-2", "v-10-0", "v-10-1"), stops)
        val spoken = frame.stops.single { it.id.id == "v-10-1" }.spoken
        assertEquals("option 2 of 2, Lap", spoken.position)
        assertNull(list.firstOrNull { it.id.id == "note" })
    }

    /**
     * What is left to climb or to descend to the destination is found under Navigation too. Climb
     * comes before Navigation, so Navigation's own values have a band then.
     */
    @Test
    fun theNavigationFilterListsTheClimbLeftUnderItsBand() {
        val line = ScreenFixtures.line(en, "pickValue-1-main__fresh")
        val frame = ValuePickerScreen.build(line.ctx(view = ViewState(GroupIds.NAVIGATION.value)))
        val list = frame.elements.filter { it is Option || it is Row }
        val own = (0..10).map { "v-7-$it" }
        val climb = listOf("v-4-0", "v-4-1", "v-4-2")
        assertEquals(listOf("h4") + climb + "h7" + own, list.map { it.id.id })
        assertEquals(
            listOf(
                "Climb\u00A0/ descend to destination", "Ascent remaining", "Descent remaining",
                "To POI\u00A0/ destination",
            ),
            list.filterIsInstance<Option>().take(4).map { it.name },
        )
        val bands = list.filterIsInstance<Row>()
        assertEquals(listOf("3 values", "11 values"), bands.map { it.count })
        assertTrue(bands.all { it.kind == RowKind.SECTION && it.open == null })
    }

    /** Under a filter the page opens on the current value in another group's band. */
    @Test
    fun thePageOpensOnTheCurrentValueInItsBand() {
        val line = ScreenFixtures.line(en, "pickValue-1-main__filter")
        val editor = FakeEditor(line.ui.withBlend1(FieldConfig(ValueIds.POWER_LAP)))
        val frame = ValuePickerScreen.build(line.ctx(editor))
        assertEquals("v-10-0", frame.start?.id)
        assertTrue(frame.elements.single { it.id.id == "v-10-0" }.let { it as Option }.selected)
    }

    /** The icon is the field's: placed by the style, in the colour of the role it would fill. */
    @Test
    fun theIconsAreTheFieldsInTheColourOfTheRole() {
        val main = ScreenFixtures.line(en, "pickValue-1-main__fresh")
        val colour = ScreenFixtures.line(en, "pickValue-1-main__colour")
        val second = ScreenFixtures.line(en, "pickValue-1-second__filled")
        val inks = listOf(
            main to ColourRole.MainIcon,
            colour to ColourRole.MainIcon,
            second to ColourRole.Secondary,
        )
        val default = FieldAssembler.palette(StyleSettings(), Theme.LIGHT)
        assertNotEquals(default, FieldAssembler.palette(colour.ctx().ui.style, Theme.LIGHT))
        inks.forEach { (line, ink) ->
            val ctx = line.ctx()
            val options = ValuePickerScreen.build(ctx).elements.filterIsInstance<Option>()
                .filter { it.id.id != "none" }
            val palette = FieldAssembler.palette(ctx.ui.style, Theme.LIGHT)
            options.forEach { option ->
                val lead = option.lead as IconLeads
                assertEquals(1, lead.icons.size)
                assertTrue(line.where, lead.icons.all { it.role == ink })
                assertEquals(palette, lead.palette)
            }
        }
        // A mark has one place (KE-145).
        val maxSpeed = ValuePickerScreen.build(main.ctx()).elements
            .single { it.id.id == "v-0-2" }
        assertEquals(
            BaselineIconIds.SP_TR_MAX_SPEED,
            ((maxSpeed as Option).lead as IconLeads).icons.single().id,
        )
    }

    /**
     * In Header every option shows the drawing a Header field draws (KE-141): the legend icon of
     * a value with marks, with Header's own lap average bar. In Baseline it is Baseline's own
     * drawing, with Baseline's bar (KE-145). A zone shows its zone icon in both (KE-150).
     */
    @Test
    fun theIconsAreTheLegendIconsOfTheStylesOwnField() {
        val stored = StyleSettings(lapAvgBar = false)
        val header = stored.copy(layout = Layout.HEADER)
        for (id in listOf("pickValue-1-main__fresh", "pickValue-1-second__filled")) {
            val on = leads(id, header)
            assertEquals(HeaderIconIds.SP_TR_MAX_SPEED, on[ValueIds.MAX_SPEED])
            assertEquals(HeaderIconIds.AC_AVG_TIPS_SPEED, on[ValueIds.AVERAGE_SPEED])
            assertEquals(HeaderIconIds.LS_BADGE_AVG_SPEED, on[ValueIds.AVERAGE_SPEED_LAP])
            assertEquals(IconIds.SPEED, on[ValueIds.SPEED])
            assertEquals(IconIds.HR_HEART, on[ValueIds.HEART_RATE])
            val off = leads(id, header.copy(headerLapAvgBar = false))
            assertEquals(HeaderIconIds.LS_BADGE_SPEED, off[ValueIds.AVERAGE_SPEED_LAP])
            val baseline = leads(id, stored)
            assertEquals(BaselineIconIds.SP_TR_MAX_SPEED, baseline[ValueIds.MAX_SPEED])
            assertEquals(BaselineIconIds.AC_AVG_TIPS_SPEED, baseline[ValueIds.AVERAGE_SPEED])
            assertEquals(BaselineIconIds.LS_BADGE_SPEED, baseline[ValueIds.AVERAGE_SPEED_LAP])
            assertEquals(IconIds.SPEED, baseline[ValueIds.SPEED])
            assertTrue(id, baseline.values.none { it.value.startsWith("header_") })
            val barOn = leads(id, stored.copy(lapAvgBar = true))
            assertEquals(BaselineIconIds.LS_BADGE_AVG_SPEED, barOn[ValueIds.AVERAGE_SPEED_LAP])
        }
        val second = leads("pickValue-1-second__filled", header)
        assertEquals(HeaderIconIds.ZONE_HEART, second[ValueIds.HR_ZONE])
        assertEquals(HeaderIconIds.ZONE_BOLT, second[ValueIds.POWER_ZONE])
        val zones = leads("pickValue-1-second__filled", stored)
        assertEquals(BaselineIconIds.ZONE_HEART, zones[ValueIds.HR_ZONE])
        assertEquals(BaselineIconIds.ZONE_BOLT, zones[ValueIds.POWER_ZONE])
    }

    /** The widest legend, past its 38-unit box, ends 5 px at least before the title. */
    @Test
    fun aLegendEndsBeforeTheTitleOfItsOption() {
        val line = ScreenFixtures.line(en, "pickValue-1-main__fresh")
        val options = ValuePickerScreen.build(line.ctx()).elements.filterIsInstance<Option>()
        val box = checkNotNull(options.first().lead).rect.w
        val widest = HeaderIconsGen.all.maxOf { it.width } * box / 38
        assertTrue("$widest", widest <= box + Dims.LIST_LEAD_GAP - 5)
    }

    /** The icon in front of each value of the page [id], under [style]. */
    private fun leads(id: String, style: StyleSettings): Map<ValueId, IconId> {
        val line = ScreenFixtures.line(en, id)
        val ctx = line.ctx(FakeEditor(line.ui.copy(style = style)))
        val names = ctx.catalogue.values.associate { ctx.valueNames[it.name] to it.id }
        return ValuePickerScreen.build(ctx).elements.filterIsInstance<Option>()
            .filter { it.lead is IconLeads }
            .associate { option ->
                names.getValue(option.title.joinToString(" ")) to
                    (option.lead as IconLeads).icons.single().id
            }
    }

    /**
     * The lead is a page position: the icon's box at the option's left, half way down it, where
     * the picker placed the option, however high its lines make it. Every option is a value
     * option. Widths of 20 px a character wrap the longer titles, so some options grow.
     */
    @Test
    fun theIconSitsInFrontOfTheTitleOfItsOption() {
        listOf("pickValue-1-main__fresh", "pickValue-1-second__filled").forEach { id ->
            val ctx = HomeFieldChecks.measuredByLength(ScreenFixtures.line(en, id).ctx(), 20.0)
            val options = ValuePickerScreen.build(ctx).elements.filterIsInstance<Option>()
            assertTrue(options.all { it.variant == OptionVariant.VALUE })
            assertTrue(id, options.any { it.rect.h > 88 })
            options.filter { it.id.id != "none" }.forEach { option ->
                val lead = option.lead as IconLeads
                assertEquals("${option.id.id}.lead", lead.id.id)
                assertEquals(option.rect.x + 20, lead.rect.x, 0.0)
                assertEquals(option.rect.y + floor((option.rect.h - 38) / 2), lead.rect.y, 0.0)
                assertEquals(38.0, lead.rect.w, 0.0)
                assertEquals(38.0, lead.rect.h, 0.0)
            }
            options.singleOrNull { it.id.id == "none" }?.let { assertNull(it.lead) }
        }
    }

    /** A second value picked for an empty cup is stored; the cup stays empty. */
    @Test
    fun aSecondValuePickedForAnEmptyCupIsStored() {
        val line = ScreenFixtures.line(en, "pickValue-1-second__filled")
        val route = Route(ScreenId.PICK_VALUE, Slot(5), PickRole.SECOND)
        val editor = FakeEditor(line.ui)
        val ctx = line.ctx(editor, route)
        val frame = ValuePickerScreen.build(ctx)
        assertEquals("none", frame.start?.id)
        assertTrue((frame.elements.single { it.id.id == "none" } as Option).selected)
        assertEquals(ctx.texts.selected, frame.stops.single { it.id.id == "none" }.spoken.state)
        val stop = frame.stops.single { it.id.id == "v-2-0" }
        assertEquals(1, stop.press(line.ctx(editor, route))?.pop)
        assertEquals(FieldConfig(second = ValueIds.HEART_RATE), editor.ui.fields[4])
    }

    /** Zones fill the second value only: the main value's page has none of them. */
    @Test
    fun zonesAreOfferedForTheSecondValueOnly() {
        val zones = setOf("HR zone", "Power zone")
        val main = build("pickValue-1-main__fresh").elements.filterIsInstance<Option>()
        val second = build("pickValue-1-second__filled").elements.filterIsInstance<Option>()
        assertTrue(main.none { it.name in zones })
        assertEquals(zones, second.map { it.name }.filter { it in zones }.toSet())
    }

    // Zone detail (KE-202).

    /** Picks [zone] on the page of Blend 1, which is [field] in [layout], and stays there. */
    private inner class ZonePage(
        field: FieldConfig,
        layout: Layout = Layout.HEADER,
        private val slot: Slot = Slot(1),
    ) {
        private val line = ScreenFixtures.line(en, "pickValue-1-second__filled")
        private val route = Route(ScreenId.PICK_VALUE, slot, PickRole.SECOND)
        val before = line.ui.withBlend1(field).run { copy(style = style.copy(layout = layout)) }
        val editor = FakeEditor(before)
        val config: FieldConfig get() = editor.ui.fields[slot.n - 1]
        private val ctx: BuildCtx get() = HomeFieldChecks.measuredByLength(line.ctx(editor, route))
        val frame: ScreenFrame<BuildCtx> get() = ValuePickerScreen.build(ctx)
        val ids: List<String> get() = frame.elements.map { it.id.id }

        /** The row of the value [name], also where more than one group lists it. */
        fun stopOf(name: String): String = frame.elements.filterIsInstance<Option>()
            .first { it.name == name }.id.id

        fun press(id: String): Outcome? = frame.stops.single { it.id.id == id }.press(ctx)

        /** The page after a tap on the value [name], which stood [at] px down the screen. */
        fun tapped(name: String, at: Int): ShellFrame<BuildCtx> {
            val y = frame.elements.first { it.id.id == stopOf(name) }.rect.y.toInt()
            val from = ShellState(listOf(Entry(route, scroll = maxOf(0, y - at))))
            val engine = ShellEngine<BuildCtx>(ScreenRegistry { ValuePickerScreen })
            return engine.reduce(from, ShellEvent.Tap(StopId(stopOf(name))), { entry, root ->
                HomeFieldChecks.measuredByLength(
                    line.ctx(editor, entry.route as Route, entry.view, root),
                )
            }).frame
        }

        val strip: Segmented
            get() = frame.elements.single { it.id.id == "seg-zoneDetail" } as Segmented
    }

    /** A zone just picked is stored with nothing beside it, and the page stays to ask. */
    @Test
    fun aZoneJustPickedStartsWithNoneAndThePageStays() {
        val zones = listOf("HR zone" to ValueIds.HR_ZONE, "Power zone" to ValueIds.POWER_ZONE)
        for ((name, id) in zones) {
            val page = ZonePage(FieldConfig(ValueIds.SPEED, zoneDetail = ZoneDetail.BOTH))
            assertTrue(page.ids.none { it in DETAIL })
            val picked = Outcome(focus = StopId("zoneDetail"), scroll = 0)
            assertEquals(picked, page.press(page.stopOf(name)))
            assertEquals(FieldConfig(ValueIds.SPEED, id), page.config)
            assertEquals(ZoneDetail.NONE, page.config.zoneDetail)
            // Right under the zone, before the next value.
            val at = page.ids.indexOf(page.stopOf(name))
            assertEquals(DETAIL, page.ids.filter { it in DETAIL })
            assertTrue(page.ids.indexOf("zdEx") > at)
            assertEquals("the zone picked now goes back", 1, page.press(page.stopOf(name))?.pop)
        }
    }

    /**
     * Wherever a zone is tapped, the zone and all that opens under it are on the screen after it,
     * also when the other zone was picked and closes above or below.
     */
    @Test
    fun aZoneJustPickedIsOnTheScreenWithItsDetail() {
        val zones = mapOf("HR zone" to ValueIds.HR_ZONE, "Power zone" to ValueIds.POWER_ZONE)
        for (name in zones.keys) for (at in listOf(130, 350, 590)) {
            for (before in listOf(null, ValueIds.CADENCE) + (zones - name).values) {
                val page = ZonePage(FieldConfig(ValueIds.SPEED, before))
                val shown = page.tapped(name, at)
                val case = "$name at $at after ${before?.value}"
                assertEquals(case, zones[name], page.config.second)
                assertEquals(case, StopId("zoneDetail"), shown.focus)
                val top = shown.screen.topInset ?: EngineDims.BAR_H
                for (id in listOf(page.stopOf(name)) + DETAIL) {
                    val rect = shown.screen.elements.single { it.id.id == id }.rect
                    val y = rect.y - shown.scroll
                    assertTrue("$case: $id at $y", y >= top && y + rect.h <= Dims.PILL_Y)
                }
            }
        }
    }

    /** Header has four choices, Baseline no Both, and each is the Blend's alone. */
    @Test
    fun theChoicesOfTheStripAreThoseOfTheLayout() {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val names = listOf("None", "Tenths", "Meter", "Both")
        for ((layout, words) in mapOf(Layout.HEADER to names, Layout.BASELINE to names.take(3))) {
            val page = ZonePage(zone, layout)
            assertEquals(words, page.strip.options)
            for ((k, detail) in ZoneDetail.entries.take(words.size).withIndex()) {
                assertNull(page.press("zoneDetail-$k"))
                assertEquals(page.before.withBlend1(zone.copy(zoneDetail = detail)), page.editor.ui)
            }
        }
        // The layout of the Blend's own style decides, not that of all Blends (KE-199).
        val own = zone.copy(style = StylePatch(layout = Layout.BASELINE))
        assertEquals(names.take(3), ZonePage(own).strip.options)
    }

    /** The example over the strip is the Blend, with what the strip says. */
    @Test
    fun theExampleOfZoneDetailFollowsTheStrip() {
        for (detail in ZoneDetail.entries) {
            val field = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE, zoneDetail = detail)
            val panel = ZonePage(field).frame.elements.single { it.id.id == "zdEx" } as Panel
            val shot = (panel.inner as Field).shot
            val zone = (shot.content as FieldContent.Values).second as Second.Zone
            assertEquals("$detail", detail.tenths, zone.tenth != null)
            assertEquals("$detail", detail.meter, shot.style.zoneMeter)
        }
    }

    /** Both stays stored through Baseline, which shows Tenths, and comes back with Header. */
    @Test
    fun bothShowsAsTenthsOnBaselineAndStaysStored() {
        val field = FieldConfig(
            ValueIds.HEART_RATE, ValueIds.HR_ZONE, zoneDetail = ZoneDetail.BOTH,
        )
        val page = ZonePage(field, Layout.BASELINE)
        assertEquals(1, page.strip.selected)
        page.press("zoneDetail-1")
        assertEquals("a press on the choice shown writes nothing", page.before, page.editor.ui)
        page.press("zoneDetail-2")
        assertEquals(ZoneDetail.METER, page.config.zoneDetail)
    }

    /** No Zone detail without a zone, beside the main value, or on a page of no zone picked. */
    @Test
    fun onlyAPickedZoneHasAZoneDetail() {
        val none = ZonePage(FieldConfig(ValueIds.SPEED, ValueIds.CADENCE))
        assertTrue(none.ids.none { it in DETAIL })
        // An empty Blend has the choice and no example of itself.
        val empty = ZonePage(FieldConfig(second = ValueIds.HR_ZONE))
        assertEquals(DETAIL - "zdEx", empty.ids.filter { it in DETAIL })
    }

    // The same page for a card of a specialty field (KE-201).

    /** Picks for the middle card of specialty field 1, whose middle card is [field]. */
    private inner class CardPage(field: FieldConfig, layout: Layout = Layout.HEADER) {
        private val line = ScreenFixtures.line(en, "pickValue-1-second__filled")
        private val place = SpecialSlot(1)
        private val route =
            Route(ScreenId.PICK_VALUE, role = PickRole.SECOND, special = place, card = 1)
        private val beside = FieldConfig(ValueIds.SPEED)
        val before = line.ui.copy(style = line.ui.style.copy(layout = layout)).let { ui ->
            val trio = SpecialConfig(SpecialIds.TRIO, listOf(beside, field, beside))
            ui.copy(specials = listOf(trio) + ui.specials.drop(1))
        }
        val editor = FakeEditor(before)
        val cards: List<FieldConfig> get() = editor.ui.specials[0].cards
        private val ctx: BuildCtx get() = HomeFieldChecks.measuredByLength(line.ctx(editor, route))
        val frame: ScreenFrame<BuildCtx> get() = ValuePickerScreen.build(ctx)
        val strip: Segmented
            get() = frame.elements.single { it.id.id == "seg-zoneDetail" } as Segmented

        fun press(id: String): Outcome? = frame.stops.single { it.id.id == id }.press(ctx)

        fun stopOf(name: String): String = frame.elements.filterIsInstance<Option>()
            .first { it.name == name }.id.id
    }

    /** A card has no room for both: the same three choices in every style, each its own. */
    @Test
    fun aCardOffersNoneTenthsAndMeter() {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        for (layout in Layout.entries) {
            val page = CardPage(zone, layout)
            assertEquals(listOf("None", "Tenths", "Meter"), page.strip.options)
            for ((k, detail) in ZoneDetail.entries.take(3).withIndex()) {
                assertNull(page.press("zoneDetail-$k"))
                assertEquals(k, page.strip.selected)
                assertEquals(zone.copy(zoneDetail = detail), page.cards[1])
                assertEquals("the others stay", page.before.specials[0].cards[0], page.cards[0])
            }
            assertEquals("no Blend changes", page.before.fields, page.editor.ui.fields)
        }
        val both = CardPage(zone.copy(zoneDetail = ZoneDetail.BOTH))
        assertEquals("shown as its tenths", 1, both.strip.selected)
    }

    /** A zone just picked for a card asks the same: the page stays, with nothing beside it. */
    @Test
    fun aZoneJustPickedForACardOpensItsDetail() {
        val page = CardPage(FieldConfig(ValueIds.POWER, zoneDetail = ZoneDetail.METER))
        val picked = Outcome(focus = StopId("zoneDetail"), scroll = 0)
        assertEquals(picked, page.press(page.stopOf("Power zone")))
        assertEquals(FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE), page.cards[1])
        assertEquals(1, page.press(page.stopOf("Power zone"))?.pop)
    }

    /** The example over the strip is that card alone, as high as a Blend's field. */
    @Test
    fun theExampleOfACardIsTheCard() {
        for (detail in ZoneDetail.entries) {
            val field = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE, zoneDetail = detail)
            val panel = CardPage(field).frame.elements.single { it.id.id == "zdEx" } as Panel
            val inner = panel.inner as Field
            assertEquals(1, inner.shot.card)
            assertEquals(PreviewCell.H * Dims.EXAMPLE_SCALE, inner.rect.h, 0.01)
            assertEquals(SpecialCell.CARD_W * inner.scale, inner.rect.w, 0.01)
            assertTrue(inner.rect.y >= panel.rect.y)
            val content = inner.shot.content as FieldContent.Cards
            val zone = content.cards[1].second as Second.Zone
            assertEquals("$detail", detail.tenths, zone.tenth != null)
            assertEquals("$detail", detail == ZoneDetail.METER, 1 in content.meters)
            val number = if (detail.tenths) "Z${zone.n}.${zone.tenth}" else "Z${zone.n}"
            assertTrue("$detail ${panel.spoken}", number in panel.spoken.toString())
        }
    }

    /** The first chip shows every value that switches, under the bands of their groups. */
    @Test
    fun theFilterAutoSwitchShowsItsValuesUnderTheirBands() {
        for (role in listOf("main", "second")) {
            val frame = build("pickValue-1-${role}__auto_filter")
            val list = frame.elements.filter { it is Option || it is Row }
            assertEquals(
                listOf(
                    "h4", "v-4-0", "h6", "v-6-0", "v-6-1", "h7", "v-7-0", "v-7-1", "v-7-2",
                ),
                list.map { it.id.id },
            )
            val options = list.filterIsInstance<Option>()
            assertEquals(
                listOf(
                    "Climb\u00A0/ descend to destination", "Sunset\u00A0/ sunrise",
                    "To sunset\u00A0/ sunrise", "To POI\u00A0/ destination",
                    "Climb\u00A0/ descend to POI\u00A0/ destination",
                    "Climb\u00A0/ descend to POI",
                ),
                options.map { it.name },
            )
            assertTrue(options.all { it.tag?.text == "Auto-switch" })
            val spoken = frame.stops.single { it.id.id == "v-6-0" }.spoken.label
            assertTrue(spoken, "Sunset\u00A0/ sunrise, Auto-switch" in spoken)
        }
    }

    /** ● on the first chip goes to the first value it shows, as on any other chip. */
    @Test
    fun theFilterAutoSwitchOpensOnItsFirstValue() {
        val line = ScreenFixtures.line(en, "pickValue-1-main__fresh")
        for (filter in listOf(null, GroupIds.SPEED.value)) {
            val ctx = line.ctx(view = ViewState(filter))
            val chip = ValuePickerScreen.build(ctx).stops.single { it.id.id == "ca" }
            val outcome = checkNotNull(chip.press(ctx))
            assertEquals("auto_switch", outcome.view?.filter)
            assertEquals("v-4-0", outcome.focus?.id)
        }
    }

    /** Only the values that switch have the tag, each in front of its two sides. */
    @Test
    fun theTagIsOnTheValuesThatSwitchAlone() {
        val options = build("pickValue-1-main__fresh").elements.filterIsInstance<Option>()
        assertEquals(
            listOf("v-4-7", "v-6-4", "v-6-5", "v-7-0", "v-7-7", "v-7-8"),
            options.filter { it.tag != null }.map { it.id.id },
        )
    }

    /**
     * Beside an auto-switch value its two sides are taken, and beside one of them the auto-switch
     * value is: the field would show one number twice.
     */
    @Test
    fun anAutoSwitchValueAndItsTwoSidesAreNotOneField() {
        val sun = setOf("Sunset\u00A0/ sunrise", "Sunset", "Sunrise")
        val cases = listOf(
            ValueIds.DOPPIO_AUTO_SUN to sun,
            ValueIds.SUNRISE to setOf("Sunset\u00A0/ sunrise", "Sunrise"),
            ValueIds.SPEED to setOf("Speed"),
        )
        for ((main, taken) in cases) {
            val line = ScreenFixtures.line(en, "pickValue-1-second__filled")
            val editor = FakeEditor(line.ui.withBlend1(FieldConfig(main)))
            val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor, line.route))
            val frame = ValuePickerScreen.build(ctx)
            val off = frame.elements.filterIsInstance<Option>().filter { !it.enabled }
            assertEquals("$main", taken, off.map { it.name }.toSet())
            val stop = frame.stops.single { it.id.id == off.last().id.id }
            assertEquals("it stays", 0, stop.press(ctx)?.pop ?: 0)
            assertEquals("nothing is stored", FieldConfig(main), editor.ui.fields[0])
        }
    }

    /** A value taken through its partner names the value the field has, not itself. */
    @Test
    fun aValueTakenThroughItsPartnerNamesTheOneTheFieldHas() {
        val line = ScreenFixtures.line(en, "pickValue-1-second__filled")
        val main = FieldConfig(ValueIds.DESCENT_REMAINING)
        val editor = FakeEditor(line.ui.withBlend1(main))
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor, line.route))
        val frame = ValuePickerScreen.build(ctx)
        val off = frame.elements.filterIsInstance<Option>().filter { !it.enabled }
        val (auto, itself) = off
        assertEquals("Climb\u00A0/ descend to destination", auto.name)
        assertEquals("Already on the field: Descent remaining", auto.sub.joinToString(" "))
        assertEquals("Already the main value", itself.sub.joinToString(" "))
        val stop = frame.stops.single { it.id.id == auto.id.id }
        val state = "unavailable, already on the field: Descent remaining"
        assertEquals(state, stop.spoken.state)
        val said = Said(
            StringIds.SAID_UNAVAILABLE_IN_FIELD,
            listOf(Arg.Value(ValueIds.DOPPIO_AUTO_CLIMB_LEFT), Arg.Value(main.main!!)),
        )
        assertEquals(said, stop.press(ctx)?.say)
    }

    /** A zone's sample is in the field names' language: English under Polish or Ukrainian. */
    @Test
    fun aZoneSampleIsInTheLanguageOfTheFieldNames() {
        val english = StringTables.fieldNames(en).zoneWord
        listOf(Lang("pl"), Lang("uk")).forEach { lang ->
            assertNotEquals(english, StringTables.fieldNames(lang).zoneWord)
            val line = ScreenFixtures.line(lang, "pickValue-1-main__fields_en")
            val ctx = line.ctx(route = line.route.copy(role = PickRole.SECOND))
            val options = ValuePickerScreen.build(ctx).elements.filterIsInstance<Option>()
            val zones = ctx.catalogue.groups
                .flatMap { ctx.catalogue.inGroup(it.id, PickRole.SECOND) }
                .filter { it.sample is Sample.Zone }
            assertEquals(2, zones.size)
            zones.forEach { value ->
                val option = options.single { it.name == ctx.valueNames[value.name] }
                val n = (value.sample as Sample.Zone).n
                assertEquals(line.where, listOf("$english $n"), option.sub)
            }
        }
    }

    /**
     * A clock's sample is what its field shows: in 12 hours on a Karoo set to them, as it is in 24
     * hours. Each is one short text, so its widths are made up: no line measured the 12-hour form.
     */
    @Test
    fun aClockSampleFollowsTheKaroosClock() {
        val line = ScreenFixtures.line(en, "pickValue-1-main__fresh")
        listOf(true, false).forEach { clock24h ->
            val ctx = with(line.ctx()) {
                BuildCtx(
                    ui, route, view, t, valueNames, names, TenPx, fieldProbe, catalogue,
                    env.copy(clock24h = clock24h), root, editor, texts,
                )
            }
            val options = ValuePickerScreen.build(ctx).elements.filterIsInstance<Option>()
            val clocks = ctx.catalogue.groups
                .flatMap { ctx.catalogue.inGroup(it.id, PickRole.MAIN) }
                .filter { it.format == FormatId.CLOCK }
                .distinct()
            assertTrue("no clock value", clocks.size > 1)
            clocks.forEach { value ->
                val sample = Formatter.clockText((value.sample as Sample.Text).text, clock24h)
                val shown = options.filter { it.name == ctx.valueNames[value.name] }
                assertTrue(value.id.value, shown.isNotEmpty())
                shown.forEach { assertEquals(value.id.value, listOf(sample), it.sub) }
            }
            val sunset = ctx.valueNames[checkNotNull(ctx.catalogue.byId(ValueIds.SUNSET)).name]
            val expected = if (clock24h) "19:42" else "7:42"
            assertEquals(expected, options.first { it.name == sunset }.sub.single())
        }
    }

    private companion object {
        /** What Zone detail adds under the zone that is picked, in its order. */
        val DETAIL = listOf("zdEx", "l-zoneDetail", "d-zoneDetail", "seg-zoneDetail")
    }

    /** 10 px a character: a width for every text. */
    private object TenPx : TextMeasure {
        override fun width(text: String, style: TextStyle): Double = text.length * 10.0
    }

    private fun build(id: String): ScreenFrame<BuildCtx> =
        ValuePickerScreen.build(ScreenFixtures.line(en, id).ctx())

    private fun UiState.withBlend1(field: FieldConfig) =
        copy(fields = fields.mapIndexed { i, it -> if (i == 0) field else it })

    /** An option's title as one text: its lines joined at the spaces they were split at. */
    private val Option.name: String get() = title.joinToString(" ")
}

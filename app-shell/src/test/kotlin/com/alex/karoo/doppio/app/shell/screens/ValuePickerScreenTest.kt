package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.BaselineIconIds
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.Route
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
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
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
            listOf("v-5-0", "h7", "v-7-0", "v-7-1", "h10", "v-10-0", "v-10-1"),
            list.map { it.id.id },
        )
        assertEquals(
            listOf("Distance", "To destination", "To POI", "Lap distance", "Last lap distance"),
            list.filterIsInstance<Option>().map { it.name },
        )
        val bands = list.filterIsInstance<Row>()
        assertTrue(bands.all { it.kind == RowKind.SECTION && it.open == null })
        val groups = line.ctx().catalogue.groups
        assertEquals(listOf(groups[7], groups[10]).map { it.iconSlot.ref() }, bands.map { it.icon })
        assertEquals(listOf("2 values", "2 values"), bands.map { it.count })
        assertEquals(
            listOf("Navigation, 2 values", "Lap, 2 values"),
            bands.map { it.spoken?.label },
        )
        val stops = frame.stops.filterNot { it.inStrip }.map { it.id.id }
        assertEquals(listOf("v-5-0", "v-7-0", "v-7-1", "v-10-0", "v-10-1"), stops)
        val spoken = frame.stops.single { it.id.id == "v-10-1" }.spoken
        assertEquals("option 2 of 2, Lap", spoken.position)
        assertNull(list.firstOrNull { it.id.id == "note" })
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

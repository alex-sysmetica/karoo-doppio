package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.catalogue.HouseBlend
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureMiss
import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.Walk
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.engine.ShellEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `blends` against its fixture lines in every recorded state and language, the walks that
 * show it, and what no line holds. Skips without the fixtures.
 */
class BlendsScreenTest {
    private val en = Lang("en")

    @Test
    fun everyLineOfBlendsEqualsThePage() {
        val lines = ScreenParity.check(ScreenId.BLENDS)
        println("blends: $lines fixture lines equal the page")
    }

    /** `tabs` stays on `blends`; `blends` starts on `field`, which shows its fixture lines. */
    @Test
    fun theWalksThroughBlendsPass() {
        val walks = ScreenFixtures.walks.filter { it.name in setOf("tabs", "blends") }
        assertEquals(ScreenFixtures.langs.size * 2, walks.size)
        val differences = walks.mapNotNull { replayOn(it, mapOf(ScreenId.BLENDS to BlendsScreen)) }
        println("blends: ${walks.size} walks replayed over the real screen")
        assertTrue(differences.joinToString("\n"), differences.isEmpty())
    }

    @Test
    fun thePageOpensCentredUnderTheChips() {
        val line = ScreenFixtures.line(en, "blends-1__filled")
        val frame = BlendsScreen.build(line.ctx())
        assertTrue(frame.centreStart)
        assertEquals(150, frame.topInset)
        assertEquals("b0", frame.start?.id)
    }

    /** The card of the pair the Blend holds is the one selected, wherever it is in the list. */
    @Test
    fun theCardOfTheStoredPairIsSelectedAndKept() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val pair = FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)
        val ui = line.ui.copy(
            fields = line.ui.fields.mapIndexed { i, field -> if (i == 3) pair else field },
        )
        val editor = FakeEditor(ui)
        val route = Route(ScreenId.BLENDS, Slot(4))
        val k = line.ctx().catalogue.blends
            .indexOfFirst { it.main == pair.main && it.second == pair.second }
        assertTrue("not a card after the first: $k", k > 0)
        val frame = BlendsScreen.build(line.ctx(editor, route))
        val selected = frame.elements.filterIsInstance<FieldCard>().filter { it.selected }
        assertEquals(listOf("b$k"), selected.map { it.id.id })
        assertEquals("b$k", frame.start?.id)
        val outcome = frame.stops.single { it.id.id == "b$k" }.press(line.ctx(editor, route))
        assertEquals(1, outcome?.pop)
        val args = listOf(
            Arg.Value(ValueIds.HEART_RATE),
            Arg.Value(ValueIds.AVERAGE_HR),
            Arg.Num(4),
        )
        assertEquals(Said(StringIds.SAID_KEPT, args), outcome?.say)
        assertEquals(ui, editor.ui)
    }

    /** The icons of the chips and the headers are no fact of a line. POI's chip is `cat_poi`. */
    @Test
    fun theChipsAndHeadersCarryTheIconsOfTheirCategories() {
        val ctx = ScreenFixtures.line(en, "blends-1__fresh").ctx()
        val categories = ctx.catalogue.blendCategories
        val elements = BlendsScreen.build(ctx).elements
        assertPickerIcons(elements, categories, ctx.catalogue.blendFilters)
        assertEquals(6, categories.indexOfFirst { it.id == GroupIds.POI })
        assertEquals(IconRef("cat_poi"), (elements.single { it.id.id == "c6" } as Chip).slot)
        assertEquals(IconRef("cat_poi"), (elements.single { it.id.id == "h6" } as Row).icon)
    }

    /** The preview's width and the chevron are no fact of a line. */
    @Test
    fun everyCardShowsItsBlendInAPreviewOf174WithAChevron() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val cards = BlendsScreen.build(line.ctx()).elements.filterIsInstance<FieldCard>()
        assertEquals(57, cards.size)
        assertTrue(cards.all { it.previewW == 174 && it.chevron })
        assertEquals((0..56).map { "b$it" }, cards.map { it.id.id })
    }

    /** A card keeps its place in the whole list while a filter shows one category. */
    @Test
    fun aFilteredCategoryKeepsTheIdsOfTheWholeList() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val view = ViewState(filter = GroupIds.TRIP.value)
        val frame = BlendsScreen.build(line.ctx(view = view))
        val cards = frame.elements.filterIsInstance<FieldCard>().map { it.id.id }
        assertEquals(listOf("b29", "b30"), cards)
        assertEquals("cx", frame.start?.id)
    }

    /**
     * The blends with a value nobody could try have its tag (KE-240), and the sentence that says
     * why stands in front of the first of them. It is no stop, and the header does not count it.
     */
    @Test
    fun aBlendWithAnUntestedValueSaysSo() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val ctx = line.ctx()
        val frame = BlendsScreen.build(ctx)
        val tagged = frame.elements.filterIsInstance<FieldCard>()
            .filter { FieldTag.UNTESTED.below(ctx) in it.tags }
        assertEquals(listOf("b51", "b52", "b53"), tagged.map { it.id.id })
        val note = frame.elements.filterIsInstance<Text>().single { "untested" in it.id.id }
        assertEquals(ctx.t[StringIds.UNTESTED_NOTE], note.lines.joinToString(" "))
        val b51 = frame.elements.indexOfFirst { it.id.id == "b51" }
        assertEquals(b51 - 1, frame.elements.indexOf(note))
        assertTrue(frame.stops.none { it.element == note.id })
        val header = frame.elements.filterIsInstance<Row>()
            .single { it.icon == IconRef("cat_temperature") }
        assertEquals("9 blends", header.count)
        val spoken = frame.stops.single { it.id.id == "b51" }.spoken.label
        assertTrue(spoken, "Core temperature, Untested" in spoken)
    }

    /** The first chip shows the blends that switch by themselves, each category under its band. */
    @Test
    fun theFilterAutoSwitchShowsTheSevenBlends() {
        val line = ScreenFixtures.line(en, "blends-1__auto_filter")
        val ctx = line.ctx()
        val frame = BlendsScreen.build(ctx)
        val cards = frame.elements.filterIsInstance<FieldCard>()
        assertEquals(
            listOf("b17", "b18", "b31", "b34", "b35", "b42", "b43"),
            cards.map { it.id.id },
        )
        assertTrue(cards.all { it.tags == listOf(FieldTag.AUTO_SWITCH.below(ctx)) })
        val picked = frame.elements.filterIsInstance<Chip>().filter { it.picked }
        assertEquals(listOf("ca"), picked.map { it.id.id })
        val bands = frame.elements.filterIsInstance<Row>()
        val names = ctx.catalogue.blendCategories
            .filter { group -> ctx.catalogue.blends.any { it.category == group.id && auto(it) } }
        assertEquals(names.map { it.iconSlot.ref() }, bands.map { it.icon })
        assertTrue(bands.all { it.open == null })
        val spoken = frame.stops.single { it.id.id == "b42" }.spoken.label
        assertTrue(spoken, "Sunset\u00A0/ sunrise, Auto-switch" in spoken)
        val all = BlendsScreen.build(ScreenFixtures.line(en, "blends-1__auto").ctx())
        val auto = FieldTag.AUTO_SWITCH.below(ctx)
        assertEquals(7, all.elements.filterIsInstance<FieldCard>().count { auto in it.tags })
    }

    /**
     * The last two chips show the blends with a value of that picker group, each category under its
     * band. No blend has one of them as its category, so neither has a section without a filter.
     */
    @Test
    fun theFiltersWorkoutAndLapShowTheirBlends() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val plain = BlendsScreen.build(line.ctx())
        val expected = listOf(
            Triple("c10", GroupIds.WORKOUT, listOf("h1", "b10", "h2", "b14", "h7", "b44")),
            Triple(
                "c11",
                GroupIds.LAP,
                listOf(
                    "h0", "b1", "b2", "h1", "b7", "b8", "h2", "b13", "h3", "b16",
                    "h7", "b38", "b39",
                ),
            ),
        )
        for ((chip, group, list) in expected) {
            val outcome = checkNotNull(plain.stops.single { it.id.id == chip }.press(line.ctx()))
            assertEquals(group.value, outcome.view?.filter)
            assertEquals("its first card", list[1], outcome.focus?.id)
            val frame = BlendsScreen.build(line.ctx(view = checkNotNull(outcome.view)))
            val shown = frame.elements.filter { it is FieldCard || it is Row }
            assertEquals(list, shown.map { it.id.id })
            assertTrue(shown.filterIsInstance<Row>().all { it.open == null })
            val picked = frame.elements.filterIsInstance<Chip>().filter { it.picked }
            assertEquals(listOf(chip), picked.map { it.id.id })
        }
        assertEquals("no section of their own", 10, plain.elements.count { it is Row })
    }

    private fun auto(blend: HouseBlend) =
        listOf(blend.main, blend.second).any { it.value.startsWith("doppio:AUTO_") }

    /** Pouring changes the two values only: what ● on the Blend does and its own style stay. */
    @Test
    fun pouringABlendKeepsTheTapAndTheStyleOfTheBlend() {
        val line = ScreenFixtures.line(en, "blends-1__filled")
        val tap = TapId("lap")
        val patch = StylePatch(layout = Layout.HEADER)
        val start = line.ui.copy(
            fields = line.ui.fields.mapIndexed { i, field ->
                if (i == 0) field.copy(tap = tap, style = patch) else field
            },
        )
        val editor = FakeEditor(start)
        val stop = BlendsScreen.build(line.ctx(editor)).stops.single { it.id.id == "b1" }
        assertEquals(1, stop.press(line.ctx(editor))?.pop)
        assertEquals(
            FieldConfig(ValueIds.AVERAGE_SPEED_LAP, ValueIds.AVERAGE_SPEED, tap, style = patch),
            editor.ui.fields[0],
        )
        assertEquals(start.fields.drop(1), editor.ui.fields.drop(1))
    }

    /** The zone on a card looks as in the style the pick will have (KE-206): that of the Blend. */
    @Test
    fun aZoneOnACardHasTheLookOfTheBlendsStyle() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        for (all in ZoneLook.entries) for (own in ZoneLook.entries) {
            val ui = line.ui.copy(
                fields = listOf(FieldConfig(style = StylePatch(zoneLook = own))) +
                    line.ui.fields.drop(1),
                style = line.ui.style.copy(zoneLook = all),
            )
            val shots = BlendsScreen.build(line.ctx(FakeEditor(ui))).elements
                .filterIsInstance<FieldCard>().map { it.field }
            val zones = shots.mapNotNull { shot ->
                ((shot.content as FieldContent.Values).second as? Second.Zone)?.let { shot to it }
            }
            assertTrue(zones.isNotEmpty())
            for ((shot, zone) in zones) {
                assertEquals(own != ZoneLook.TEXT, zone.tenth != null)
                assertEquals(own == ZoneLook.BAR, shot.style.zoneBar)
            }
        }
    }

    /** A pour writes the Blend of the route and no other. */
    @Test
    fun thePageFillsTheBlendOfItsRoute() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val editor = FakeEditor(line.ui)
        val route = Route(ScreenId.BLENDS, Slot(4))
        val stop = BlendsScreen.build(line.ctx(editor, route)).stops.single { it.id.id == "b0" }
        val outcome: Outcome? = stop.press(line.ctx(editor, route))
        assertEquals(FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED), editor.ui.fields[3])
        assertEquals(line.ui.fields.take(3), editor.ui.fields.take(3))
        assertEquals(1, outcome?.pop)
    }
}

/**
 * Replays [walk] through the engine with the [real] screens; every other page shows its fixture
 * lines. Returns the first step whose frame is not the recorded one, `null` when none differs.
 */
internal fun replayOn(walk: Walk, real: Map<ScreenId, Screen<BuildCtx>>): String? {
    val fixture = FixtureWalk(walk)
    val engine = ShellEngine(
        ScreenRegistry<BuildCtx> { route ->
            real[(route as Route).screen] ?: Screens.screen(route)
        },
    )
    var state = fixture.start
    walk.steps.forEachIndexed { i, step ->
        fixture.step = i
        val at = "${walk.where}, step ${i + 1} (${step.event})"
        val reduced = try {
            engine.reduce(state, step.event, fixture::ctx)
        } catch (e: FixtureMiss) {
            return "$at: ${e.message}"
        } catch (e: RuntimeException) {
            return "$at: threw $e"
        }
        val got = fixture.frameOf(reduced)
        if (got != step.frame) return "$at: expected ${step.frame}, got $got"
        state = reduced.state
    }
    return null
}

/**
 * Asserts that chip `c<k>` and header `h<k>` of a category picker without a filter carry the icon
 * of [categories] `k`, for every `k`. The filter Auto-switch is the first chip and has no header,
 * nor have the chips of [filters] after the categories.
 */
internal fun assertPickerIcons(
    elements: List<Element>,
    categories: List<GroupDef>,
    filters: List<GroupDef> = emptyList(),
) {
    val icons = categories.map { it.iconSlot.ref() }
    val all = icons + filters.map { it.iconSlot.ref() }
    val (auto, chips) = elements.filterIsInstance<Chip>().filterNot { it.isClear }
        .partition { it.id.id == "ca" }
    assertEquals(listOf(IconRef("cat_auto_switch")), auto.map { it.slot })
    assertEquals(all.indices.map { "c$it" }, chips.map { it.id.id })
    assertEquals(all, chips.map { it.slot })
    val headers = elements.filterIsInstance<Row>().filter { it.kind == RowKind.SECTION }
    assertEquals(icons.indices.map { "h$it" }, headers.map { it.id.id })
    assertEquals(icons, headers.map { it.icon })
}

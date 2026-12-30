package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.values.ZoneRides
import com.alex.karoo.doppio.app.shell.BarLoop
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureTextMeasure
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pages after the update to 1.1.0 (KE-214): the new ones against their fixture lines, the order
 * of all twelve, what ends them, and that no example of a field stores anything.
 */
class UpdatePagesTest {
    @Test
    fun theNewPagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(
            ScreenId.UPDATE_NEW, ScreenId.ZONES_NEW, ScreenId.SWITCH_NEW, ScreenId.CUSTOM_NEW,
            ScreenId.SPECIALS_NEW, ScreenId.HEART_RATE_NEW, ScreenId.POWER_NEW,
            ScreenId.ZONE_BAR_NEW, ScreenId.TRIO_NEW,
        )
        println("the pages after an update: $lines fixture lines equal")
    }

    /** One after the other; only the last goes Home, in the accent colour, and ends them. */
    @Test
    fun eachPageGoesOnToTheNextAndTheLastGoesHome() {
        UpdatePages.ALL.zipWithNext { page, following ->
            val (frame, ctx) = page(page)
            assertEquals(page.id, Outcome(go = Route(following)), frame.stop("next").press(ctx))
            assertNull(page.id, ctx.stored.state.updateSeen)
            val next = frame.element("next") as Pill
            assertEquals(page.id, MarkIds.NEXT to PillTone.ACTION, next.icon to next.tone)
        }
        val (frame, ctx) = page(UpdatePages.ALL.last())
        assertEquals(Outcome(reset = Route(ScreenId.HOME)), frame.stop("next").press(ctx))
        assertEquals(UpdatePages.VERSION, ctx.stored.state.updateSeen)
        val home = frame.element("next") as Pill
        assertEquals(MarkIds.HOME to PillTone.ACCENT, home.icon to home.tone)
    }

    /** The first page closes Doppio by its back pill, every other one goes back a page. */
    @Test
    fun thePagesHaveNoDotsAndGoBackAPage() {
        for (screen in UpdatePages.ALL) {
            val (frame, _) = page(screen)
            assertTrue(screen.id, frame.elements.none { it is Dots || it is VersionLabel })
            assertEquals(MarkIds.BACK, (frame.element("back") as Pill).icon)
            if (screen == ScreenId.UPDATE_NEW) continue
            val eyebrow = (frame.element("step") as Text).lines
            assertEquals(listOf("New in ${UpdatePages.VERSION}"), eyebrow)
        }
        val (first, ctx) = page(ScreenId.UPDATE_NEW, root = true)
        assertEquals(MarkIds.EXIT, (first.element("back") as Pill).icon)
        assertNull("◀ leaves Doppio, and the pages come again", first.onBack)
        assertNull(ctx.stored.state.updateSeen)
    }

    /** The pages about fields can be skipped, all of them at once; the last one goes Home. */
    @Test
    fun skipEndsThemFromThePagesAboutFields() {
        for (screen in UpdatePages.ALL) {
            val (frame, ctx) = page(screen)
            val skip = frame.stops.singleOrNull { it.id == StopId("skip") }
            assertEquals(screen.id, screen in FIELDS - ScreenId.TRIO_NEW, skip != null)
            if (skip == null) continue
            assertEquals(Outcome(reset = Route(ScreenId.HOME)), skip.press(ctx))
            assertEquals(UpdatePages.VERSION, ctx.stored.state.updateSeen)
            assertTrue(ctx.stored.state.voiceAsked)
        }
    }

    /** A picture, the version with the release's name in the rider's colour, and four lines. */
    @Test
    fun theFirstPageSaysWhatIsNew() {
        val (frame, _) = page(ScreenId.UPDATE_NEW)
        val notes = frame.element("notes") as Text
        assertEquals(listOf("1.1.0 • Mechanic notes"), notes.lines)
        assertTrue(notes.accent)
        val list = frame.elements.filterIsInstance<MarkText>()
        assertEquals(4, list.size)
        assertTrue(list.all { it.look == MarkLook.LIST && it.mark == MarkIds.TICK })
        assertTrue("the languages come last", list.last().lines.last().endsWith("languages"))
    }

    /** What a field shows before the switch and after it, in two rows with the arrows between. */
    @Test
    fun autoSwitchShowsBothSidesOfTwoPairs() {
        val (frame, _) = page(ScreenId.SWITCH_NEW)
        assertEquals(4, frame.elements.filterIsInstance<Field>().size)
        val marks = frame.elements.filterIsInstance<MarkText>().groupBy { it.look }
        assertEquals(2, marks.getValue(MarkLook.ALONE).size)
        val tag = marks.getValue(MarkLook.TAG).single()
        assertEquals(listOf("Auto-switch"), tag.lines)
        val note = frame.element("note").rect
        assertEquals("under the note that names it", note.y + note.h + 6, tag.rect.y, 0.0)
    }

    @Test
    fun theSpecialtyFieldsAreCardsAndNoStops() {
        val (frame, _) = page(ScreenId.SPECIALS_NEW)
        val cards = frame.elements.filterIsInstance<FieldCard>()
        assertEquals(listOf("c-heart_rate", "c-power", "c-trio"), cards.map { it.id.id })
        assertEquals(setOf("skip", "next"), frame.stops.map { it.id.id }.toSet())
    }

    /** Three fields in the rider's style and one that has its own, with the tag in its colour. */
    @Test
    fun oneFieldStandsOutInAnotherLayoutAndColour() {
        for (rider in listOf(ColourIds.KAROO, ColourIds.RASPBERRY, ColourIds.DOPPIO)) {
            for (layout in Layout.entries) {
                val style = StyleSettings(layout = layout, colour = rider)
                val (frame, _) = page(ScreenId.CUSTOM_NEW, style = style)
                val shots = frame.elements.filterIsInstance<Field>().map { it.shot }
                assertEquals(4, shots.size)
                val (own, shared) = shots.partition { it.style.layout != layout }
                assertEquals("$rider $layout", 1, own.size)
                val doppio = rider != ColourIds.DOPPIO
                val colour = if (doppio) ColourIds.DOPPIO else ColourIds.KAROO
                assertEquals(colour, own.single().palette.colour)
                assertTrue(shared.all { it.palette.colour == rider })
                val tag = frame.elements.filterIsInstance<MarkText>().single()
                assertEquals(MarkIds.PAINT to MarkLook.TAG, tag.mark to tag.look)
                assertEquals(listOf("Custom style"), tag.lines)
                assertEquals(colour.ref(), tag.colour)
            }
        }
    }

    /** The strip works on the examples alone: the rider's own style and places stay as they are. */
    @Test
    fun theStripOfHeartRateAndPowerChangesTheExamplesAndStoresNothing() {
        for ((screen, key) in listOf(ScreenId.HEART_RATE_NEW to "hr", ScreenId.POWER_NEW to "pw")) {
            val shots = Layout.entries.map { layout ->
                val k = layout.ordinal
                val (frame, ctx) = page(screen)
                val before = ctx.stored
                val press = frame.stop("$key-ly-$k").press(ctx)
                assertEquals(Outcome(view = ViewState(example = "$k")), press)
                assertEquals(before, ctx.stored)
                val (after, _) = page(screen, view = ViewState(example = "$k"))
                assertNull("the picked one has no word", after.stop("$key-ly-$k").pill)
                val fields = after.elements.filterIsInstance<Field>().map { it.shot }
                assertEquals(listOf(SpecialCell.KEY, PreviewCell.KEY), fields.map { it.cellKey })
                assertTrue(fields.all { it.style.layout == layout })
                fields
            }
            for (layout in Layout.entries) {
                val (fresh, _) = page(screen, style = StyleSettings(layout = layout))
                val shown = fresh.elements.filterIsInstance<Field>().map { it.shot.style.layout }
                assertEquals("the rider's own first", setOf(layout), shown.toSet())
            }
            assertEquals("each its own", 2, shots.toSet().size)
        }
    }

    /** Power shows its average over 3 seconds, as a new field does. */
    @Test
    fun powerIsOverThreeSeconds() {
        val (frame, _) = page(ScreenId.POWER_NEW)
        val said = frame.elements.filterIsInstance<Field>().map { it.shot.content }
        val new = Specialty.fresh(SpecialIds.POWER).cards.single().main
        assertEquals(ValueIds.SMOOTHED_3S_AVERAGE_POWER, new)
        assertEquals(1, said.toSet().size)
    }

    /** A pick on the page about the bar is the rider's own, as on Style, and the page stays. */
    @Test
    fun theZoneBarPageSetsTheStyleOfAllFields() {
        val picks = listOf<Pair<String, (StyleSettings) -> Boolean>>(
            "ab-1" to { it.averageBar },
            "zm-1" to { it.zoneMain },
            "zn-1" to { !it.zoneNumber },
            "bc-1" to { it.barInOneColour },
            "ow-1" to { it.over1000 },
        )
        for ((id, picked) in picks) {
            val (frame, ctx) = page(ScreenId.ZONE_BAR_NEW)
            assertFalse(id, picked(ctx.stored.style))
            val outcome = frame.stop(id).press(ctx)
            assertTrue(id, outcome == null || outcome == Outcome())
            assertTrue(id, picked(ctx.stored.style))
        }
        val (frame, _) = page(ScreenId.ZONE_BAR_NEW)
        assertEquals(setOf("skip", "next") + SETTINGS, frame.stops.map { it.id.id }.toSet())
    }

    /** Only what changes the bar in the rider's style, on the same conditions as on Style. */
    @Test
    fun theZoneBarPageLeavesOutWhatWouldChangeNothing() {
        fun ids(style: StyleSettings) =
            page(ScreenId.ZONE_BAR_NEW, style = style).first.stops.map { it.id.id }.toSet()
        val header = ids(StyleSettings(layout = Layout.HEADER))
        assertEquals(setOf("ow-0", "ow-1"), ids(StyleSettings()) - header)
        val one = ids(StyleSettings(zoneColours = ZoneColours.ONE))
        assertEquals(setOf("bc-0", "bc-1"), ids(StyleSettings()) - one)
    }

    /** The large bar rides through all seven zones while examples may move, and else stands. */
    @Test
    fun theLargeBarRidesThroughEveryZone() {
        val (frame, ctx) = page(ScreenId.ZONE_BAR_NEW)
        val row = (frame.element("zx") as ZoneRows).rows.single()
        assertEquals(ctx.env.animate, row.loop != null)
        val bar = row.bars.single()
        val ride = BarLoop(bar, ZoneRides.of(ZoneKind.POWER), frameMs = 100)
        val zones = ride.steps.indices.map { ride.frame(it).now.n }
        assertEquals((1..7).toSet(), zones.toSet())
        for (i in ride.steps.indices) {
            assertEquals(bar, ride.frame(i).copy(now = bar.now, through = null))
        }
    }

    /** The view of an id lives on from page to page, so a shared one would carry its ride along. */
    @Test
    fun noFieldHasTheIdOfAnotherPagesField() {
        val ids = UpdatePages.ALL.flatMap { screen ->
            page(screen).first.elements.filterIsInstance<Field>().map { it.id }
        }
        assertEquals(ids.size, ids.toSet().size)
    }

    /** The rider's own first place does not show through the examples. */
    @Test
    fun theExamplesAreTheSameWhateverTheRiderHas() {
        for (screen in FIELDS) {
            val line = ScreenFixtures.line(EN, "${screen.id}__fresh")
            val emptied = line.ui.copy(specials = line.ui.specials.map { SpecialConfig() })
            val own = Screens.screen(line.route).build(line.ctx(root = false))
            val none = Screens.screen(line.route).build(line.ctx(FakeEditor(emptied), root = false))
            assertEquals(screen.id, own.elements, none.elements)
        }
    }

    /**
     * On the recorded widths, in every language and both voices, by day and at night: the heading
     * takes one line, the version's line ends before Skip, everything else above the pills, and
     * nothing scrolls but the page about the zone bar.
     */
    @Test
    fun thePagesFitTheScreenInEveryLanguage() {
        val wrong = mutableListOf<String>()
        for (lang in ScreenFixtures.langs) {
            val measure = FixtureTextMeasure(lang)
            for (screen in UpdatePages.ALL) {
                for (state in listOf("fresh", "mechanic")) {
                    val line = ScreenFixtures.line(lang, "${screen.id}__$state")
                    val frame = Screens.screen(line.route).build(line.ctx(root = false))
                    val end = frame.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
                    val heading = (frame.element("h") as Text).lines
                    if (heading.size > 1) wrong += "${line.where}: $heading"
                    val eyebrow = frame.elements.find { it.id.id == "step" } as Text?
                    val skip = frame.elements.find { it.id.id == "skip" }
                    if (eyebrow != null && skip != null) {
                        val wide = measure.width(eyebrow.lines.single(), eyebrow.style)
                        val room = skip.rect.x - eyebrow.rect.x
                        if (wide > room - GAP) wrong += "${line.where}: $wide px in $room"
                    }
                    // The page about the bar is as long as its settings and scrolls (KE-214).
                    val long = screen == ScreenId.ZONE_BAR_NEW
                    assertEquals(line.where, long, frame.blursEdges)
                    if (long) continue
                    if (end > Dims.BOTTOM) wrong += "${line.where}: ends at $end"
                    if (frame.contentHeight != Dims.SCREEN_H) wrong += "${line.where}: scrolls"
                }
            }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    /** The page [screen] of a fresh record in English, on the recorded widths. */
    private fun page(
        screen: ScreenId,
        view: ViewState = ViewState(),
        root: Boolean = false,
        style: StyleSettings? = null,
    ): Pair<ScreenFrame<BuildCtx>, BuildCtx> {
        val line = ScreenFixtures.line(EN, "${screen.id}__fresh")
        val ui = line.ui.copy(style = style ?: line.ui.style)
        val ctx = line.ctx(FakeEditor(ui), view = view, root = root)
        return Screens.screen(line.route).build(ctx) to ctx
    }

    /** The records as the presses left them. */
    private val BuildCtx.stored get() = (editor as FakeEditor).ui

    private fun ScreenFrame<BuildCtx>.stop(id: String) = stops.single { it.id == StopId(id) }

    private companion object {
        val EN = Lang("en")

        /** The options of the page about the zone bar, in a fresh style. */
        val SETTINGS = listOf("ab", "zm", "zn", "bc", "ow").flatMap { listOf("$it-0", "$it-1") }

        /** The least room between the version's line and Skip. */
        const val GAP = 8

        val FIELDS = listOf(
            ScreenId.SWITCH_NEW, ScreenId.CUSTOM_NEW, ScreenId.SPECIALS_NEW,
            ScreenId.HEART_RATE_NEW, ScreenId.POWER_NEW, ScreenId.ZONE_BAR_NEW, ScreenId.TRIO_NEW,
        )
    }
}

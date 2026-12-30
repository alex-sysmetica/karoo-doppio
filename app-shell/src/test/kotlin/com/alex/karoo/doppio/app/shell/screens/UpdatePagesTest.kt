package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.TapSign
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.VideoLength
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.TapIcons
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureTextMeasure
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.app.shell.updating
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.Row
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
 * of all of them, what ends them, and that no example of a field stores anything.
 */
class UpdatePagesTest {
    @Test
    fun theNewPagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(
            ScreenId.UPDATE_NEW, ScreenId.ZONES_NEW, ScreenId.SWITCH_NEW, ScreenId.CUSTOM_NEW,
            ScreenId.SPECIALS_NEW, ScreenId.DRAWER_NEW, ScreenId.BELL_NEW, ScreenId.TAP_NEW,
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
            assertEquals(listOf("New in ${UpdatePages.shown}"), eyebrow)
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
            assertEquals(screen.id, screen in FIELDS - ScreenId.TAP_NEW, skip != null)
            if (skip == null) continue
            assertEquals(Outcome(reset = Route(ScreenId.HOME)), skip.press(ctx))
            assertEquals(UpdatePages.VERSION, ctx.stored.state.updateSeen)
            assertTrue(ctx.stored.state.voiceAsked)
        }
    }

    /**
     * 1.1.1 has no pages of its own: a rider of 1.0.0 gets those of 1.1.0 with the new version on
     * them, and a rider who has gone through them in 1.1.0 does not get them again (KE-237).
     */
    @Test
    fun aLaterVersionKeepsThePagesAndSaysItsOwnNumber() {
        assertEquals("1.1.0", UpdatePages.VERSION)
        assertEquals("1.1.1", UpdatePages.shown)
        val line = ScreenFixtures.line(EN, "${ScreenId.UPDATE_NEW.id}__fresh")
        fun after(seen: String?) =
            line.ctx(FakeEditor(line.ui.copy(state = line.ui.state.copy(updateSeen = seen))))
        assertTrue("from 1.0.0", after(null).updating)
        assertFalse("from 1.1.0", after("1.1.0").updating)
    }

    /** A picture, the version with the release's name in the rider's colour, and five lines. */
    @Test
    fun theFirstPageSaysWhatIsNew() {
        val (frame, _) = page(ScreenId.UPDATE_NEW)
        val notes = frame.element("notes") as Text
        assertEquals(listOf("${UpdatePages.shown} • Mechanic notes"), notes.lines)
        assertTrue(notes.accent)
        val list = frame.elements.filterIsInstance<MarkText>()
        assertEquals(5, list.size)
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
        val note = (frame.element("note") as Text).lines.joinToString(" ")
        assertEquals("Find them in Home\u00A0›\u00A0Specialty\u00A0fields.", note)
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

    /** A pick on the page about zones is the rider's own, as on Style, and the page stays. */
    @Test
    fun theZonePageSetsTheStyleOfAllFields() {
        val picks = listOf<Pair<String, (StyleSettings) -> Boolean>>(
            "zl-1" to { it.zoneLook == ZoneLook.TEXT },
            "zn-1" to { !it.zoneNumber },
            "ab-1" to { it.averageBar },
            "zm-1" to { it.zoneMain },
            "zc-2" to { it.zoneColours == ZoneColours.KAROO },
            "lz-1" to { !it.lastZones },
            "bc-1" to { it.barInOneColour },
            "zt-0" to { it.zoneTint == ZoneTint.FOLLOW_HIGHLIGHT },
        )
        for ((id, picked) in picks) {
            val (frame, ctx) = page(ScreenId.ZONES_NEW)
            assertFalse(id, picked(ctx.stored.style))
            val outcome = frame.stop(id).press(ctx)
            assertTrue(id, outcome == null || outcome == Outcome())
            assertTrue(id, picked(ctx.stored.style))
        }
    }

    /** It has every setting the section Zones of Style has, in every style, and no other stop. */
    @Test
    fun theZonePageHasTheSettingsOfStyle() {
        fun ids(screen: ScreenId, style: StyleSettings) =
            page(screen, style = style).first.stops.map { it.id.id }.toSet()
        val first = page(ScreenId.ZONES_NEW).first.stops.map { it.id.id }.takeWhile { it != "next" }
        val section = first.map { it.substringBefore('-') }.toSet()
        assertEquals(listOf("zl", "zn", "ab", "zm", "zc", "lz", "bc", "zt"), section.toList())
        val styles = listOf(
            StyleSettings(), StyleSettings(layout = Layout.HEADER),
            StyleSettings(zoneColours = ZoneColours.ONE),
            StyleSettings(zoneColours = ZoneColours.KAROO),
            StyleSettings(zoneLook = ZoneLook.TEXT), StyleSettings(zoneNumber = false),
            StyleSettings(highlight = Highlight.SECONDARY),
        )
        for (style in styles) {
            val there = ids(ScreenId.STYLE, style).filter { it.substringBefore('-') in section }
            assertEquals("$style", there.toSet() + "next", ids(ScreenId.ZONES_NEW, style))
        }
    }

    /** Each field in the colours of its drawer, and a card that is no stop with the warning. */
    @Test
    fun theDrawerPageShowsFieldsInTheColoursOfBothDrawers() {
        val (frame, _) = page(ScreenId.DRAWER_NEW)
        val shots = frame.elements.filterIsInstance<Field>().map { it.shot }
        val grounds = listOf(Ground.CLIMB_DRAWER, Ground.CLIMB_DRAWER, Ground.LAP_DRAWER)
        assertEquals(grounds, shots.map { it.palette.ground })
        assertTrue("a Trio first", shots.first().content is FieldContent.Cards)
        val card = frame.elements.filterIsInstance<Option>().single()
        assertEquals(OptionVariant.NOTE, card.variant)
        assertEquals(TapIcons.WARNING.ref(), card.icon)
        val paper = frame.element("panel").rect
        assertEquals("as wide as the card", card.rect.x to card.rect.w, paper.x to paper.w)
        assertEquals(setOf("skip", "next"), frame.stops.map { it.id.id }.toSet())
    }

    /** The bell on its field, and the row of its tap with as many steps as its volume has. */
    @Test
    fun theBellPageShowsTheBellOnItsField() {
        val (frame, _) = page(ScreenId.BELL_NEW)
        val icon = frame.elements.filterIsInstance<Field>().single().shot.tapIcon
        assertEquals(TapMark.BELL, icon?.id)
        val row = frame.elements.filterIsInstance<Row>().single()
        assertEquals(listOf("Ring the bell"), row.title)
        assertEquals("the text says eight", 8, BellVolume.STEPS.count())
        assertTrue(row.sub.joinToString(" ").startsWith("Eight steps"))
        assertEquals(setOf("skip", "next"), frame.stops.map { it.id.id }.toSet())
    }

    /** A camera on one field and on the other the camcorder with its dot, as while it records. */
    @Test
    fun theTapPageShowsBothCapturesOnTheirFields() {
        val (frame, _) = page(ScreenId.TAP_NEW)
        val rows = frame.elements.filterIsInstance<Row>()
        val names = rows.map { it.title.joinToString(" ") }
        assertEquals(listOf("Take a screenshot", "Record a video"), names)
        val fields = frame.elements.filterIsInstance<Field>()
        val icons = fields.map { requireNotNull(it.shot.tapIcon) }
        assertEquals(listOf(TapMark.CAMERA, TapMark.VIDEO), icons.map { it.id })
        assertEquals(listOf(TapSign.NONE, TapSign.DOT), icons.map { it.sign })
        val longest = VideoLength.SECONDS.max()
        assertTrue("$longest" in rows.last().sub.joinToString(" "))
        assertEquals(setOf("next"), frame.stops.map { it.id.id }.toSet())
    }

    /** The large bar rides through all seven zones while examples may move, and else stands. */
    @Test
    fun theLargeBarRidesThroughEveryZone() {
        val (frame, ctx) = page(ScreenId.ZONES_NEW)
        val row = (frame.element("bar") as ZoneRows).rows.single()
        assertEquals(ctx.env.animate, row.loop != null)
        val bar = row.bars.single()
        val ride = requireNotNull(row.loop)
        val zones = ride.steps.indices.map { ride.frame(it).now.n }
        assertEquals((1..7).toSet(), zones.toSet())
        for (i in ride.steps.indices) {
            assertEquals(bar, ride.frame(i).copy(now = bar.now, through = null))
        }
        val line = ScreenFixtures.line(EN, "zonesNew__fresh")
        val still = line.ui.copy(
            app = line.ui.app.copy(animateExamples = false, reduceAnimation = true),
        )
        val stands = Screens.screen(line.route).build(line.ctx(FakeEditor(still), root = false))
        assertNull((stands.element("bar") as ZoneRows).rows.single().loop)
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
        val own = Specialty.fresh(SpecialIds.POWER).copy(style = StylePatch(layout = Layout.HEADER))
        for (screen in FIELDS) {
            val line = ScreenFixtures.line(EN, "${screen.id}__fresh")
            val places = line.ui.specials
            assertNull("a fresh record has none", places.first().kind)
            val blend = FieldConfig(
                ValueIds.POWER, tap = TapIds.RING_BELL, style = StylePatch(layout = Layout.HEADER),
            )
            val filled = line.ui.copy(
                specials = listOf(own) + places.drop(1), fields = line.ui.fields.map { blend },
            )
            fun page(ui: UiState) =
                Screens.screen(line.route).build(line.ctx(FakeEditor(ui), root = false)).elements
            assertEquals(screen.id, page(line.ui), page(filled))
        }
    }

    /** With the buttons the page about zones starts at its first setting, and ● still goes on. */
    @Test
    fun theZonePageStartsAtItsFirstSetting() {
        val (frame, _) = page(ScreenId.ZONES_NEW)
        assertEquals(StopId("zl"), frame.start)
        assertTrue(frame.stops.single { it.isNext }.id == StopId("next"))
        assertEquals(StopId("next"), page(ScreenId.SPECIALS_NEW).first.start)
    }

    /**
     * On the recorded widths, in every language and both voices, by day and at night: the heading
     * takes one line, the version's line ends before Skip, everything else above the pills, and
     * nothing scrolls but the page about zones.
     */
    @Test
    fun thePagesFitTheScreenInEveryLanguage() {
        val wrong = mutableListOf<String>()
        for (lang in ScreenFixtures.langs) {
            val measure = FixtureTextMeasure(lang)
            for (screen in UpdatePages.ALL) {
                for (state in listOf("fresh", "mechanic", "night")) {
                    val line = ScreenFixtures.line(lang, "${screen.id}__$state")
                    val frame = Screens.screen(line.route).build(line.ctx(root = false))
                    val end = frame.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
                    val heading = (frame.element("h") as Text).lines
                    if (heading.size > 1) wrong += "${line.where}: $heading"
                    val eyebrow = frame.elements.find { it.id.id == "step" } as Text?
                    val skip = frame.elements.find { it.id.id == "skip" }
                    val paper = frame.elements.find { it.id.id == "panel" }?.rect
                    val tag = frame.elements.find { it.id.id == "tag" }?.rect
                    if (paper != null && tag != null && tag.x + tag.w > paper.x + paper.w) {
                        wrong += "${line.where}: the tag ends at ${tag.x + tag.w}"
                    }
                    if (eyebrow != null && skip != null) {
                        val wide = measure.width(eyebrow.lines.single(), eyebrow.style)
                        val room = skip.rect.x - eyebrow.rect.x
                        if (wide > room - GAP) wrong += "${line.where}: $wide px in $room"
                    }
                    // The page about zones is as long as its settings and scrolls (KE-214).
                    val long = screen == ScreenId.ZONES_NEW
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

        /** The least room between the version's line and Skip. */
        const val GAP = 8

        val FIELDS = listOf(
            ScreenId.SWITCH_NEW, ScreenId.CUSTOM_NEW, ScreenId.SPECIALS_NEW,
            ScreenId.DRAWER_NEW, ScreenId.BELL_NEW, ScreenId.TAP_NEW,
        )
    }
}

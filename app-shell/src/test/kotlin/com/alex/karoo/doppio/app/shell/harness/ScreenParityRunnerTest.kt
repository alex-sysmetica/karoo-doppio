package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.IconGrid
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.ViewState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private typealias Frame = ScreenFrame<BuildCtx>

/**
 * The runner's own check: a page made from a line equals that line, for every line there is, and
 * each kind of difference is found, alone and with its place.
 */
class ScreenParityRunnerTest {
    private val en = Lang("en")

    @Test
    fun everyLineEqualsThePageMadeFromIt() {
        val lines = ScreenFixtures.lines()
        lines.forEach { line ->
            assertEquals(emptyList<Mismatch>(), ScreenParity.compare(line, FixtureScreen(line)))
        }
        println("${lines.size} fixture lines equal the page made from them")
    }

    /** The frame every screen starts from before it is written: no element, no stop. */
    @Test
    fun anEmptyScreenFailsWithAReadableDiff() {
        val all = ScreenFixtures.lines()
            .count { it.screen == ScreenId.WELCOME || it.screen == ScreenId.LICENCES }
        val empty = ScreenRegistry<BuildCtx> {
            Screen { ctx -> frame(ctx.route.screen.id) }
        }
        val failed = assertThrows(AssertionError::class.java) {
            ScreenParity.check(ScreenId.WELCOME, ScreenId.LICENCES, registry = empty)
        }
        val lines = failed.message!!.lines()
        assertTrue(lines[0], lines[0].startsWith("$all of $all fixture lines differ, "))
        assertEquals("welcome · fresh · en · ill · type: expected illus, got no element", lines[1])
        assertTrue(lines.last(), lines.last().startsWith("… and "))
    }

    @Test
    fun aScreenThatEqualsItsLinesPassesAndCountsThem() {
        val licences = ScreenFixtures.lines().filter { it.screen == ScreenId.LICENCES }
        val fixtures = ScreenRegistry<BuildCtx> {
            Screen { ctx ->
                val line = licences.first {
                    it.lang == ctx.env.systemLang && it.ui == ctx.ui && it.view == ctx.view
                }
                FixtureScreen(line).build(ctx)
            }
        }
        assertEquals(licences.size, ScreenParity.check(ScreenId.LICENCES, registry = fixtures))
    }

    @Test
    fun aScreenThatThrowsIsOneDifference() {
        val line = ScreenFixtures.line(en, "home__fresh")
        val found = ScreenParity.compare(line) { ctx ->
            ctx.measure.width("never measured", TextStyle.BODY)
            frame(ctx.route.screen.id)
        }
        assertEquals(listOf("frame.build"), found.places())
        val got = found.single().got
        assertTrue(got, got.startsWith("FixtureMiss: text-en.json.gz has no width"))
    }

    // Elements.

    @Test
    fun anElementTooManyAMissingOneAndADoubleOneAreFound() {
        differs("welcome__fresh", "ill.type") { it.copy(elements = it.elements.drop(1)) }
        differs("welcome__fresh", "p3.type") {
            it.copy(elements = it.elements + text(it, "p2").copy(id = ElementId("p3")))
        }
        differs("welcome__fresh", "p2.element") {
            it.copy(elements = it.elements + text(it, "p2"))
        }
    }

    @Test
    fun typeRectFixedTextAndSpokenAreCompared() {
        val home = "home__fresh"
        element(home, "h", "type") { (it as Text).copy(style = TextStyle.H2) }
        element(home, "h", "rect") { it.at(it.rect.copy(y = it.rect.y + 0.002)) }
        element(home, "h", "rect") { it.at(it.rect.copy(h = it.rect.h - 1)) }
        element(home, "h") { it.at(it.rect.copy(x = it.rect.x + 0.0005, w = it.rect.w - 0.0005)) }
        element(home, "h", "fixed") { (it as Text).copy(fixed = true) }
        element(home, "h", "text") { (it as Text).copy(lines = it.lines + "more") }
        element(home, "h", "spoken") { (it as Text).copy(spoken = null) }
        val spoken = ScreenFixtures.line(en, home).element("h").spoken!!
        element(home, "h", "spoken.label") {
            (it as Text).copy(spoken = spoken.copy(label = "other"))
        }
        element(home, "h", "spoken.state") { (it as Text).copy(spoken = spoken.copy(state = "on")) }
        element(home, "h", "spoken.role") {
            (it as Text).copy(spoken = spoken.copy(role = SpokenRole.TEXT))
        }
        element(home, "h", "spoken.position") {
            (it as Text).copy(spoken = spoken.copy(position = "1 of 2"))
        }
        element(home, "ver", "align") { (it as Text).copy(align = TextAlign.START) }
        // Only a `p` can be aligned in the design: a heading always starts at the left.
        element(home, "h", "align") { (it as Text).copy(align = TextAlign.CENTER) }
    }

    @Test
    fun thePillsShowTheirWordWithTextOnButtonsOnly() {
        element("fields__fresh", "back", "text") { (it as Pill).copy(showWord = true) }
        element("fields__text_on", "back", "text") { (it as Pill).copy(showWord = false) }
        element("welcome__fresh", "next", "type") { (it as Pill).copy(tone = PillTone.ACTION) }
        element("done__fresh", "next") { (it as Pill).copy(tone = PillTone.ACCENT) }
        element("done__fresh", "next", "isStatic") { (it as Pill).copy(isStatic = false) }
    }

    @Test
    fun whatAnElementShowsIsCompared() {
        element("lang__fresh", "L0", "selected") { (it as Option).copy(selected = false) }
        element("pickValue-1-main__filled", "v-0-1", "enabled") {
            (it as Option).copy(enabled = true)
        }
        element("field-1__fresh", "rTap", "enabled") { (it as Row).copy(kind = RowKind.NAV) }
        element("settings__fresh", "sTabs", "on") { (it as Row).copy(on = true) }
        element("setupZones__colour", "sZt", "enabled") { (it as Row).copy(enabled = true) }
        element("blends-1__fresh", "h0", "open") { (it as Row).copy(open = false) }
        element("home__fresh", "ill", "picture") {
            (it as Picture).copy(picture = it.picture.copy(tint = ColourIds.COBALT.ref()))
        }
        element("home__fresh", "ill", "picture") { (it as Picture).copy(animated = false) }
        element("home__fresh", "ill", "type") { (it as Picture).copy(radius = 16) }
        element("done__fresh", "ill", "type") { (it as Picture).copy(radius = 12) }
        element("intro1__fresh", "dots", "current") { (it as Dots).copy(current = 2) }
        element("intro1__fresh", "dots", "count") { (it as Dots).copy(count = 5) }
        element("blends-1__fresh", "c3", "stripX") { (it as Chip).copy(stripX = 0) }
        element("colour__fresh", "c0", "swatch") {
            (it as Swatch).copy(colour = ColourIds.COBALT.ref())
        }
        element("style__fresh", "rCol", "swatch") { (it as Row).copy(swatch = null) }
        element("style__fresh", "zx", "rows") {
            (it as ZoneRows).copy(rows = it.rows.map { row -> row.copy(perLine = 3) })
        }
        element("style__fresh", "hl-0", "type") {
            (it as FieldOptionCard).copy(tickAt = TickAt.CORNER)
        }
        element("fields__fresh", "f0", "type") { (it as FieldCard).copy(previewW = 190) }
        element("pickValue-1-main__fresh", "v-0-0", "drawnIcons") {
            (it as Option).copy(
                lead = (it.lead as IconLeads).copy(icons = emptyList()),
            )
        }
        element("pickValue-1-main__fresh", "v-0-0", "drawnIcons", "lead") {
            (it as Option).copy(lead = null)
        }
    }

    /** An inner element is known by its id, so the host can reuse its view. */
    @Test
    fun theElementInAPanelIsCompared() {
        element("setupIcons__fresh", "pv", "text") {
            val grid = (it as Panel).inner as IconGrid
            it.copy(inner = grid.copy(captions = grid.captions.drop(1)))
        }
        element("setupIcons__fresh", "pv", "drawnIcons") {
            val grid = (it as Panel).inner as IconGrid
            it.copy(inner = grid.copy(icons = grid.icons.reversed()))
        }
        element("field-1__filled", "ex", "inner") {
            val field = (it as Panel).inner as Field
            it.copy(inner = field.copy(id = ElementId("ex")))
        }
        element("field-1__filled", "ex", "inner", "f") { (it as Panel).copy(inner = null) }
    }

    @Test
    fun theOptionsOfASegmentedControlAreComparedWithItsBox() {
        val zones = "setupZones__fresh"
        element(zones, "seg-zc") { it }
        differs(zones, "zc-1.text") { page ->
            page.with("seg-zc") {
                val (first, _, third) = (it as Segmented).options
                it.copy(options = listOf(first, "other", third))
            }
        }
        differs(zones, "zc-0.selected", "zc-2.selected") { page ->
            page.with("seg-zc") { (it as Segmented).copy(selected = 2) }
        }
        differs(zones, "zc-1.rect", "zc-2.rect") { page ->
            page.with("seg-zc") {
                val (first, second, third) = (it as Segmented).widths
                it.copy(widths = listOf(first, second + 1, third))
            }
        }
        differs(zones, "seg-zc.options") { page ->
            page.with("seg-zc") {
                (it as Segmented).copy(options = it.options.take(2), widths = it.widths.take(2))
            }
        }
    }

    @Test
    fun theExampleFieldIsCompared() {
        val page = "intro1__fresh"
        fun shot(vararg fields: String, change: (FieldShot) -> FieldShot) =
            differs(page, *fields.map { "fa.f[0].$it" }.toTypedArray()) { frame ->
                frame.with("fa") { (it as Field).copy(shot = change(it.shot)) }
            }
        fun values(vararg fields: String, change: (FieldContent.Values) -> FieldContent) =
            shot(*fields) { it.copy(content = change(it.content as FieldContent.Values)) }
        shot { it }
        values("content") { FieldContent.Unset(it.name, IconId("dp_glyph"), "", "") }
        shot("content") { it.copy(content = null) }
        values("name") { it.copy(name = it.name.copy(full = "OTHER")) }
        values("icons") { it.copy(icons = emptyList()) }
        values("mainText") { it.copy(main = MainText.Dashes) }
        values("mainText") { it.copy(main = MainText.Text("27.8", live = false)) }
        values("second", "secondIcon") { it.copy(second = null) }
        values("second") { it.copy(second = (it.second as Second.Text).copy(text = "0")) }
        shot("style") { it.copy(style = it.style.copy(secondarySize = 1)) }
        shot("palette") { it.copy(palette = it.palette.copy(highlight = Highlight.SECONDARY)) }
        shot("cellKey") { it.copy(cellKey = "478x200") }
        element(page, "fa", "scale") { (it as Field).copy(scale = 1.0) }
        element(page, "fa", "rotationDeg") { (it as Field).copy(rotationDeg = 3.0) }
        differs("intro4__fresh", "wind.f[0].extra") { frame ->
            frame.with("wind") { (it as Field).copy(shot = it.shot.copy(extra = null)) }
        }
        element("style__fresh", "ms-0", "f") {
            (it as FieldOptionCard).copy(fields = it.fields.take(1))
        }
        differs("fields__fresh", "f0.f[0].emptyWords") { frame ->
            frame.with("f0") { (it as FieldCard).copy(field = it.field.copy(emptyWords = null)) }
        }
    }

    /** The design's box is taller than its text; the app's is as high as its lines. */
    @Test
    fun theNoticesAreAsHighAsTheirLines() {
        val line = ScreenFixtures.line(en, "licences__fresh")
        val lines = line.element("p").text.size
        val height = lines * TextStyle.BODY.sizePx * TextStyle.BODY.pitch
        element("licences__fresh", "p") { it.at(it.rect.copy(h = height)) }
        element("licences__fresh", "p", "rect") { it.at(line.element("p").rect) }
        element("licences__fresh", "p", "text") { (it as Text).copy(lines = it.lines.drop(1)) }
        val entry = ParityExempt.entries.single()
        assertEquals(ScreenId.LICENCES, entry.screen)
        assertEquals(setOf(ParityExempt.Part.TEXT, ParityExempt.Part.HEIGHT), entry.parts)
    }

    // The page and its stops.

    @Test
    fun thePagesOwnNumbersAreCompared() {
        val page = "blends-1__fresh"
        differs(page, "frame.id") { it.copy(id = "home") }
        differs(page, "frame.contentHeight") { it.copy(contentHeight = it.contentHeight + 1) }
        differs(page, "frame.topInset") { it.copy(topInset = null) }
        differs(page, "frame.hasBar") { it.copy(hasBar = false) }
        differs(page, "frame.centreStart") { it.copy(centreStart = false) }
        differs(page, "frame.start") { it.copy(start = StopId("h0")) }
        differs(page, "frame.stops") { it.copy(stops = it.stops.reversed()) }
        differs(page, "frame.stops") { it.copy(stops = it.stops.dropLast(1)) }
        differs(page, "frame.onBack") { it.copy(onBack = { Outcome(pop = 1) }) }
        // Home's own ◀ leaves the app, which the engine also does without it.
        differs("home__fresh") { it.copy(onBack = null) }
        differs("home__fresh") { it.copy(onBack = { Outcome(leave = true) }) }
        differs("home__fresh", "frame.onBack.pop", "frame.onBack.leave") {
            it.copy(onBack = { Outcome(pop = 1) })
        }
    }

    /** No page has one in these fixtures, so this line is made from one that only leaves. */
    @Test
    fun aMissingOnBackIsFound() {
        val line = ScreenFixtures.records(ScreenFixtures.screenFile(en)) { json, at ->
            json.jsonObject.takeIf { it["id"] == JsonPrimitive("home__fresh") }?.let {
                val back = it.getValue("onBack").jsonObject + ("pop" to JsonPrimitive(1))
                readScreenLine(JsonObject(it + ("onBack" to JsonObject(back))), at)
            }
        }.filterNotNull().single()
        val page = FixtureScreen(line)
        assertEquals(emptyList<Mismatch>(), ScreenParity.compare(line, page))
        val found = ScreenParity.compare(line) { page.build(it).copy(onBack = null) }
        assertEquals(listOf("frame.onBack"), found.places())
    }

    @Test
    fun aStopIsCompared() {
        val page = "blends-1__fresh"
        stop(page, "b0", "stop.element") { it.copy(element = ElementId("other")) }
        // A stop that is not on the box is no part of it, and the parts after it move up.
        val zones = "setupZones__fresh"
        differs(zones, "zc-0.stop.element", "zc-1.stop.part", "zc-2.stop.part") { frame ->
            frame.withStop("zc-0") { it.copy(element = ElementId("zc-0")) }
        }
        stop(page, "h0", "stop.up") { it.copy(up = null) }
        stop(page, "h0", "stop.down") { it.copy(down = StopId("b1")) }
        stop(page, "c0", "stop.inStrip") { it.copy(inStrip = false) }
        stop("intro1__fresh", "next", "stop.isNext") { it.copy(isNext = false) }
        stop(page, "b0", "stop.pill") { it.copy(pill = PillWord.OPEN) }
        val spoken = ScreenFixtures.line(en, page).stop("b0").spoken
        fun said(part: String, change: () -> Spoken) =
            differs(page, "b0 (stop).spoken.$part") { frame ->
                frame.withStop("b0") { it.copy(spoken = change()) }
            }
        said("label") { spoken.copy(label = "other") }
        said("state") { spoken.copy(state = "other") }
        said("role") { spoken.copy(role = SpokenRole.TEXT) }
        said("position") { spoken.copy(position = null) }
    }

    /** The parts of a segmented control follow the order of its stops. */
    @Test
    fun thePartOfAStopIsCompared() = differs(
        "setupZones__fresh",
        "frame.stops", "zc-0.stop.part", "zc-1.stop.part",
    ) { frame ->
        val stops = frame.stops.toMutableList()
        val (a, b) = listOf("zc-0", "zc-1").map { id -> stops.indexOfFirst { it.id.id == id } }
        stops[a] = frame.stops[b]
        stops[b] = frame.stops[a]
        frame.copy(stops = stops)
    }

    // What a press does.

    @Test
    fun theOutcomeOfAPressIsCompared() {
        press("home__fresh", "rFields", "go") { _, it -> it?.copy(go = Route(ScreenId.STYLE)) }
        press("home__fresh", "rFields", "go") { _, _ -> null }
        press("lang__fresh", "skip", "reset") { _, it -> it?.copy(reset = null) }
        press("lang__fresh", "L0", "focus") { _, it -> it?.copy(focus = null) }
        press("blends-1__fresh", "c0", "scroll") { _, it -> it?.copy(scroll = null) }
        press("blends-1__fresh", "c0", "view") { _, it -> it?.copy(view = ViewState("power")) }
        press("blends-1__fresh", "c0", "view") { ctx, it -> it?.copy(view = ctx.view) }
        press("blends-1__fresh", "b0", "pop") { _, it -> it?.copy(pop = 2) }
        press("blends-1__fresh", "b0", "leave") { _, it -> it?.copy(leave = true) }
        press("blends-1__fresh", "b0", "say") { _, it -> it?.copy(say = Said(StringId("other"))) }
        press("intro1__fresh", "skip", "drop") { _, it -> it?.copy(drop = null) }
        press("intro1__fresh", "skip", "drop") { _, it -> it?.copy(drop = { true }) }
        press("home__fresh", "rFields", "drop") { _, it -> it?.copy(drop = { false }) }
        // A press that keeps the picker as it is may say so or not.
        press("home__fresh", "rFields") { ctx, it -> it?.copy(view = ctx.view) }
        press("style__fresh", "hl-0") { _, _ -> Outcome() }
    }

    @Test
    fun theRecordsAfterAPressAreCompared() {
        press("style__fresh", "sty-1", "ui.style.layout") { ctx, it ->
            ctx.editor.style { style -> style.copy(layout = ctx.ui.style.layout) }
            it
        }
        press("home__fresh", "rFields", "ui.state.seenOnRide") { ctx, it ->
            ctx.editor.state { state -> state.copy(seenOnRide = true) }
            it
        }
        differs("home__fresh", "rFields.press") { frame ->
            frame.withStop("rFields") { it.copy(press = { TODO() }) }
        }
    }

    /** A press must write through the context it gets, not through the one of the build. */
    @Test
    fun aPressThatWritesThroughTheContextOfTheBuildIsFound() {
        val line = ScreenFixtures.line(en, "settings__fresh")
        val found = ScreenParity.compare(line) { build ->
            FixtureScreen(line).build(build).withStop("sTabs") { stop ->
                stop.copy(press = { stop.press(build) })
            }
        }
        assertEquals(listOf("sTabs.press.ui.app.topButtonArrows"), found.places())
    }

    @Test
    fun theTouchTargetsAndTheirTapsAreCompared() {
        val page = "langSet__english"
        differs(page, "frame.touch") { it.copy(touch = emptyList()) }
        differs(page, "sEn.tap.say") { frame ->
            frame.copy(touch = frame.touch.map { it.copy(press = { null }) })
        }
        differs(page, "sEn.tap.focus") { frame ->
            frame.copy(
                touch = frame.touch.map { target ->
                    target.copy(press = { target.press(it)?.copy(focus = StopId("L1")) })
                },
            )
        }
    }

    // What a test of one block uses.

    @Test
    fun someElementsAndStopsOfALineCanBeComparedAlone() {
        val line = ScreenFixtures.line(en, "home__fresh")
        val page = FixtureScreen(line).build(line.ctx())
        val rows = page.elements.filter { it is Row }
        val ids = rows.map { it.id.id }.toSet()
        assertEquals(emptyList<Mismatch>(), ScreenParity.compareElements(line, ids, rows))
        assertEquals(
            listOf("rSettings.type"),
            ScreenParity.compareElements(line, ids, rows.dropLast(1)).places(),
        )
        val stops = page.stops.take(2)
        assertEquals(
            emptyList<Mismatch>(),
            ScreenParity.compareStops(line, setOf("rFields", "rStyle"), stops),
        )
        assertEquals(
            listOf("frame.stops"),
            ScreenParity.compareStops(line, setOf("rFields", "rStyle", "hint"), stops).places(),
        )
        val example = ScreenFixtures.line(en, "intro1__fresh")
        val f = example.element("fa").f.single()
        val shot = shotOf(f, example.ctx())
        assertEquals(emptyList<Mismatch>(), ScreenParity.compareExample(example, "fa", f, shot))
        assertEquals(
            listOf("fa.content"),
            ScreenParity.compareExample(example, "fa", null, shot).places(),
        )
    }

    private fun frame(id: String) = Frame(
        id = id,
        elements = emptyList(),
        stops = emptyList(),
        start = null,
        contentHeight = 800,
        topInset = null,
        hasBar = false,
        onBack = null,
    )

    private fun List<Mismatch>.places() = map { "${it.id}.${it.field}" }

    /** The page of [line] with one [change] differs in exactly [places], each `<id>.<field>`. */
    private fun differs(line: String, vararg places: String, change: (Frame) -> Frame) {
        val fixture = ScreenFixtures.line(en, line)
        val found = ScreenParity.compare(fixture) { change(FixtureScreen(fixture).build(it)) }
        assertEquals(found.joinToString("\n"), places.toList(), found.places())
    }

    private fun element(
        line: String,
        id: String,
        vararg fields: String,
        change: (Element) -> Element,
    ) = differs(line, *fields.map { "$id.$it" }.toTypedArray()) { it.with(id, change) }

    private fun stop(
        line: String,
        id: String,
        vararg fields: String,
        change: (Stop<BuildCtx>) -> Stop<BuildCtx>,
    ) = differs(line, *fields.map { "$id.$it" }.toTypedArray()) { it.withStop(id, change) }

    /** The recorded press of a stop runs, then [change] makes another outcome of it. */
    private fun press(
        line: String,
        id: String,
        vararg fields: String,
        change: (BuildCtx, Outcome?) -> Outcome?,
    ) = stop(line, id, *fields.map { "press.$it" }.toTypedArray()) { stop ->
        stop.copy(press = { ctx -> change(ctx, stop.press(ctx)) })
    }

    private fun text(frame: Frame, id: String) =
        frame.elements.single { it.id.id == id } as Text

    private fun Frame.with(id: String, change: (Element) -> Element): Frame {
        check(elements.any { it.id.id == id }) { "no element $id" }
        return copy(elements = elements.map { if (it.id.id == id) change(it) else it })
    }

    private fun Frame.withStop(id: String, change: (Stop<BuildCtx>) -> Stop<BuildCtx>): Frame {
        check(stops.any { it.id.id == id }) { "no stop $id" }
        return copy(stops = stops.map { if (it.id.id == id) change(it) else it })
    }
}

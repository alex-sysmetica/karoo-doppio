package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.screens.Screens
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.partOf
import kotlin.math.abs

/**
 * One difference between a screen and its fixture line. [id]: the element or the stop, `frame` for
 * the page itself. [field]: what differs of it.
 */
data class Mismatch(
    val where: String,
    val id: String,
    val field: String,
    val expected: String,
    val got: String,
) {
    override fun toString(): String = "$where · $id · $field: expected $expected, got $got"
}

/**
 * Compares screens with every fixture line of theirs: each recorded state in five languages. The
 * lines were recorded from the code, so a difference is a change since that recording: intended
 * (record again, after the owner has judged it on the Karoo) or not (fix the code).
 *
 * Per line: the elements by id (type, rect within 0.001 px, `fixed`, text, the spoken text of an
 * element that is no stop's, what it shows as picked, on, open, greyed, its picture and its
 * example fields), the page's own numbers, the stops in order with their element, links, the
 * switch they are an option of, pill word and spoken parts, what ● does on each with the records
 * after it, what a tap on each touch-only target does, and the screen's own ◀.
 *
 * Not compared: the order of the elements, what no line holds (the icon of a row, a section or a
 * chip, the mark of a static Next pill and which of its two other tones it has, the side of a
 * callout's arrow, the variant of an option, the frames of a zone loop, the zone chips, the matrix
 * of a QR code), and what the engine makes of a frame: the tabs, the pill and where a page that
 * opens centred starts. A screen's own test covers what no line holds.
 */
object ScreenParity {
    /**
     * Throws, with one line per difference, when a page of [screens] differs from its fixture.
     * Returns how many fixture lines were compared. Skips without the fixtures.
     */
    fun check(vararg screens: ScreenId, registry: ScreenRegistry<BuildCtx> = Screens): Int {
        val lines = ScreenFixtures.lines().filter { it.screen in screens }
        val without = screens.filter { id -> lines.none { it.screen == id } }
        if (without.isNotEmpty()) throw FixtureMiss("no fixture line of ${without.map { it.id }}")
        val found = lines.map { compare(it, registry.screen(it.route)) }
        val all = found.flatten()
        if (all.isNotEmpty()) {
            throw AssertionError(report(all, found.count { it.isNotEmpty() }, lines.size))
        }
        return lines.size
    }

    /** Every difference between [screen] and one line. Empty: they are equal. */
    fun compare(line: ScreenLine, screen: Screen<BuildCtx>): List<Mismatch> {
        val found = Differences(line.where)
        val ctx = line.ctx()
        val frame = try {
            screen.build(ctx)
        } catch (thrown: Throwable) {
            found.add("frame", "build", "a frame", thrown.shown())
            return found.list
        }
        elements(line, line.elements, frame.elements, ctx, found)
        page(line, frame, found)
        stops(line, line.stops, frame, found)
        found.same("frame", "start", line.start?.id, frame.start?.id)
        touch(line, frame, found)
        return found.list
    }

    /**
     * Only the elements [ids] of a line, for a test of one block: [got] must be these elements and
     * no other.
     */
    fun compareElements(line: ScreenLine, ids: Set<String>, got: List<Element>): List<Mismatch> {
        val found = Differences(line.where)
        elements(line, ids.map(line::element), got, line.ctx(), found)
        return found.list
    }

    /** Only the stops [ids] of a line, in its order, what ● does on each included. */
    fun compareStops(
        line: ScreenLine,
        ids: Set<String>,
        got: List<Stop<BuildCtx>>,
    ): List<Mismatch> {
        val found = Differences(line.where)
        val frame = ScreenFrame(
            line.screen.id, emptyList(), got, start = null, contentHeight = 0, topInset = null,
            hasBar = false, onBack = null,
        )
        ids.forEach(line::stop)
        stops(line, line.stops.filter { it.id.id in ids }, frame, found)
        return found.list
    }

    /** One example field of a line against a shot of the app. */
    fun compareExample(
        line: ScreenLine,
        id: String,
        expected: FieldShot,
        got: FieldShot,
    ): List<Mismatch> {
        val found = Differences(line.where)
        facts(id, shotFacts(expected), shotFacts(got), found)
        return found.list
    }

    private fun elements(
        line: ScreenLine,
        expected: List<ElementLine>,
        got: List<Element>,
        ctx: BuildCtx,
        found: Differences,
    ) {
        val byId = got.groupBy { it.id }
        byId.filter { it.value.size > 1 }.keys.forEach {
            found.add(it.id, "element", "one", "${byId.getValue(it).size} of this id")
        }
        val own = expected.filter { it.type != "segopt" }
        own.forEach { e ->
            val element = byId[e.id]?.first()
            if (element == null) {
                found.add(e.id.id, "type", e.type, "no element")
            } else {
                element(line, e, element, ctx, found)
            }
        }
        (byId.keys - own.map { it.id }.toSet()).forEach {
            found.add(it.id, "type", "no element", byId.getValue(it).first().facts()["type"])
        }
    }

    private fun element(
        line: ScreenLine,
        e: ElementLine,
        got: Element,
        ctx: BuildCtx,
        found: Differences,
    ) {
        val id = e.id.id
        facts(id, e.facts(), got.facts(), found)
        rect(id, "rect", line.rectOf(e), got.rect, found)
        found.same(id, "fixed", e.fixed, got.fixed)
        spoken(id, e.spoken, got.spoken, found)
        if (e.type == "seg" && got is Segmented) options(line, e, got, found)
        val shots = got.shots()
        found.same(id, "f", e.f.size, shots.size)
        e.f.zip(shots).forEachIndexed { i, (example, shot) ->
            facts("$id.f[$i]", shotFacts(example), shotFacts(shot), found)
        }
    }

    /** The design's option elements against the options of the one [Segmented]. */
    private fun options(line: ScreenLine, e: ElementLine, got: Segmented, found: Differences) {
        val options = line.options(e)
        found.same(e.id.id, "options", options.size, got.options.size)
        options.zip(got.options).forEachIndexed { k, (option, word) ->
            val id = option.id.id
            found.same(id, "text", option.text, listOf(word))
            found.same(id, "selected", option.selected, k == got.selected)
            rect(id, "rect", option.rect, got.optionRect(k), found)
        }
    }

    private fun page(line: ScreenLine, frame: ScreenFrame<BuildCtx>, found: Differences) {
        found.same("frame", "id", line.screen.id, frame.id)
        found.same("frame", "contentHeight", line.contentHeight, frame.contentHeight)
        found.same("frame", "topInset", line.topInset, frame.topInset)
        found.same("frame", "hasBar", line.hasBar, frame.hasBar)
        found.same("frame", "centreStart", line.centreStart, frame.centreStart)
        found.same("frame", "showsRing", line.showsRing, frame.showsRing)
        val back = line.onBack
        val onBack = frame.onBack
        when {
            onBack != null && back != null ->
                outcome("frame", "onBack", line, back, found) { onBack(it) }
            onBack != null -> found.add("frame", "onBack", "none", "one")
            back != null && !back.isRule10 -> found.add("frame", "onBack", back, "none")
        }
    }

    private fun stops(
        line: ScreenLine,
        all: List<StopLine>,
        frame: ScreenFrame<BuildCtx>,
        found: Differences,
    ) {
        val ids = frame.stops.map { it.id }
        found.same("frame", "stops", all.map { it.id.id }, ids.map { it.id })
        all.filter { it.id in ids }.forEach { expected ->
            val id = expected.id.id
            val got = frame.stops.first { it.id == expected.id }
            found.same(id, "stop.element", expected.element.id, got.element.id)
            found.same(id, "stop.part", expected.part, frame.partOf(got.id))
            found.same(id, "stop.up", expected.up?.id, got.up?.id)
            found.same(id, "stop.down", expected.down?.id, got.down?.id)
            found.same(id, "stop.inStrip", expected.inStrip, got.inStrip)
            found.same(id, "stop.isNext", expected.isNext, got.isNext)
            found.same(id, "stop.within", expected.within?.id, got.within?.id)
            found.same(id, "stop.pill", expected.pill, got.pill)
            spoken("$id (stop)", expected.spoken, got.spoken, found)
            outcome(id, "press", line, expected.outcome, found, got.press)
        }
    }

    private fun touch(line: ScreenLine, frame: ScreenFrame<BuildCtx>, found: Differences) {
        val ids = line.touch.map { it.element.id }
        found.same("frame", "touch", ids, frame.touch.map { it.element.id })
        line.touch.forEach { expected ->
            val got = frame.touch.firstOrNull { it.element == expected.element } ?: return@forEach
            outcome(expected.element.id, "tap", line, expected.outcome, found, got.press)
        }
    }

    /** Runs [press] on the line's records and compares what it returns and what it wrote. */
    private fun outcome(
        id: String,
        what: String,
        line: ScreenLine,
        expected: OutcomeLine,
        found: Differences,
        press: (BuildCtx) -> Outcome?,
    ) {
        val editor = FakeEditor(line.ui)
        val ctx = line.ctx(editor)
        val got = try {
            press(ctx) ?: Outcome()
        } catch (thrown: Throwable) {
            found.add(id, what, "an outcome", thrown.shown())
            return
        }
        found.same(id, "$what.go", expected.go, got.go)
        found.same(id, "$what.pop", expected.pop, got.pop)
        found.same(id, "$what.reset", expected.reset, got.reset)
        found.same(id, "$what.leave", expected.leave, got.leave)
        found.same(id, "$what.focus", expected.focus?.id, got.focus?.id)
        found.same(id, "$what.scroll", expected.scroll, got.scroll)
        found.same(id, "$what.view", expected.view, got.view?.takeIf { it != ctx.view })
        val drop = got.drop
        found.same(
            id, "$what.drop", expected.drop,
            drop?.let { drops -> ScreenId.entries.filter { drops(Route(it)) }.toSet() },
        )
        found.same(id, "$what.say", expected.say, got.say)
        records(id, "$what.ui", expected.ui ?: line.ui, editor.ui, found)
    }

    /** Every stored key the two records differ in; a key not written is a new rider's value. */
    private fun records(
        id: String,
        what: String,
        expected: UiState,
        got: UiState,
        found: Differences,
    ) {
        val want = StateJson.keys(expected)
        val have = StateJson.keys(got)
        StateJson.differing(expected, got).forEach { key ->
            found.same(id, "$what.$key", want[key] ?: "new", have[key] ?: "new")
        }
    }

    private fun spoken(id: String, expected: Spoken?, got: Spoken?, found: Differences) {
        if (expected == null || got == null) {
            found.same(id, "spoken", expected, got)
            return
        }
        found.same(id, "spoken.label", expected.label, got.label)
        found.same(id, "spoken.state", expected.state, got.state)
        found.same(id, "spoken.role", expected.role, got.role)
        found.same(id, "spoken.position", expected.position, got.position)
    }

    private fun rect(
        id: String,
        field: String,
        expected: RectPx,
        got: RectPx,
        found: Differences,
    ) {
        val apart = listOf(
            expected.x - got.x, expected.y - got.y, expected.w - got.w, expected.h - got.h,
        )
        if (!apart.all { abs(it) <= RECT_TOLERANCE }) found.add(id, field, expected, got)
    }

    private fun facts(
        id: String,
        expected: Map<String, Any?>,
        got: Map<String, Any?>,
        found: Differences,
    ) {
        // Where the kind differs, the rest is only noise.
        val kind = listOf("type", "content").first { it in expected }
        val keys = if (expected[kind] == got[kind]) expected.keys else setOf(kind)
        keys.forEach { key ->
            val want = expected[key]
            val have = got[key]
            val close = want is Double && have is Double && abs(want - have) <= NUMBER_TOLERANCE
            if (!close) found.same(id, key, want, have)
        }
    }

    private fun report(all: List<Mismatch>, differing: Int, lines: Int): String = buildString {
        append("$differing of $lines fixture lines differ, ${all.size} differences\n")
        all.take(SHOWN).forEach { append(it).append('\n') }
        if (all.size > SHOWN) append("… and ${all.size - SHOWN} more")
    }

    /** The differences of one line, as they are found. */
    private class Differences(private val where: String) {
        val list = mutableListOf<Mismatch>()

        fun same(id: String, field: String, expected: Any?, got: Any?) {
            if (expected != got) add(id, field, expected, got)
        }

        fun add(id: String, field: String, expected: Any?, got: Any?) {
            list += Mismatch(where, id, field, expected.toString(), got.toString())
        }
    }

    private fun Throwable.shown(): String = "${this::class.java.simpleName}: $message"

    /** Screen rects match within this many px. */
    private const val RECT_TOLERANCE = 0.001

    /** A scale is computed on both sides. */
    private const val NUMBER_TOLERANCE = 0.000001

    /** How many differences a message holds. */
    private const val SHOWN = 60
}

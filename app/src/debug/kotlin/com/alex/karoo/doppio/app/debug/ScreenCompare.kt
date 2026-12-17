package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.app.shell.record.LineWriter
import kotlin.math.roundToInt
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** One element view of a `ViewDump`: its id, its rect `[x, y, w, h]` in its layer, its words. */
internal data class ViewLine(val id: String, val rect: List<Int>?, val text: String?)

/**
 * One output of `MainActivity.dump` with `views`: the `DumpLine` ([line], `null` when it printed
 * `null`: no frame), the page scroll of the `ViewDump` head and its element lines in order. The
 * lines of the views inside an element view (`in`) are left out.
 */
internal data class Dump(val line: JsonObject?, val scroll: Int?, val views: List<ViewLine>)

/**
 * The kinds of a difference, as the report writes them. [DEBUG_ROW] is a difference the debug
 * build's own Settings row explains ([ScreenCompare.debugRow]); [OPEN]: the line could not be
 * opened at all; [KEY]: a key could not be sent; [TIMEOUT]: no stable frame of the line came in
 * time.
 */
internal enum class DiffKind(val written: String) {
    RECT("rect"),
    TEXT("text"),
    MISSING("missing"),
    EXTRA("extra"),
    TIMEOUT("timeout"),
    OPEN("open"),
    KEY("key"),
    DEBUG_ROW("debugRow"),
    ERROR("error"),
}

/**
 * One difference: the element's [id] (`null` for the whole line), what the fixture and the
 * device hold.
 */
internal data class Diff(
    val id: String?,
    val kind: DiffKind,
    val fixture: JsonElement,
    val device: JsonElement,
) {
    fun json(): JsonObject = buildJsonObject {
        put("id", id)
        put("kind", kind.written)
        put("fixture", fixture)
        put("device", device)
    }
}

/** The result of one fixture line: every element equal, a difference, or only [DEBUG_ROW]'s. */
internal enum class LineResult(val written: String) {
    PASS("pass"),
    FAIL("fail"),
    DEBUG_ROW("debugRow"),
}

/** What a line's comparison found: its differences and its elements not compared (`segopt`). */
internal data class Compared(val diffs: List<Diff>, val notCompared: Int) {
    val result: LineResult
        get() = when {
            diffs.any { it.kind != DiffKind.DEBUG_ROW } -> LineResult.FAIL
            diffs.isNotEmpty() -> LineResult.DEBUG_ROW
            else -> LineResult.PASS
        }
}

/** A key of a key walk, as `walks.jsonl` writes it. */
internal enum class WalkKey {
    UP,
    DOWN,
    SELECT,
    BACK,
    ;

    val written: String get() = name.lowercase()
}

/**
 * One step of a walk: its [event] as written, its [key] (`null` for an event that is no key
 * press) and the [frame] the recording holds after it (`JsonNull`: the event left the app).
 */
internal data class WalkStep(val event: JsonObject, val key: WalkKey?, val frame: JsonElement)

/** One walk of `walks.jsonl` in one language, from a one-entry stack at [route] in [state]. */
internal data class Walk(
    val id: String,
    val lang: String,
    val keys: Boolean,
    val state: String,
    val route: JsonObject,
    val steps: List<WalkStep>,
)

/**
 * The per-screen check's comparison (point 4) and the key walks', with no Android class, so the
 * JVM tests prove it. `ScreenCheck` feeds it what the device dumped.
 *
 * - A fixture element and an element view are matched by id. The expected rect is the fixture's
 *   `x, y, w, h` on whole px as `ShellHost` places a view: each edge rounded by itself, half up
 *   ([rectPx]). The rect is compared at 0 px.
 * - The words are compared where `ViewDump` gives an element kind words ([expectedText]): the
 *   fixture's lines in `ViewDump`'s order, joined by a line break.
 * - A `segopt` (a segmented control's option) has no view of its own: it is counted as not
 *   compared. The host's own elements (`host.tabs`, `host.pill`) are no extra.
 */
internal object ScreenCompare {
    /** The id prefix of the host's own elements: the tabs and the contextual pill. */
    const val HOST = "host."

    private const val SEGOPT = "segopt"
    private const val SETTINGS = "settings"
    private const val INTRO_ROW = "rIntro"

    /** The row a debug build's Settings has after Show introduction, which no recording holds. */
    const val DEBUG_ROW = "rDebug"

    /** The fixture types whose `text` is the element's words as `ViewDump` writes them. */
    private val AS_WRITTEN: Set<String> = LineWriter.TEXT_TYPES.values.toSet() +
        setOf("bar", "ver", "link.pill", "link", "tape", "callout", "step", "sw", "opt", "switch")
    private val PILLS = setOf("pillb", "pillok", "pillok.pill-ground")
    private val ROWS = setOf("row", "switch.srow", "sect")
    private val CARDS = setOf("news", "hint")

    /**
     * The rect of a fixture element on whole px, as `ShellHost` places its view
     * (`RectPx.toPx`): each edge rounded by itself with `roundToInt` (ties up), so two rects
     * that touch still do. `[left, top, width, height]`.
     */
    fun rectPx(x: Double, y: Double, w: Double, h: Double): List<Int> {
        val left = x.roundToInt()
        val top = y.roundToInt()
        return listOf(left, top, (x + w).roundToInt() - left, (y + h).roundToInt() - top)
    }

    /** [rectPx] of the fixture element [e]. */
    fun rectOf(e: JsonObject): List<Int> =
        rectPx(e.double("x"), e.double("y"), e.double("w"), e.double("h"))

    /** Reads the text `MainActivity.dump` printed: the `DumpLine`, then the `ViewDump`'s lines. */
    fun parseDump(text: String): Dump {
        val rows = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (rows.isEmpty()) return Dump(null, null, emptyList())
        val line = parse(rows.first()) as? JsonObject
        var scroll: Int? = null
        val views = mutableListOf<ViewLine>()
        for (row in rows.drop(1)) {
            val o = parse(row) as? JsonObject ?: continue
            val id = o.text("id")
            when {
                id != null -> views += ViewLine(id, o.ints("rect"), o.text("text"))
                "in" in o -> Unit
                "views" in o -> scroll = o.int("scroll")
            }
        }
        return Dump(line, scroll, views)
    }

    /**
     * Whether the dump's line [line] shows [route]: the same screen, slot and role (the role in
     * any case).
     */
    fun shows(line: JsonObject?, route: JsonObject): Boolean {
        line ?: return false
        return line.text("screen") == route.text("screen") &&
            line.int("slot") == route.int("slot") &&
            line.text("role")?.lowercase() == route.text("role")?.lowercase()
    }

    /**
     * What `ViewDump`'s `text` holds for the fixture element [e], whose next elements in the
     * line are [after]; `null` when the words are not compared: `ViewDump` gives the app's own
     * elements, the pictures, the dots and the chips none. [Expected.text] `null`: no words (a
     * pill that shows no word).
     */
    fun expectedText(e: JsonObject, after: List<JsonObject>): Expected? {
        val type = e.text("type") ?: return null
        return when (type) {
            in AS_WRITTEN -> Expected(e.texts("text").joinToString("\n"))
            in PILLS -> Expected(e.texts("text").takeIf { it.isNotEmpty() }?.joinToString("\n"))
            in ROWS -> e.obj("parts")?.let { p ->
                val ends = listOfNotNull(p.word("toggleWord"), p.word("count"))
                Expected((p.texts("title") + p.texts("sub") + ends).joinToString("\n"))
            }
            in CARDS -> e.obj("parts")?.let { p ->
                val lines = (p["lines"] as? JsonArray).orEmpty()
                    .flatMap { (it as? JsonArray).orEmpty().map(::word) }
                val words = p.texts("title") + listOfNotNull(p.word("version"), p.word("badge")) +
                    lines + listOfNotNull(p.word("more"))
                Expected(words.joinToString("\n"))
            }
            "seg" -> Expected(
                after.takeWhile { it.text("type") == SEGOPT }
                    .flatMap { it.texts("text") }
                    .joinToString("\n"),
            )
            else -> null
        }
    }

    /** The words of an element as `ViewDump` writes them; `null` [text]: the key is left out. */
    data class Expected(val text: String?)

    /** The ids of [line]'s elements that have a view but are not in [seen] yet. */
    fun unseen(line: JsonObject, seen: Map<String, ViewLine>): List<String> =
        elements(line).filter { it.text("type") != SEGOPT }
            .mapNotNull { it.text("id") }
            .filter { it !in seen }

    /**
     * Compares the fixture line [line] with the element views [seen] (by id, each as first
     * dumped), then lets [debugRow] explain what the debug build's Settings row shifted.
     */
    fun compare(line: JsonObject, seen: Map<String, ViewLine>): Compared {
        val elements = elements(line)
        val diffs = mutableListOf<Diff>()
        val ids = HashSet<String>()
        var notCompared = 0
        elements.forEachIndexed { i, e ->
            val id = e.text("id") ?: return@forEachIndexed
            ids += id
            if (e.text("type") == SEGOPT) {
                notCompared++
                return@forEachIndexed
            }
            val want = rectOf(e)
            val view = seen[id]
            if (view == null) {
                diffs += Diff(id, DiffKind.MISSING, ints(want), JsonNull)
                return@forEachIndexed
            }
            if (view.rect != want) {
                diffs += Diff(id, DiffKind.RECT, ints(want), view.rect?.let(::ints) ?: JsonNull)
            }
            val words = expectedText(e, elements.subList(i + 1, elements.size))
            if (words != null && words.text != view.text) {
                val fixture = JsonPrimitive(words.text)
                diffs += Diff(id, DiffKind.TEXT, fixture, JsonPrimitive(view.text))
            }
        }
        seen.values.filter { it.id !in ids && !it.id.startsWith(HOST) }.forEach { view ->
            diffs += Diff(view.id, DiffKind.EXTRA, JsonNull, view.rect?.let(::ints) ?: JsonNull)
        }
        return Compared(debugRow(line, diffs, seen), notCompared)
    }

    /**
     * A debug build's Settings has the row [DEBUG_ROW] right after Show introduction (`rIntro`),
     * which the recording, made as a release shows the page, lacks. When that row stands at
     * `rIntro`'s bottom and every scrolling element at or below that bottom is exactly the row's
     * height lower than the fixture has it (and nothing else about it differs), those rect
     * differences and the row's own `extra` become [DiffKind.DEBUG_ROW]: neither a pass nor a
     * failure. Any other difference keeps its kind.
     */
    fun debugRow(line: JsonObject, diffs: List<Diff>, seen: Map<String, ViewLine>): List<Diff> {
        if (line.text("screen") != SETTINGS) return diffs
        val row = seen[DEBUG_ROW]?.rect?.takeIf { it.size == 4 } ?: return diffs
        val elements = elements(line)
        val intro = elements.firstOrNull { it.text("id") == INTRO_ROW } ?: return diffs
        val bottom = rectOf(intro).let { it[1] + it[3] }
        if (row[1] != bottom) return diffs
        val shift = row[3]
        val below = elements.filter {
            it.text("type") != SEGOPT && it["fixed"] != JsonPrimitive(true) &&
                rectOf(it)[1] >= bottom
        }
        val shifted = below.all { e ->
            val want = rectOf(e)
            seen[e.text("id")]?.rect == listOf(want[0], want[1] + shift, want[2], want[3])
        }
        if (below.isEmpty() || !shifted) return diffs
        val moved = below.mapNotNull { it.text("id") }.toSet()
        return diffs.map { d ->
            val explained = (d.kind == DiffKind.RECT && d.id in moved) ||
                (d.kind == DiffKind.EXTRA && d.id == DEBUG_ROW)
            if (explained) d.copy(kind = DiffKind.DEBUG_ROW) else d
        }
    }

    /**
     * Whether the device's dump line [device] (`null`: the app left, no activity shows) equals
     * the walk step's [frame] (`JsonNull`: the step left the app). Keys in any order.
     */
    fun sameFrame(frame: JsonElement, device: JsonObject?): Boolean =
        if (frame is JsonNull) device == null else frame == device

    /** The walks of `walks.jsonl`, whose text lines are [lines]; the first line is the head. */
    fun walks(lines: Sequence<String>): List<Walk> =
        lines.drop(1).filter { it.isNotBlank() }.mapNotNull { parse(it) as? JsonObject }
            .map(::walk).toList()

    private fun walk(o: JsonObject): Walk {
        val start = o.obj("start") ?: error("a walk without a start: ${o.text("walk")}")
        val steps = (o["steps"] as? JsonArray).orEmpty().map { item ->
            val step = item as? JsonObject ?: error("a step is no object in ${o.text("walk")}")
            val event = step.obj("event") ?: JsonObject(emptyMap())
            val key = if (event.text("type") == PRESS) {
                WalkKey.entries.firstOrNull { it.written == event.text("key") }
            } else {
                null
            }
            WalkStep(event, key, step["frame"] ?: JsonNull)
        }
        return Walk(
            id = o.text("walk") ?: error("a walk without an id"),
            lang = o.text("lang") ?: error("a walk without a language"),
            keys = o["keys"] == JsonPrimitive(true),
            state = start.text("state") ?: error("a walk start without a state"),
            route = start.obj("route") ?: error("a walk start without a route"),
            steps = steps,
        )
    }

    private const val PRESS = "Press"

    /** The head of `check-<lang>.jsonl`. */
    fun checkHead(
        lang: String,
        device: String,
        lines: Int,
        counts: Map<LineResult, Int>,
        notCompared: Int,
    ): JsonObject = buildJsonObject {
        put("lang", lang)
        put("device", device)
        put("lines", lines)
        put("pass", counts[LineResult.PASS] ?: 0)
        put("fail", counts[LineResult.FAIL] ?: 0)
        put("debugRow", counts[LineResult.DEBUG_ROW] ?: 0)
        put("notCompared", notCompared)
    }

    /** One line of `check-<lang>.jsonl` for a fixture line that is no plain pass. */
    fun checkLine(id: String, compared: Compared): JsonObject = buildJsonObject {
        put("line", id)
        put("result", compared.result.written)
        put("diffs", JsonArray(compared.diffs.map { it.json() }))
    }

    /** The head of `walks-<lang>.jsonl`. */
    fun walkHead(lang: String, walks: Int, steps: Int, pass: Int, fail: Int, skipped: Int) =
        buildJsonObject {
            put("lang", lang)
            put("walks", walks)
            put("steps", steps)
            put("pass", pass)
            put("fail", fail)
            put("skipped", skipped)
        }

    /**
     * One line of `walks-<lang>.jsonl`: the step [step] (from 1) of [walk] whose frame differs,
     * the steps after it not run ([skipped]), and a [note] when the key could not be sent.
     */
    fun walkFail(
        walk: Walk,
        step: Int,
        fixture: JsonElement,
        device: JsonElement,
        skipped: Int,
        note: String?,
    ): JsonObject = buildJsonObject {
        put("walk", walk.id)
        put("step", step)
        put("event", walk.steps[step - 1].event)
        put("fixture", fixture)
        put("device", device)
        put("skipped", skipped)
        if (note != null) put("note", note)
    }

    fun elements(line: JsonObject): List<JsonObject> =
        (line["elements"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

    fun ints(list: List<Int>): JsonArray = JsonArray(list.map(::JsonPrimitive))

    private fun parse(text: String): JsonElement? = try {
        Json.parseToJsonElement(text)
    } catch (e: SerializationException) {
        null
    }

    private fun word(e: JsonElement): String = (e as? JsonPrimitive)?.content.orEmpty()

    /** A key's value as a word: a text or a number; `null` when it is missing or `null`. */
    private fun JsonObject.word(key: String): String? =
        (get(key) as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content

    private fun JsonObject.text(key: String): String? =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.int(key: String): Int? = (get(key) as? JsonPrimitive)?.intOrNull

    private fun JsonObject.double(key: String): Double =
        (get(key) as? JsonPrimitive)?.doubleOrNull ?: error("no number $key in ${text("id")}")

    private fun JsonObject.obj(key: String): JsonObject? = get(key) as? JsonObject

    private fun JsonObject.texts(key: String): List<String> =
        (get(key) as? JsonArray).orEmpty().map(::word)

    private fun JsonObject.ints(key: String): List<Int>? =
        (get(key) as? JsonArray)?.map { (it as? JsonPrimitive)?.intOrNull ?: return null }
}

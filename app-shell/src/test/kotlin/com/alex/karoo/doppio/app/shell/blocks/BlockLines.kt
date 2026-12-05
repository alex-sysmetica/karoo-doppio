package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureMiss
import com.alex.karoo.doppio.app.shell.harness.FixtureScreen
import com.alex.karoo.doppio.app.shell.harness.Mismatch
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.kit.Lines
import org.junit.Assert.assertTrue

// What the block tests share: the fixture lines of the screens a block serves, a line's own parts
// to stand in for what a screen adds around a block, and one failure for all differences.

/** The lines of [screens] in the five languages. They skip without the fixtures. */
internal fun linesOf(vararg screens: ScreenId): List<ScreenLine> {
    val lines = ScreenFixtures.lines().filter { it.screen in screens }
    assertTrue("no fixture line of ${screens.map { it.id }}", lines.isNotEmpty())
    return lines
}

/**
 * Runs [check] on every line and fails with every difference found. Returns how many lines were
 * compared.
 */
internal fun compareAll(
    block: String,
    lines: List<ScreenLine>,
    check: (ScreenLine) -> List<Mismatch>,
): Int {
    var awaiting = 0
    val found = lines.map { line ->
        val old = line.oldJapaneseBreaks()
        val got = try {
            check(line)
        } catch (miss: FixtureMiss) {
            // The rule asks a width the old export never measured: only for a text it breaks.
            val text = miss.message.orEmpty().substringAfter('"').substringBeforeLast('"')
            if (old.values.none { text.isNotEmpty() && it.contains(text) }) throw miss
            null
        }
        val kept = got?.filterNot { it.id in old && it.field == "text" }
        if (kept == null || kept.size < got.size) awaiting++
        kept.orEmpty()
    }
    val all = found.flatten()
    if (all.isNotEmpty()) {
        throw AssertionError(
            "$block: ${found.count { it.isNotEmpty() }} of ${lines.size} lines differ, " +
                "${all.size} differences\n" + all.take(SHOWN).joinToString("\n"),
        )
    }
    println(
        "$block: ${lines.size} fixture lines, $awaiting of them in `ja` with lines the export " +
            "breaks against the Japanese rule",
    )
    return lines.size
}

/** The page of a line as the line holds it: its elements and its stops with their outcomes. */
internal class Replayed(line: ScreenLine, ctx: BuildCtx) {
    private val frame = FixtureScreen(line).build(ctx)
    val elements: Map<String, Element> = frame.elements.associateBy { it.id.id }
    val stops: Map<String, Stop<BuildCtx>> = frame.stops.associateBy { it.id.id }
    val touch: List<TouchTarget<BuildCtx>> = frame.touch
}

/** The ids of the line's elements and stops among [ids]. */
internal fun ScreenLine.elementIds(ids: Collection<String>): Set<String> =
    elements.map { it.id.id }.filter { it in ids }.toSet()

internal fun ScreenLine.stopIds(ids: Collection<String>): Set<String> =
    stops.map { it.id.id }.filter { it in ids }.toSet()

/** The block's elements and stops among [ids] against the line's. */
internal fun ScreenLine.compareParts(
    ids: Collection<String>,
    elements: List<Element>,
    stops: List<Stop<BuildCtx>>,
    stopIds: Collection<String> = ids,
): List<Mismatch> =
    ScreenParity.compareElements(this, elementIds(ids), elements.filter { it.id.id in ids }) +
        ScreenParity.compareStops(this, stopIds(stopIds), stops.filter { it.id.id in stopIds })

/** The block's touch targets against the line's: the same elements, and what a tap does. */
internal fun ScreenLine.compareTouch(got: List<TouchTarget<BuildCtx>>): List<Mismatch> {
    val out = mutableListOf<Mismatch>()
    fun differ(id: String, field: String, expected: Any?, actual: Any?) {
        if (expected != actual) out += Mismatch(where, id, field, "$expected", "$actual")
    }
    differ("frame", "touch", touch.map { it.element.id }, got.map { it.element.id })
    touch.forEach { expected ->
        val target = got.firstOrNull { it.element == expected.element } ?: return@forEach
        val editor = FakeEditor(ui)
        val outcome = target.press(ctx(editor)) ?: Outcome()
        val id = expected.element.id
        differ(id, "tap.say", expected.outcome.say, outcome.say)
        differ(id, "tap.focus", expected.outcome.focus?.id, outcome.focus?.id)
        differ(id, "tap.go", expected.outcome.go, outcome.go)
        differ(id, "tap.ui", expected.outcome.ui ?: ui, editor.ui)
    }
    return out
}

/**
 * In `ja`, the elements whose fixture lines break against the Japanese rule of [Lines]: a line
 * opens with a closing mark, or a run of Latin letters is cut. Their export predates the rule
 * (the design's line breaker gets it in a follow-up of the fixture export), so their lines are not
 * compared. By id, each with its lines joined.
 */
internal fun ScreenLine.oldJapaneseBreaks(): Map<String, String> =
    if (lang.value != "ja") {
        emptyMap()
    } else {
        elements
            .filter { e ->
                e.wrapAt != null && e.text.zipWithNext().any { (a, b) -> breaksTheRule(a, b) }
            }
            .associate { it.id.id to it.text.joinToString("") }
    }

private fun breaksTheRule(a: String, b: String): Boolean {
    if (a.isEmpty() || b.isEmpty() || !CJK.containsMatchIn(a + b)) return false
    val opens = b.codePointAt(0) in Lines.NO_LINE_START
    val cut = a.codePointBefore(a.length).isLatin() && b.codePointAt(0).isLatin()
    return opens || cut
}

private fun Int.isLatin(): Boolean =
    Character.isLetter(this) && Character.UnicodeScript.of(this) == Character.UnicodeScript.LATIN

private val CJK = Regex("[\u3040-\u30ff\u3400-\u9fff]")

private const val SHOWN = 40

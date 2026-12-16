package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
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
    val found = lines.map(check)
    val all = found.flatten()
    if (all.isNotEmpty()) {
        throw AssertionError(
            "$block: ${found.count { it.isNotEmpty() }} of ${lines.size} lines differ, " +
                "${all.size} differences\n" + all.take(SHOWN).joinToString("\n"),
        )
    }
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

private const val SHOWN = 40

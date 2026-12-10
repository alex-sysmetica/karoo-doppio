package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.IconId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.AssumptionViolatedException
import org.junit.Test

/** The harness itself: what it calls failed, skipped and equal. Every parity test rests on it. */
class ParityTest {
    private val parity = Parity("ParityTest")

    /** The verdict on the group, with `doppio.strictGen` set to [strict]. */
    private fun check(strict: Boolean = false) {
        val before = System.getProperty(STRICT)
        System.setProperty(STRICT, "$strict")
        try {
            parity.check(Group.BASELINE)
        } finally {
            if (before == null) System.clearProperty(STRICT) else System.setProperty(STRICT, before)
        }
    }

    private fun case(id: String, diffs: () -> List<String>) =
        parity.case(Group.BASELINE, id, diffs)

    @Test
    fun aGroupThatHoldsPasses() {
        case("a") { emptyList() }
        check()
        check(strict = true)
    }

    @Test
    fun oneDifferenceFailsTheGroupAndIsShown() {
        case("a") { emptyList() }
        case("b") { listOf("m: expected 70, was 71") }
        case("c") { TODO() }
        val e = assertThrows(AssertionError::class.java) { check() }
        assertTrue(e.message, "b\n    m: expected 70, was 71" in e.message.orEmpty())
        assertTrue(e.message, "1 passed, 1 skipped (stub), 1 failed" in e.message.orEmpty())
    }

    @Test
    fun anExceptionFailsTheGroup() {
        case("a") { throw MetricsMiss("text(VALUE, 88.0, \"0\")") }
        val e = assertThrows(AssertionError::class.java) { check() }
        assertTrue(e.message, "not in metrics.json.gz" in e.message.orEmpty())
    }

    @Test
    fun aStubIsSkippedAndFailsInARelease() {
        case("a") { TODO() }
        assertThrows(AssumptionViolatedException::class.java) { check() }
        assertThrows(AssertionError::class.java) { check(strict = true) }
    }

    /** A layout object that leaves a part to do is not done, however many cases pass. */
    @Test
    fun aPartLeftToDoIsNeverAPass() {
        repeat(3) { case("a$it") { emptyList() } }
        case("b") { TODO() }
        val e = assertThrows(AssumptionViolatedException::class.java) { check() }
        assertTrue(e.message, "3 passed, 1 skipped (stub)" in e.message.orEmpty())
        assertThrows(AssertionError::class.java) { check(strict = true) }
    }

    @Test
    fun aGroupWithoutACaseFails() {
        assertThrows(AssertionError::class.java) { check() }
    }

    // The comparison.

    private val text = ColourRole.Text
    private val grey = ColourRole.Secondary
    private val off = 2 * Diff.PX

    private fun differs(a: List<DrawOp>, b: List<DrawOp>) =
        Diff().apply { ops(a, b) }.lines.isNotEmpty()

    /** An op, and the same op with each of its fields changed. */
    private val changed: Map<DrawOp, List<DrawOp>> = mapOf(
        DrawOp.Glyph('7', 1.0, 2.0, 88.0, text).let {
            it to listOf(
                it.copy(ch = '1'), it.copy(x = 1 + off), it.copy(baseline = 2 - off),
                it.copy(size = 88.0001), it.copy(role = grey), it.copy(scaleY = 1 - off),
                it.copy(face = Face.LABEL), it.copy(stroke = off),
            )
        },
        DrawOp.Line("HR", 1.0, 2.0, 29.0, Face.LABEL, text).let {
            it to listOf(
                it.copy(text = "H"), it.copy(x = 1 + off), it.copy(baseline = 2 - off),
                it.copy(size = 29.0001), it.copy(face = Face.CHIP), it.copy(role = grey),
                it.copy(outline = off),
            )
        },
        DrawOp.Box(1.0, 2.0, 3.0, 4.0, 0.5, text).let {
            it to listOf(
                it.copy(l = 1 + off), it.copy(t = 2 + off), it.copy(r = 3 + off),
                it.copy(b = 4 + off), it.copy(radius = 0.5 + off), it.copy(role = grey),
                it.copy(alpha = 0.3),
            )
        },
        DrawOp.Poly(listOf(0.0, 1.0, 2.0, 3.0), text).let {
            it to listOf(
                it.copy(pts = listOf(0.0, 1.0, 2.0, 3 + off)), it.copy(pts = listOf(0.0, 1.0)),
                it.copy(role = grey),
            )
        },
        DrawOp.Icon(IconId("speed"), 1.0, 2.0, 29.0, text).let {
            it to listOf(
                it.copy(id = IconId("bolt")), it.copy(x = 1 + off), it.copy(y = 2 + off),
                it.copy(box = 29.0001), it.copy(role = grey),
            )
        },
        DrawOp.Arc(1.0, 2.0, 3.0, -98.0, 57.0, 4.0, text).let {
            it to listOf(
                it.copy(cx = 1 + off), it.copy(cy = 2 + off), it.copy(r = 3 + off),
                it.copy(startDeg = 262.0), it.copy(sweepDeg = 57 + off), it.copy(width = 4 + off),
                it.copy(role = grey),
            )
        },
        DrawOp.Stroke(listOf(0.0, 1.0, 2.0, 3.0), 2.0, text).let {
            it to listOf(
                it.copy(pts = listOf(0.0, 1 + off, 2.0, 3.0)), it.copy(width = 2 + off),
                it.copy(role = grey), it.copy(round = false),
            )
        },
    )

    @Test
    fun everyFieldOfEveryOpIsCompared() {
        changed.forEach { (op, others) ->
            assertTrue("$op", !differs(listOf(op), listOf(op)))
            others.forEach { assertTrue("$op, $it", differs(listOf(op), listOf(it))) }
        }
        val ops = changed.keys.toList()
        assertTrue(!differs(ops, ops))
        assertTrue(differs(ops, ops.dropLast(1)) && differs(ops.dropLast(1), ops))
        assertTrue(differs(ops, ops.reversed()))
    }

    @Test
    fun aCoordinateMayBeOffByTheToleranceOnly() {
        fun near(e: Double?, a: Double?) = Diff().apply { near("x", e, a) }.lines.isEmpty()
        assertEquals(0.001, Diff.PX, 0.0)
        assertTrue(near(1.0, 1 + Diff.PX / 2) && near(null, null))
        assertTrue(!near(1.0, 1 + off) && !near(null, 0.0) && !near(0.0, null))
        assertTrue(!near(1.0, Double.NaN))
    }

    private companion object {
        const val STRICT = "doppio.strictGen"
    }
}

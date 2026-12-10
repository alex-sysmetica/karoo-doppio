package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Baseline's main ends its advance box half the outline of Bold main value in from the cell's,
 * so its outlined ink ends where its ink ends without bold, over [FakeMetrics], in every cell,
 * Per field and Same for all: a pair, a pair with a chip, a single and the safe plan. Against
 * the same field without Bold main value, at the same sizes, the main, and the second value
 * with it, move left by half the main's outline; the main gains its outline and nothing else
 * changes. The fit counts that room, so where it lacks, a size gives way.
 */
class BoldMainAtInkTest {
    @Test
    fun theValuesMoveLeftByHalfTheMainsOutline() {
        var moved = 0
        var smaller = 0
        val engine = FieldFixtures.engine(FakeMetrics)
        for (m in CellTableGen.all) for ((styleName, style) in STYLES) {
            val cell = engine.cell(m.key)
            for ((contentName, content) in CONTENTS) for ((main, second) in BOLDS) {
                val at = "${m.key} $styleName $contentName $main/$second"
                fun spec(main: Int) = FieldSpec(
                    cell, content, style.copy(mainBold = main, secondBold = second),
                    FieldEnv(false),
                )
                val plain = spec(0)
                val bold = spec(main)
                val pairs = listOf(
                    engine.plan(plain) to engine.plan(bold),
                    engine.safePlan(plain) to engine.safePlan(bold),
                )
                for ((a, b) in pairs) {
                    if (a.fit.main != b.fit.main || a.fit.second != b.fit.second) {
                        val fewer = b.fit.main < a.fit.main || b.fit.second < a.fit.second
                        assertTrue("$at: ${a.fit} to ${b.fit}", fewer)
                        smaller++
                        continue
                    }
                    val wm = BoldStroke.stroke(main, a.fit.main)
                    val dx = -wm / 2
                    assertEquals(at, a.ops.size, b.ops.size)
                    for ((p, q) in a.ops.zip(b.ops)) {
                        val want = if (value(p)) outlined(shifted(p, dx), wm) else p
                        assertEquals(at, plain(want), plain(q))
                        val near = nums(want).zip(nums(q)).all { (x, y) -> abs(x - y) < EXACT }
                        assertTrue("$at: $q, not $want", near)
                    }
                    // The main's outlined ink ends where its ink ends without bold.
                    assertEquals(at, mainInkRight(a), mainInkRight(b), EXACT)
                    moved++
                }
            }
        }
        assertTrue("$moved", moved > 0)
        assertTrue("the moved main never took a size", smaller > 0)
    }

    // The ops.

    /** A value's op: the main's or the second value's, a chip's included. */
    private fun value(op: DrawOp): Boolean {
        val role = when (op) {
            is DrawOp.Glyph -> op.role
            is DrawOp.Box -> op.role
            is DrawOp.Poly -> op.role
            is DrawOp.Line -> op.role
            else -> return false
        }
        return role == ColourRole.Text && op !is DrawOp.Line || role == ColourRole.Secondary ||
            role is ColourRole.ZoneFill || role is ColourRole.ZoneRim || role is ColourRole.ZoneInk
    }

    /** The main's glyphs with Bold main value's outline [wm]: a main's rectangle grows by it. */
    private fun outlined(op: DrawOp, wm: Double): DrawOp {
        val g = wm / 2
        return when {
            op is DrawOp.Glyph && op.role == ColourRole.Text -> op.copy(stroke = wm)
            op is DrawOp.Box && op.role == ColourRole.Text && wm > 0.0 -> op.copy(
                l = op.l - g, t = op.t - g, r = op.r + g, b = op.b + g, radius = op.radius + g,
            )
            else -> op
        }
    }

    /** Where the main's ink ends, its outline included, over [FakeMetrics]. */
    private fun mainInkRight(plan: FieldPlan): Double =
        plan.ops.filterIsInstance<DrawOp.Glyph>().filter { it.role == ColourRole.Text }.maxOf {
            it.x + FakeMetrics.text(it.face, it.size, "${it.ch}").inkRight + it.stroke / 2
        }

    private fun shifted(op: DrawOp, dx: Double): DrawOp = when (op) {
        is DrawOp.Glyph -> op.copy(x = op.x + dx)
        is DrawOp.Box -> op.copy(l = op.l + dx, r = op.r + dx)
        is DrawOp.Poly -> op.copy(pts = op.pts.mapIndexed { i, v -> if (i % 2 == 0) v + dx else v })
        is DrawOp.Line -> op.copy(x = op.x + dx)
        else -> op
    }

    /** An op's numbers, in one order. */
    private fun nums(op: DrawOp): List<Double> = when (op) {
        is DrawOp.Glyph -> listOf(op.x, op.baseline, op.size, op.scaleY, op.stroke)
        is DrawOp.Box -> listOf(op.l, op.t, op.r, op.b, op.radius, op.alpha)
        is DrawOp.Poly -> op.pts
        is DrawOp.Line -> listOf(op.x, op.baseline, op.size, op.outline)
        else -> emptyList()
    }

    /** An op without its numbers. */
    private fun plain(op: DrawOp): DrawOp = when (op) {
        is DrawOp.Glyph -> op.copy(x = 0.0, baseline = 0.0, size = 0.0, scaleY = 0.0, stroke = 0.0)
        is DrawOp.Box -> op.copy(l = 0.0, t = 0.0, r = 0.0, b = 0.0, radius = 0.0, alpha = 0.0)
        is DrawOp.Poly -> op.copy(pts = emptyList())
        is DrawOp.Line -> op.copy(x = 0.0, baseline = 0.0, size = 0.0, outline = 0.0)
        else -> op
    }

    private companion object {
        const val EXACT = 1e-9

        val BOLDS = listOf(1 to 0, 2 to 1, 3 to 0, 3 to 3)

        val STYLES = listOf(
            "per field" to baselineStyle,
            "same" to baselineStyle.copy(mainSize = MainSize.SAME),
        )

        private fun values(second: Second?) = FieldContent.Values(
            name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
            icons = listOf(IconIds.SPEED),
            main = MainText.Text("27.8", live = true),
            second = second,
            nameProbe = NameProbe("27.8", "21.5"),
        )

        val CONTENTS = listOf(
            "text" to values(Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)),
            "chip" to values(
                Second.Zone(6, 7, ZoneKind.POWER, "ZONE", IconIds.LAP_AVG_POWER, live = true),
            ),
            "single" to values(second = null),
        )
    }
}

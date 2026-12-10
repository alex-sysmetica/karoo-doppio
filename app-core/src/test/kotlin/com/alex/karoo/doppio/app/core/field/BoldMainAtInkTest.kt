package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Baseline's main with its outlined ink where its plain ink would end
 * ([BoldLook.baselineMainAtInk]), over [FakeMetrics], in every cell, Per field and Same for all:
 * a pair, a pair with a chip, a single and the safe plan. At the same sizes the main, and the
 * second value with it, move left by half the main's outline and nothing else moves; the fit
 * counts that room, so where it lacks, a size gives way.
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
                fun spec(look: BoldLook) = FieldSpec(
                    cell, content,
                    style.copy(
                        mainBold = main, secondBold = second,
                        secondaryRules = BoldLooks.rules(look),
                    ),
                    FieldEnv(false),
                )
                val box = spec(BoldLook.DEFAULT)
                val ink = spec(AT_INK)
                val pairs = listOf(
                    engine.plan(box) to engine.plan(ink),
                    engine.safePlan(box) to engine.safePlan(ink),
                )
                for ((a, b) in pairs) {
                    if (a.fit.main != b.fit.main || a.fit.second != b.fit.second) {
                        val fewer = b.fit.main < a.fit.main || b.fit.second < a.fit.second
                        assertTrue("$at: ${a.fit} to ${b.fit}", fewer)
                        smaller++
                        continue
                    }
                    val dx = -BoldStroke.stroke(main, a.fit.main) / 2
                    assertEquals(at, a.ops.size, b.ops.size)
                    for ((p, q) in a.ops.zip(b.ops)) {
                        val want = if (value(p)) shifted(p, dx) else p
                        if (dx == 0.0 || !value(p)) {
                            assertEquals(at, want, q)
                        } else {
                            assertEquals(at, plain(want), plain(q))
                            val near = nums(want).zip(nums(q)).all { (x, y) -> abs(x - y) < EXACT }
                            assertTrue("$at: $q, not $want", near)
                        }
                    }
                    if (dx != 0.0) moved++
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

        val AT_INK = BoldLook.DEFAULT.copy(baselineMainAtInk = true)

        val BOLDS = listOf(0 to 0, 1 to 0, 0 to 3, 2 to 1, 3 to 0, 3 to 3)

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

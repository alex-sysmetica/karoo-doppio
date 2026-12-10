package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Baseline's room between the main and its second value under bold, both ways
 * ([BoldLook.gapKeepsInk]), over [FakeMetrics], in every cell, Per field and Same for all:
 *
 * - Off, the room between the advance boxes stays, and the outlines take half of each from the
 *   clear ink between the values.
 * - On, the room grows by half of each outline, a chip's none, and the clear ink stays as
 *   without bold. The fit counts the same room, so a second value is placed where it fitted.
 */
class BoldGapTest {
    /** Off: where the sizes stay, each outline takes half of itself from the clear ink. */
    @Test
    fun theAdvanceGapStaysAndTheInkCloses() {
        var cases = 0
        for (case in cases(listOf("text"))) {
            val off = case.plan(0, 0, PLACES)
            for ((main, second) in BOLDS) {
                val bold = case.plan(main, second, PLACES)
                if (!sameSizes(off, bold)) continue
                cases++
                val outlines =
                    (stroke(bold, ColourRole.Text) + stroke(bold, ColourRole.Secondary)) / 2
                assertEquals(case.at(main, second), inkGap(off) - outlines, inkGap(bold), EXACT)
                // The second value's glyphs stand where they stood without bold.
                assertEquals(case.at(main, second), xs(off), xs(bold))
            }
        }
        assertTrue("$cases", cases > 0)
    }

    /** On: where the sizes stay, the clear ink between the values is as without bold. */
    @Test
    fun theInkGapStays() {
        var cases = 0
        for (case in cases(listOf("text"))) {
            val off = case.plan(0, 0, INK)
            for ((main, second) in BOLDS) {
                val bold = case.plan(main, second, INK)
                if (!sameSizes(off, bold)) continue
                cases++
                assertEquals(case.at(main, second), inkGap(off), inkGap(bold), EXACT)
            }
        }
        assertTrue("$cases", cases > 0)
    }

    /**
     * Between the two ways, at the same sizes, the main stays and the second value moves left by
     * half of both outlines; a chip by half the main's only. Where the sizes differ, the larger
     * room gave up some of them.
     */
    @Test
    fun theSecondValueMovesLeftByHalfOfBothOutlines() {
        var moved = 0
        var smaller = 0
        for (case in cases(listOf("text", "chip"))) {
            for ((main, second) in BOLDS) {
                val places = case.plan(main, second, PLACES)
                val ink = case.plan(main, second, INK)
                val at = case.at(main, second)
                if (!sameSizes(places, ink)) {
                    val fewer = ink.fit.main < places.fit.main || ink.fit.second < places.fit.second
                    assertTrue(at, fewer)
                    smaller++
                    continue
                }
                if (places.fit.second == 0) continue
                val wm = BoldStroke.stroke(main, places.fit.main)
                val ws = if (case.chip) 0.0 else BoldStroke.stroke(second, places.fit.second)
                val dx = -(wm + ws) / 2
                assertEquals(at, ops(places, main = true), ops(ink, main = true))
                val a = ops(places, main = false)
                val b = ops(ink, main = false)
                assertEquals(at, a.size, b.size)
                for ((p, q) in a.zip(b)) {
                    val want = shifted(p, dx)
                    assertEquals(at, plain(want), plain(q))
                    val near = nums(want).zip(nums(q)).all { (x, y) -> abs(x - y) < EXACT }
                    assertTrue("$at: $q, not $want", near)
                }
                if (dx != 0.0) moved++
            }
        }
        assertTrue("$moved", moved > 0)
        assertTrue("the larger room never took a size", smaller > 0)
    }

    /** Without bold both ways plan the same, to the bit. */
    @Test
    fun withoutBoldBothWaysAreOne() {
        for (case in cases(listOf("text", "chip"))) {
            assertEquals(case.at(0, 0), case.plan(0, 0, PLACES), case.plan(0, 0, INK))
        }
    }

    // The cases.

    private class Case(
        val name: String,
        val engine: FieldEngine,
        val cell: Cell,
        val content: FieldContent,
        val style: FieldStyle,
        val chip: Boolean,
    ) {
        fun plan(main: Int, second: Int, look: BoldLook): FieldPlan {
            val bold = style.copy(
                mainBold = main, secondBold = second, secondaryRules = BoldLooks.rules(look),
            )
            return engine.plan(FieldSpec(cell, content, bold, FieldEnv(false)))
        }

        fun at(main: Int, second: Int) = "$name $main/$second"
    }

    private fun cases(contents: List<String>): List<Case> = CellTableGen.all.flatMap { m ->
        val engine = FieldFixtures.engine(FakeMetrics)
        val cell = engine.cell(m.key)
        STYLES.flatMap { (styleName, style) ->
            contents.map {
                Case(
                    "${m.key} $styleName $it", engine, cell, CONTENTS.getValue(it), style,
                    chip = it == "chip",
                )
            }
        }
    }

    // What the ops show, over FakeMetrics: a glyph's ink is its advance box.

    private fun sameSizes(a: FieldPlan, b: FieldPlan) =
        a.fit.main == b.fit.main && a.fit.second == b.fit.second

    private fun glyphs(plan: FieldPlan, role: ColourRole): List<DrawOp.Glyph> =
        plan.ops.filterIsInstance<DrawOp.Glyph>().filter { it.role == role }

    private fun stroke(plan: FieldPlan, role: ColourRole): Double =
        glyphs(plan, role).first().stroke

    /** The clear px from the second value's outlined ink to the main's. */
    private fun inkGap(plan: FieldPlan): Double {
        val second = glyphs(plan, ColourRole.Secondary).maxOf {
            it.x + FakeMetrics.text(it.face, it.size, "${it.ch}").inkRight + it.stroke / 2
        }
        val main = glyphs(plan, ColourRole.Text).minOf {
            it.x - FakeMetrics.text(it.face, it.size, "${it.ch}").inkLeft - it.stroke / 2
        }
        return main - second
    }

    private fun xs(plan: FieldPlan): List<Double> = glyphs(plan, ColourRole.Secondary).map { it.x }

    /** The main's ops, or the second value's: the ops after the header, by colour. */
    private fun ops(plan: FieldPlan, main: Boolean): List<DrawOp> = plan.ops.filter {
        when (it) {
            is DrawOp.Glyph, is DrawOp.Box, is DrawOp.Poly, is DrawOp.Line -> {
                val role = role(it)
                val isMain = role == ColourRole.Text
                val isSecond = role == ColourRole.Secondary || role is ColourRole.ZoneFill ||
                    role is ColourRole.ZoneRim || role is ColourRole.ZoneInk
                if (main) isMain else isSecond
            }
            else -> false
        }
    }

    private fun role(op: DrawOp): ColourRole? = when (op) {
        is DrawOp.Glyph -> op.role
        is DrawOp.Box -> op.role
        is DrawOp.Poly -> op.role
        is DrawOp.Line -> op.role
        else -> null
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

        val PLACES = BoldLook.DEFAULT.copy(gapKeepsInk = false)
        val INK = BoldLook.DEFAULT.copy(gapKeepsInk = true)

        val BOLDS = listOf(1 to 0, 0 to 1, 1 to 2, 2 to 2, 3 to 0, 0 to 3, 3 to 3)

        val STYLES = listOf(
            "per field" to baselineStyle,
            "same" to baselineStyle.copy(mainSize = MainSize.SAME),
        )

        private fun pair(second: Second) = FieldContent.Values(
            name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
            icons = listOf(IconIds.SPEED),
            main = MainText.Text("27.8", live = true),
            second = second,
            nameProbe = NameProbe("27.8", "21.5"),
        )

        val CONTENTS = mapOf(
            "text" to pair(Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)),
            "chip" to pair(
                Second.Zone(6, 7, ZoneKind.POWER, "ZONE", IconIds.LAP_AVG_POWER, live = true),
            ),
        )
    }
}

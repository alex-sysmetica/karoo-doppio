package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Baseline's room between the main and its second value under bold, over [FakeMetrics], in
 * every cell, Per field and Same for all: the room between the advance boxes stays, and the
 * outlines take half of each from the clear ink between the values.
 */
class BoldGapTest {
    /**
     * Where the sizes stay, each outline takes half of itself from the clear ink, and the second
     * value's glyphs stand where they stood without bold, moved left with the main by half its
     * outline.
     */
    @Test
    fun theAdvanceGapStaysAndTheInkCloses() {
        var cases = 0
        for (case in cases()) {
            val off = case.plan(0, 0)
            for ((main, second) in BOLDS) {
                val bold = case.plan(main, second)
                if (!sameSizes(off, bold)) continue
                cases++
                val at = case.at(main, second)
                val wm = stroke(bold, ColourRole.Text)
                val outlines = (wm + stroke(bold, ColourRole.Secondary)) / 2
                assertEquals(at, inkGap(off) - outlines, inkGap(bold), EXACT)
                val moved = xs(off).map { it - wm / 2 }
                assertEquals(at, moved.size, xs(bold).size)
                for ((x, y) in moved.zip(xs(bold))) assertEquals(at, x, y, EXACT)
            }
        }
        assertTrue("$cases", cases > 0)
    }

    // The cases.

    private class Case(
        val name: String,
        val engine: FieldEngine,
        val cell: Cell,
        val content: FieldContent,
        val style: FieldStyle,
    ) {
        fun plan(main: Int, second: Int): FieldPlan {
            val bold = style.copy(mainBold = main, secondBold = second)
            return engine.plan(FieldSpec(cell, content, bold, FieldEnv(false)))
        }

        fun at(main: Int, second: Int) = "$name $main/$second"
    }

    private fun cases(): List<Case> = CellTableGen.all.flatMap { m ->
        val engine = FieldFixtures.engine(FakeMetrics)
        val cell = engine.cell(m.key)
        STYLES.map { (styleName, style) ->
            Case("${m.key} $styleName", engine, cell, PAIR, style)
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

    private companion object {
        const val EXACT = 1e-9

        val BOLDS = listOf(1 to 0, 0 to 1, 1 to 2, 2 to 2, 3 to 0, 0 to 3, 3 to 3)

        val STYLES = listOf(
            "per field" to baselineStyle,
            "same" to baselineStyle.copy(mainSize = MainSize.SAME),
        )

        val PAIR = FieldContent.Values(
            name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
            icons = listOf(IconIds.SPEED),
            main = MainText.Text("27.8", live = true),
            second = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true),
            nameProbe = NameProbe("27.8", "21.5"),
        )
    }
}

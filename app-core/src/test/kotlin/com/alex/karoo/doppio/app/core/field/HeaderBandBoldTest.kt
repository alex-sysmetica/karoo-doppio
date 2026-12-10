package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The header band counts a glyph's outline as ink, over [FakeMetrics]: half the outline above
 * the main's top, and half of it, squeezed as the glyph is, below a header glyph's bottom. In
 * Baseline and in Header, below and above the name.
 */
class HeaderBandBoldTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    @Test
    fun theBandHoldsTheStrokedInk() {
        var cases = 0
        for ((spec, plan) in plans()) {
            val band = plan.headerBandPx
            if (band == 0) continue
            cases++
            val glyphs = plan.ops.filterIsInstance<DrawOp.Glyph>()
            val mainTop = glyphs.filter { it.role == ColourRole.Text }.minOfOrNull { top(it) }
            val inHeader = spec.style.layout == Layout.HEADER
            val headerBottom = glyphs.filter { inHeader && it.role == ColourRole.Secondary }
                .maxOfOrNull { bottom(it) }
            if (headerBottom != null) {
                assertTrue("${spec.cell.m.key}: $headerBottom under $band", headerBottom <= band)
                if (mainTop != null) {
                    assertTrue("${spec.cell.m.key}: main $mainTop", mainTop >= headerBottom)
                }
            }
            if (mainTop != null) assertTrue("${spec.cell.m.key}: main $mainTop", mainTop > band - 1)
        }
        assertTrue("$cases", cases > 0)
    }

    /** The plain band of each bold plan: the outline only ever lowers it to 0 or raises it. */
    @Test
    fun theOutlineGrowsTheBandOrLeavesNone() {
        var grown = 0
        for ((spec, plan) in plans()) {
            val plain = engine.headerBandPx(unstroked(plan), spec)
            val band = plan.headerBandPx
            if (plain == 0) {
                assertEquals("${spec.cell.m.key}", 0, band)
            } else {
                assertTrue("${spec.cell.m.key}: $band from $plain", band == 0 || band >= plain)
            }
            if (band > plain && plain > 0) grown++
        }
        assertTrue("no band grew by an outline", grown > 0)
    }

    /**
     * A main whose plain top is under the band, but whose outline reaches above the header's ink
     * bottom, leaves no band. An outline that stays under the band leaves it as it is.
     */
    @Test
    fun aMainWhoseStrokedTopRisesAboveTheBandGivesZero() {
        var cases = 0
        for ((spec, plan) in plans(bold = 0 to 0)) {
            val band = plan.headerBandPx
            if (band == 0 || plan.ops.any { it is DrawOp.Box && it.role == ColourRole.Text }) {
                continue
            }
            val main = plan.ops.filterIsInstance<DrawOp.Glyph>()
                .filter { it.role == ColourRole.Text }
            if (main.isEmpty()) continue
            cases++
            val top = main.minOf { top(it) }
            // The header's ink bottom is above `band` and below `band - 1`.
            val under = 2 * (top - band)
            if (under >= 0) assertEquals(band, engine.headerBandPx(mainStroke(plan, under), spec))
            val over = 2 * (top - (band - 1)) + 0.5
            assertEquals(0, engine.headerBandPx(mainStroke(plan, over), spec))
        }
        assertTrue("$cases", cases > 0)
    }

    /** A header glyph's outline lowers the band's bottom by half of it, squeezed. */
    @Test
    fun aHeaderGlyphsOutlineLowersTheBand() {
        var cases = 0
        val header = baselineStyle.copy(layout = Layout.HEADER, side = Side.RIGHT)
        for ((spec, plan) in plans(styles = listOf(header), bold = 0 to 0)) {
            val band = plan.headerBandPx
            val second = plan.ops.filterIsInstance<DrawOp.Glyph>()
                .filter { it.role == ColourRole.Secondary }
            if (band == 0 || second.isEmpty()) continue
            val w = 4.0
            val stroked = plan.copy(
                ops = plan.ops.map {
                    if (it is DrawOp.Glyph && it.role == ColourRole.Secondary) {
                        it.copy(stroke = w)
                    } else {
                        it
                    }
                },
            )
            val low = second.maxOf { bottom(it.copy(stroke = w)) }
            val got = engine.headerBandPx(stroked, spec)
            if (got == 0) continue
            cases++
            assertTrue("${spec.cell.m.key}: $got over $low", got >= ceil(low).toInt())
        }
        assertTrue("$cases", cases > 0)
    }

    private fun top(op: DrawOp.Glyph): Double = op.baseline - box(op).ascent - op.stroke / 2

    private fun bottom(op: DrawOp.Glyph): Double =
        op.baseline + box(op).descent * op.scaleY + op.stroke * op.scaleY / 2

    private fun box(op: DrawOp.Glyph): TextBox = FakeMetrics.text(op.face, op.size, "${op.ch}")

    private fun unstroked(plan: FieldPlan): FieldPlan =
        plan.copy(ops = plan.ops.map { if (it is DrawOp.Glyph) it.copy(stroke = 0.0) else it })

    private fun mainStroke(plan: FieldPlan, w: Double): FieldPlan = plan.copy(
        ops = plan.ops.map {
            if (it is DrawOp.Glyph && it.role == ColourRole.Text) it.copy(stroke = w) else it
        },
    )

    private fun plans(
        styles: List<FieldStyle> = allStyles,
        bold: Pair<Int, Int>? = null,
    ): List<Pair<FieldSpec, FieldPlan>> {
        val pairs = bold?.let { listOf(it) } ?: listOf(3 to 3, 3 to 0, 0 to 3, 1 to 2)
        return CellTableGen.all.flatMap { m ->
            val cell = engine.cell(m.key)
            styles.flatMap { style ->
                pairs.flatMap { (main, second) ->
                    val bolder = style.copy(mainBold = main, secondBold = second)
                    contents.map { FieldSpec(cell, it, bolder, FieldEnv(false)) }
                }
            }
        }.map { it to engine.plan(it) }
    }

    private companion object {
        val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
        val zone = Second.Zone(6, 7, ZoneKind.POWER, "ZONE", IconIds.LAP_AVG_POWER, live = true)
        val live = MainText.Text("27.8", live = true)

        val allStyles: List<FieldStyle> = baselineStyle.copy(
            layout = Layout.HEADER,
            side = Side.RIGHT,
        ).let { header ->
            listOf(baselineStyle, header, header.copy(line = Line.ABOVE))
        }

        fun pair(main: MainText, second: Second?) = FieldContent.Values(
            name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
            icons = listOf(IconIds.SPEED),
            main = main,
            second = second,
            nameProbe = NameProbe("27.8", "21.5"),
        )

        val contents: List<FieldContent> = listOf(
            pair(live, text),
            pair(live, second = null),
            pair(live, zone),
            pair(MainText.Text("128", live = true), Second.Text("9", null, live = true)),
            pair(live, Second.Held(text)),
            pair(live, Second.Missing(IconIds.AC_AVG_TIPS_SPEED)),
        )
    }
}

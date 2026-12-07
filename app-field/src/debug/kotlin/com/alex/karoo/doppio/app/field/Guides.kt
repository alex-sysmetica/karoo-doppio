package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What a guide marks. Each kind has one colour and one entry in the legend. */
enum class GuideKind(val label: String) {
    EDGE("Cell edge"),
    MARGIN("Margins"),
    BAND("Header band"),
    ICON("Icons"),
    NAME("Name"),
    MAIN("Main value"),
    SECOND("Second value"),
    SHAPE("Shapes"),
}

/** A box a guide outlines, in cell px. */
data class GuideBox(
    val kind: GuideKind,
    val l: Double,
    val t: Double,
    val r: Double,
    val b: Double,
)

/**
 * A line across the whole cell: [across] true is a horizontal line. [at] is the pixel row or
 * column it covers, in cell px.
 */
data class GuideLine(val kind: GuideKind, val across: Boolean, val at: Double)

/** Every guide of one field. */
data class GuideSet(val boxes: List<GuideBox>, val lines: List<GuideLine>)

/** A box in cell px, the shape [InkMeasure] answers in. */
data class Ink(val l: Double, val t: Double, val r: Double, val b: Double) {
    fun union(o: Ink) = Ink(min(l, o.l), min(t, o.t), max(r, o.r), max(b, o.b))
}

/** Where text puts ink, as the painter draws it. `null` for a text with no ink, a space. */
interface InkMeasure {
    fun line(op: DrawOp.Line): Ink?

    fun glyph(op: DrawOp.Glyph): Ink?
}

/**
 * DEBUG BUILDS ONLY (src/debug): the guides of a field, for the field app's Guides switch:
 * where each element of its plan ends, and the cell's own margins. It reads a plan's ops, which
 * only this module does (module rule 7).
 *
 * - Margins: the cell table's first and last ink column (the icon's left edge and the right
 *   inset), the caps tops of the name lines (one line and two) and the digits' bottom. The
 *   header band: [FieldPlan.headerBandPx] where it is not 0.
 * - Values: each run of glyphs of one role and size on one baseline is one box; `Secondary`
 *   glyphs are the second value, any other the main.
 * - Lines: a zone chip's word, or a line in the `Secondary` role, is the second value; a line
 *   of the drawn name ([FitInfo.name][com.alex.karoo.doppio.app.core.field.FitInfo.name]) is the
 *   name; any other line is the main's words (no data, or an unset tile's hint).
 * - Icons: their square. Every other op: its bounds.
 */
object Guides {
    fun of(plan: FieldPlan, cell: CellMetrics?, ink: InkMeasure): GuideSet {
        val lines = buildList {
            if (cell != null) {
                add(GuideLine(GuideKind.MARGIN, across = false, at = cell.iconLeft.toDouble()))
                val last = plan.w - cell.rightInset - 1
                add(GuideLine(GuideKind.MARGIN, across = false, at = last.toDouble()))
                val caps = (listOf(cell.capsTop1) + cell.capsTop2.orEmpty()).distinct().sorted()
                caps.forEach { add(GuideLine(GuideKind.MARGIN, across = true, at = it.toDouble())) }
                add(GuideLine(GuideKind.MARGIN, across = true, at = cell.digitsBottom.toDouble()))
            }
            if (plan.headerBandPx > 0) {
                add(GuideLine(GuideKind.BAND, across = true, at = plan.headerBandPx.toDouble()))
            }
        }
        val edge = GuideBox(GuideKind.EDGE, 0.0, 0.0, plan.w.toDouble(), plan.h.toDouble())
        val boxes = mutableListOf(edge)
        runs(plan.ops.filterIsInstance<DrawOp.Glyph>(), ink).forEach { run ->
            val kind = if (run.role == ColourRole.Secondary) GuideKind.SECOND else GuideKind.MAIN
            boxes += box(kind, run.ink)
        }
        plan.ops.forEach { op ->
            when (op) {
                is DrawOp.Glyph -> Unit
                is DrawOp.Line -> ink.line(op)?.let { boxes += box(lineKind(op, plan), it) }
                is DrawOp.Icon ->
                    boxes += GuideBox(GuideKind.ICON, op.x, op.y, op.x + op.box, op.y + op.box)
                is DrawOp.Box -> boxes += GuideBox(GuideKind.SHAPE, op.l, op.t, op.r, op.b)
                is DrawOp.Poly -> points(op.pts, 0.0)?.let { boxes += it }
                is DrawOp.Stroke -> points(op.pts, op.width / 2)?.let { boxes += it }
                is DrawOp.Arc -> {
                    val r = op.r + op.width / 2
                    boxes += GuideBox(GuideKind.SHAPE, op.cx - r, op.cy - r, op.cx + r, op.cy + r)
                }
            }
        }
        return GuideSet(boxes, lines)
    }

    private fun lineKind(op: DrawOp.Line, plan: FieldPlan): GuideKind = when {
        op.face == Face.CHIP || op.role == ColourRole.Secondary -> GuideKind.SECOND
        op.text.isNotBlank() && plan.fit.name.contains(op.text.trim()) -> GuideKind.NAME
        else -> GuideKind.MAIN
    }

    private fun box(kind: GuideKind, ink: Ink) = GuideBox(kind, ink.l, ink.t, ink.r, ink.b)

    /** One run of value glyphs: one role, one size, about one baseline. */
    private class Run(val role: ColourRole, val size: Double, val baseline: Double, var ink: Ink)

    private fun runs(glyphs: List<DrawOp.Glyph>, measure: InkMeasure): List<Run> {
        val out = mutableListOf<Run>()
        glyphs.forEach { g ->
            val ink = measure.glyph(g) ?: return@forEach
            val last = out.lastOrNull()
            val sameRun = last != null && last.role == g.role && sameSize(last.size, g.size) &&
                abs(last.baseline - g.baseline) <= g.size / 2
            if (sameRun) {
                last.ink = last.ink.union(ink)
            } else {
                out += Run(g.role, g.size, g.baseline, ink)
            }
        }
        return out
    }

    private fun sameSize(a: Double, b: Double) = (a * 10).roundToInt() == (b * 10).roundToInt()

    private fun points(pts: List<Double>, pad: Double): GuideBox? {
        if (pts.size < 2) return null
        val xs = pts.filterIndexed { i, _ -> i % 2 == 0 }
        val ys = pts.filterIndexed { i, _ -> i % 2 == 1 }
        return GuideBox(
            GuideKind.SHAPE,
            xs.min() - pad,
            ys.min() - pad,
            xs.max() + pad,
            ys.max() + pad,
        )
    }
}

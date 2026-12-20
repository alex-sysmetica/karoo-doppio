package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.model.IconId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What a guide marks. Each kind has one colour and one entry in the legend. [icons]: a kind of
 * the icon guides ([Guides.icons]), shown in their place of every other kind.
 */
/**
 * What a guide marks, and its legend line. [icons]: a kind of the icon guides (Guides show
 * Icons). [legend]: listed in the legend; the House blends verdict's own kinds are not.
 */
enum class GuideKind(val label: String, val icons: Boolean = false, val legend: Boolean = true) {
    EDGE("Cell edge"),
    MARGIN("Margins"),
    BAND("Header band"),
    ICON("Icons"),
    NAME("Name"),
    MAIN("Main value"),
    SECOND("Second value"),
    SHAPE("Shapes"),
    CENTRE_LINE("Centre line", icons = true),
    ICON_EDGES("Icon edges", icons = true),
    ALIGNED("Aligned: main on the name, second on its value", icons = true),
    NOT_ALIGNED("Not aligned", icons = true),
    IDEAL("Ideal place", icons = true),

    // The House blends verdict ([Guides.icons]), against SPEED / AVG SPEED: not drawn.
    MAIN_SHAPE("Main icon's shape", icons = true, legend = false),
    MAIN_CENTRE("Main icon on the name's centre", icons = true, legend = false),
    MAIN_OFF("Main icon's centre, off the name's", icons = true, legend = false),
    ICON_KEPT("Second icon as SPEED / AVG SPEED", icons = true, legend = false),
    ICON_CLOSE("Rows under 3 px apart", icons = true),
    ICON_HOME("Where it should be", icons = true, legend = false),
    ICON_MOVED("Where it is", icons = true, legend = false),
    ICON_UNJUDGED("Second icon not judged", icons = true, legend = false),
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
 * column it covers, in cell px. [dashed]: drawn dashed whatever its kind, an icon's edge.
 */
data class GuideLine(
    val kind: GuideKind,
    val across: Boolean,
    val at: Double,
    val dashed: Boolean = false,
)

/** Every guide of one field. */
data class GuideSet(val boxes: List<GuideBox>, val lines: List<GuideLine>)

/** A box in cell px, the shape [InkMeasure] answers in. */
data class Ink(val l: Double, val t: Double, val r: Double, val b: Double) {
    fun union(o: Ink) = Ink(min(l, o.l), min(t, o.t), max(r, o.r), max(b, o.b))

    /**
     * This ink with an outline [stroke] px wide drawn round it inside `scale(1, scaleY)`, as
     * the painter draws a [DrawOp.Glyph]: half the stroke wider on each side, and half the
     * stroke times [scaleY] taller above and below.
     */
    fun stroked(stroke: Double, scaleY: Double): Ink {
        val across = stroke / 2
        val down = stroke * scaleY / 2
        return Ink(l - across, t - down, r + across, b + down)
    }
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

    /**
     * The icon guides alone. A main icon: its shape's top and last row ([GuideKind.MAIN_SHAPE],
     * always), and its centre, [GuideKind.MAIN_CENTRE] where it is on the centre of the name's
     * capitals plus the cell's icon offset, else [GuideKind.MAIN_OFF] with that centre as
     * [GuideKind.ICON_HOME]. The second value's icon, against [reference], a field planned in the
     * same cell and style whose icons count as in their place (SPEED / AVG SPEED): where its box
     * sits as high, its shape is [GuideKind.ICON_KEPT]; where it does not, its shape at the
     * reference's height is [GuideKind.ICON_HOME] and, dashed, where it is [GuideKind.ICON_MOVED].
     * Where the reference has no second icon (it dropped it in this cell, or did not plan), the
     * second icon is [GuideKind.ICON_UNJUDGED]: there is nothing to judge it against.
     * [close]: the rows' ink comes closer than 3 px, so a second icon in its place is
     * [GuideKind.ICON_CLOSE]. [shape] is a drawing's shape ink in 38 units. The House blends
     * verdict reads these; the screen draws [alignment].
     */
    fun icons(
        plan: FieldPlan,
        reference: FieldPlan?,
        cell: CellMetrics?,
        shape: (IconId) -> InkBox?,
        close: Boolean = false,
    ): GuideSet {
        val now = plan.ops.filterIsInstance<DrawOp.Icon>()
        val ref = reference?.ops?.filterIsInstance<DrawOp.Icon>().orEmpty()
        val refSecondY = ref.getOrNull(secondIcon(ref))?.y
        val second = secondIcon(now)
        val lines = buildList {
            now.forEachIndexed { i, op ->
                if (i != second) {
                    addAll(shapeLines(op, GuideKind.MAIN_SHAPE, shape))
                    val centre = op.y + op.box / 2
                    val want = cell?.let { nameCentre(plan, centre, it) }
                    if (want == null || abs(want - centre) <= CENTRED) {
                        add(GuideLine(GuideKind.MAIN_CENTRE, true, floor(centre)))
                    } else {
                        add(GuideLine(GuideKind.ICON_HOME, true, floor(want)))
                        add(GuideLine(GuideKind.MAIN_OFF, true, floor(centre)))
                    }
                } else if (refSecondY == null) {
                    addAll(shapeLines(op, GuideKind.ICON_UNJUDGED, shape))
                } else if (abs(refSecondY - op.y) <= MOVED) {
                    val kind = if (close) GuideKind.ICON_CLOSE else GuideKind.ICON_KEPT
                    addAll(shapeLines(op, kind, shape))
                } else {
                    addAll(shapeLines(op.copy(y = refSecondY), GuideKind.ICON_HOME, shape))
                    addAll(shapeLines(op, GuideKind.ICON_MOVED, shape))
                }
            }
        }
        return GuideSet(emptyList(), lines)
    }

    /**
     * The icon guides as the screen draws them: the centre of each icon's [drawing], solid, and
     * its top and last row, dashed, [GuideKind.ALIGNED] where that centre is within half a px of
     * where it belongs, else [GuideKind.NOT_ALIGNED] with the same lines where it belongs as
     * [GuideKind.IDEAL]. A main icon belongs on the centre of the name line nearest to it, moved
     * by the cell's icon offset; the second value's icon on the centre of its value's own ink,
     * its digits or its chip's word. [drawing] is the ink an icon is judged by, in 38 units: its
     * shape, marks left out; `null` takes the box. An icon with nothing to measure against counts
     * as aligned. [baseline]: Baseline's icons all stand in the name's row, where the rows'
     * spacing is no question: each icon, the second value's too, is judged on the name's centre,
     * and only its centre is drawn. [fixedSecond]: Header's second icon stands in one place per
     * cell, so it is not judged; it is drawn in this kind ([GuideKind.ALIGNED], or
     * [GuideKind.ICON_CLOSE] where the rows come within 3 px). [drop]: how many px under the
     * name's centre the icons belong (`SecondaryRules.iconDrop`).
     */
    fun alignment(
        plan: FieldPlan,
        cell: CellMetrics?,
        drawing: (IconId) -> InkBox?,
        ink: InkMeasure,
        baseline: Boolean = false,
        fixedSecond: GuideKind? = null,
        drop: Double = 0.0,
    ): GuideSet {
        val icons = plan.ops.filterIsInstance<DrawOp.Icon>()
        val second = if (baseline) -1 else secondIcon(icons)
        val value = secondInk(plan, ink)?.let { (it.t + it.b) / 2 }
        val lines = buildList {
            icons.forEachIndexed { i, op ->
                val box = drawing(op.id) ?: InkBox(0.0, ICON_UNITS)
                val centre = op.y + (box.top + box.bottom) / 2 * (op.box / ICON_UNITS)
                val fixed = if (i == second) fixedSecond else null
                val want = when {
                    fixed != null -> null
                    i == second -> value
                    else -> cell?.let { nameCentre(plan, centre - drop, it) }?.plus(drop)
                }
                val aligned = want == null || abs(want - centre) <= CENTRED
                val kind = fixed ?: if (aligned) GuideKind.ALIGNED else GuideKind.NOT_ALIGNED
                fun lines(at: DrawOp.Icon, k: GuideKind) =
                    if (baseline) iconLines(at, k, drawing).take(1) else iconLines(at, k, drawing)
                addAll(lines(op, kind))
                if (!aligned && want != null) {
                    addAll(lines(op.copy(y = op.y + want - centre), GuideKind.IDEAL))
                }
            }
        }
        return GuideSet(emptyList(), lines)
    }

    /** The centre of an icon's [drawing], solid, and its top and last row, dashed. */
    private fun iconLines(
        op: DrawOp.Icon,
        kind: GuideKind,
        drawing: (IconId) -> InkBox?,
    ): List<GuideLine> {
        val box = drawing(op.id) ?: InkBox(0.0, ICON_UNITS)
        val centre = op.y + (box.top + box.bottom) / 2 * (op.box / ICON_UNITS)
        return listOf(GuideLine(kind, true, floor(centre))) +
            shapeLines(op, kind, drawing).map { it.copy(dashed = true) }
    }

    /** The second value's ink: its glyphs, else its lines (Narrow, or a chip's word). */
    private fun secondInk(plan: FieldPlan, ink: InkMeasure): Ink? {
        val glyphs = runs(plan.ops.filterIsInstance<DrawOp.Glyph>(), ink)
            .filter { it.role == ColourRole.Secondary }
            .map { it.ink }
        val lines = plan.ops.filterIsInstance<DrawOp.Line>()
            .filter { lineKind(it, plan) == GuideKind.SECOND }
            .mapNotNull { ink.line(it) }
        return (glyphs.ifEmpty { lines }).reduceOrNull { a, b -> a.union(b) }
    }

    /**
     * Where a main icon's centre belongs: the centre of the capitals of the name line nearest to
     * [at], moved by the cell's icon offset, as the layouts place the icons, but without
     * Baseline's drop, which [alignment] adds.
     */
    private fun nameCentre(plan: FieldPlan, at: Double, cell: CellMetrics): Double? =
        plan.ops.filterIsInstance<DrawOp.Line>()
            .filter { lineKind(it, plan) == GuideKind.NAME }
            .map { it.baseline - cell.caps / 2.0 + cell.iconDy }
            .minByOrNull { abs(it - at) }

    /**
     * The second value's icon among [icons]: its own role, else the last of two or more; -1 for
     * none.
     */
    fun secondIcon(icons: List<DrawOp.Icon>): Int {
        val own = icons.indexOfFirst { it.role == ColourRole.Secondary }
        if (own >= 0) return own
        val idle = icons.indexOfFirst { it.role == ColourRole.IdleIcon }
        if (idle >= 0 && icons.any { it.role != ColourRole.IdleIcon }) return idle
        return if (icons.size >= 2) icons.lastIndex else -1
    }

    /** The first and the last pixel row of [op]'s shape, as two lines across. */
    private fun shapeLines(
        op: DrawOp.Icon,
        kind: GuideKind,
        shape: (IconId) -> InkBox?,
    ): List<GuideLine> {
        val ink = shape(op.id) ?: InkBox(0.0, ICON_UNITS)
        val k = op.box / ICON_UNITS
        val top = floor(op.y + ink.top * k)
        val last = ceil(op.y + ink.bottom * k) - 1
        return listOf(GuideLine(kind, true, top), GuideLine(kind, true, last))
    }

    /** The side of the box an icon's ink is measured in. */
    private const val ICON_UNITS = 38.0

    /** Under this many px an icon has not moved. */
    private const val MOVED = 0.01

    /** Within this many px a main icon is on the name's centre: the baseline is whole px. */
    private const val CENTRED = 0.5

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

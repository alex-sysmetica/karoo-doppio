package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PathEffect
import android.graphics.RectF
import android.view.View
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.debug.fieldapp.SheetArt.Companion.BOX
import com.alex.karoo.doppio.app.debug.fieldapp.SheetArt.Companion.MIDDLE
import com.alex.karoo.doppio.app.field.IconAnatomy
import com.alex.karoo.doppio.app.field.IconOutline
import com.alex.karoo.doppio.app.field.PartGap
import com.alex.karoo.doppio.app.field.UnitBox
import com.alex.karoo.doppio.app.field.paint.IconMark
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * One icon of a style large, with its guides, for the field app's Icons page: drawn in the units
 * of the 38-unit box over the view box of its style ([SheetFrame]), scaled to the view's width, as
 * tall as that box's shape.
 *
 * - Under the icon, as [layers] shows them: the unit grid, the box's centre lines and the box.
 * - The icon, by [IconMark] as a field draws it, in [SheetColours.fg]; faint with [seeThrough].
 *   Over it, with [SheetLayer.PLAIN], the plain icon of its family as an outline.
 * - The lines its marks stand on ([SharedLine]), each coloured by its fit, with where it is.
 * - The edges of the shape and of each mark, with their numbers: the shape's left of it and under
 *   it, a mark's right of it and above it, or under it for a low mark.
 * - The smallest gap between the shape and each mark ([PartGap]): a line from one to the other
 *   with a tick across each end, its length in units beside it, on a halo of the card's ground.
 *
 * Strokes are in units, so they scale with the sheet; numbers are drawn in px at a size in units,
 * so they stay sharp at every size, written by [IconNumbers.fmt]. The gaps and the plain icon's
 * outline wait for the first draw that shows them. A switch of [layers], [seeThrough] or [colours]
 * only draws again. Main thread only, as [art], [marks] and [outline].
 */
@SuppressLint("ViewConstructor")
class IconSheetView(
    context: Context,
    private val art: SheetArt,
    private val marks: IconMark,
    private val outline: IconOutline,
    private val sheet: SheetFrame,
) : View(context) {
    /** The layers drawn. */
    var layers: SheetLayers = SheetLayers.DEFAULT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** The icon faint, so the guides under and over it read. */
    var seeThrough: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    var colours: SheetColours = SheetColours.LIGHT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private val frame = UnitFrame(VB_X, VB_Y, sheet.width, VB_H)
    private var id: IconId? = null
    private var plainId: IconId? = null
    private var plainOutline: IconOutline.Area? = null
    private var plainMade = false
    private var anatomy: IconAnatomy? = null
    private var lines: List<SharedLine> = emptyList()
    private var gapLabels: FloatArray? = null

    /**
     * Shows the drawing [id], built as [anatomy] says, its marks on [lines], with the plain icon
     * [plain] behind it where [SheetLayer.PLAIN] is on (none for `null` or for [id] itself).
     */
    fun bind(id: IconId, anatomy: IconAnatomy, lines: List<SharedLine>, plain: IconId?) {
        this.id = id
        this.anatomy = anatomy
        this.lines = lines
        plainId = plain?.takeIf { it != id }
        plainOutline = null
        plainMade = false
        gapLabels = null
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val given = MeasureSpec.getSize(widthMeasureSpec)
        val wide = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            (DEFAULT_DP * resources.displayMetrics.density).roundToInt()
        } else {
            given
        }
        val inner = (wide - paddingLeft - paddingRight).coerceAtLeast(0)
        val tall = frame.heightFor(inner.toFloat()).roundToInt() + paddingTop + paddingBottom
        setMeasuredDimension(wide, resolveSize(tall, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val inner = (w - paddingLeft - paddingRight).coerceAtLeast(0)
        frame.fit(paddingLeft.toFloat(), paddingTop.toFloat(), inner.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        val id = id ?: return
        val anatomy = anatomy ?: return
        val c = colours
        val save = frame.enter(canvas)
        art.squares(canvas, layers, c)
        marks.draw(canvas, id, ICON_BOX, if (seeThrough) faint(c.fg) else c.fg)
        if (SheetLayer.PLAIN in layers) plain()?.outline(canvas, c.plain, PLAIN_W)
        canvas.restoreToCount(save)
        if (SheetLayer.SHAPE_EDGES in layers) shapeEdges(canvas, c, anatomy.shape)
        if (SheetLayer.MARK_EDGES in layers) {
            anatomy.marks.forEach { markEdges(canvas, c, it.box) }
        }
        if (SheetLayer.LINES in layers) lines.forEach { shared(canvas, c, it) }
        if (SheetLayer.GAPS in layers) {
            anatomy.gaps.forEachIndexed { i, gap -> gap(canvas, c, gap, labels(anatomy.gaps), i) }
        }
    }

    /** The plain icon's outline, made the first time it is drawn; `null` for none. */
    private fun plain(): IconOutline.Area? {
        if (!plainMade) {
            plainOutline = plainId?.let(outline::of)
            plainMade = true
        }
        return plainOutline
    }

    private fun labels(gaps: List<PartGap>): FloatArray = gapLabels ?: FloatArray(
        gaps.size * GAP_FLOATS,
    ).also { out ->
        gaps.forEachIndexed { i, gap -> label(gap, out, i * GAP_FLOATS) }
        gapLabels = out
    }

    /** One shared line across the sheet, in its fit's colour, where it is at its end. */
    private fun shared(canvas: Canvas, c: SheetColours, line: SharedLine) {
        val argb = when (line.fit) {
            LineFit.ON -> c.ok
            LineFit.OWN -> c.own
            LineFit.OFF -> c.off
        }
        across(canvas, line.edge, line.at, argb, LINE_W, SheetArt.LINE_DASH)
        number(canvas, line.edge, line.at, argb)
    }

    private fun shapeEdges(canvas: Canvas, c: SheetColours, s: UnitBox) {
        UnitEdge.entries.forEach {
            across(canvas, it, it.of(s), c.edge, EDGE_W, SheetArt.EDGE_DASH)
        }
        if (SheetLayer.NUMBERS !in layers) return
        val left = Paint.Align.LEFT
        val centre = Paint.Align.CENTER
        listOf(s.t, s.b).forEach {
            val words = IconNumbers.fmt(it, 1)
            art.text(canvas, frame, words, NUMBER_LEFT, it + DROP, SIZE, c.muted, left)
        }
        listOf(s.l, s.r).forEach {
            val words = IconNumbers.fmt(it, 1)
            art.text(canvas, frame, words, it, NUMBER_UNDER, SIZE, c.muted, centre)
        }
    }

    /** A mark's four edges; the number of one that is a shared line shown is the line's. */
    private fun markEdges(canvas: Canvas, c: SheetColours, box: UnitBox) {
        UnitEdge.entries.forEach { edge ->
            val at = edge.of(box)
            if (SheetLayer.LINES in layers && lines.any { same(it, edge, at) }) return@forEach
            across(canvas, edge, at, c.edge, EDGE_W, SheetArt.EDGE_DASH)
            number(canvas, edge, at, c.muted, low = (box.t + box.b) / 2 > MIDDLE)
        }
    }

    /** A line of the sheet at the unit [at]: level for a top or a bottom, else upright. */
    private fun across(
        canvas: Canvas,
        edge: UnitEdge,
        at: Double,
        argb: Int,
        width: Float,
        dash: PathEffect,
    ) {
        val save = frame.enter(canvas)
        val v = at.toFloat()
        when (edge) {
            UnitEdge.TOP, UnitEdge.BOTTOM ->
                art.line(canvas, LINE_LEFT, v, sheet.lineRight, v, argb, width, dash)
            UnitEdge.LEFT, UnitEdge.RIGHT ->
                art.line(canvas, v, LINE_TOP, v, LINE_BOTTOM, argb, width, dash)
        }
        canvas.restoreToCount(save)
    }

    /**
     * Where a line is: right of it for a level one, above it for an upright one, or under it for
     * a [low] mark's, clear of the numbers of the mark above.
     */
    private fun number(
        canvas: Canvas,
        edge: UnitEdge,
        at: Double,
        argb: Int,
        low: Boolean = false,
    ) {
        if (SheetLayer.NUMBERS !in layers) return
        val words = IconNumbers.fmt(at)
        val y = if (low) NUMBER_BELOW else NUMBER_ABOVE
        when (edge) {
            UnitEdge.TOP, UnitEdge.BOTTOM -> {
                val x = sheet.lineRight + NUMBER_GAP
                art.text(canvas, frame, words, x, at + DROP, SIZE, argb, Paint.Align.LEFT)
            }
            UnitEdge.LEFT ->
                art.text(canvas, frame, words, at, y, SIZE, argb, Paint.Align.RIGHT)
            UnitEdge.RIGHT ->
                art.text(canvas, frame, words, at, y, SIZE, argb, Paint.Align.LEFT)
        }
    }

    /** The [i]th gap: its line with a tick across each end, its length to the outer side. */
    private fun gap(canvas: Canvas, c: SheetColours, g: PartGap, labels: FloatArray, i: Int) {
        val x0 = g.a.x.toFloat()
        val y0 = g.a.y.toFloat()
        val x1 = g.b.x.toFloat()
        val y1 = g.b.y.toFloat()
        val at = i * GAP_FLOATS
        val nx = labels[at]
        val ny = labels[at + 1]
        val save = frame.enter(canvas)
        art.line(canvas, x0, y0, x1, y1, c.gap, GAP_W)
        art.line(canvas, x0 - nx, y0 - ny, x0 + nx, y0 + ny, c.gap, GAP_W)
        art.line(canvas, x1 - nx, y1 - ny, x1 + nx, y1 + ny, c.gap, GAP_W)
        canvas.restoreToCount(save)
        if (SheetLayer.NUMBERS !in layers) return
        val x = labels[at + 2].toDouble()
        val y = labels[at + 3].toDouble()
        val words = IconNumbers.fmt(g.units)
        art.text(canvas, frame, words, x, y, SIZE, c.gap, Paint.Align.CENTER, true, c.panel)
    }

    companion object {
        /** The view box's left, top and height, in units, for both styles. */
        const val VB_X = -7.5f
        const val VB_Y = -10.5f
        const val VB_H = 62.5f

        /** The width the sheet takes where its parent sets none, in dp. */
        private const val DEFAULT_DP = 340f

        private val ICON_BOX = RectF(0f, 0f, BOX, BOX)

        /** The icon's alpha with See-through. */
        private const val SEE_THROUGH = 0.3f

        // Widths in units.
        private const val PLAIN_W = 0.35f
        private const val EDGE_W = 0.22f
        private const val LINE_W = 0.3f
        private const val GAP_W = 0.5f

        // Where the lines run, in units.
        private const val LINE_LEFT = -4f
        private const val LINE_TOP = -6.4f
        private const val LINE_BOTTOM = 45f

        // Where the numbers stand and how tall they are, in units.
        private const val SIZE = 2.8f
        private const val DROP = 0.95
        private const val NUMBER_LEFT = -7.2
        private const val NUMBER_UNDER = 51.2
        private const val NUMBER_ABOVE = -7.2
        private const val NUMBER_BELOW = 47.9
        private const val NUMBER_GAP = 0.8

        /** A gap's number: out from its middle by this, plus this times its slant across. */
        private const val GAP_OUT = 2.6
        private const val GAP_SLANT = 1.2
        private const val GAP_DROP = 1.0

        /** Per gap: the unit normal across it, then where its number stands. */
        private const val GAP_FLOATS = 4

        private fun same(line: SharedLine, edge: UnitEdge, at: Double): Boolean =
            line.edge == edge && abs(line.at - at) <= LegendMarks.TOLERANCE

        private fun faint(argb: Int): Int {
            val alpha = (Color.alpha(argb) * SEE_THROUGH).roundToInt()
            return (argb and 0x00FFFFFF) or (alpha shl 24)
        }

        /**
         * Writes into [out] at [at] the unit normal of [gap]'s line, then where its number
         * stands: out from the line's middle, to the side away from the box's middle.
         */
        private fun label(gap: PartGap, out: FloatArray, at: Int) {
            val dx = gap.b.x - gap.a.x
            val dy = gap.b.y - gap.a.y
            val length = hypot(dx, dy).takeIf { it > 0.0 } ?: 1.0
            val nx = -dy / length
            val ny = dx / length
            val mx = (gap.a.x + gap.b.x) / 2
            val my = (gap.a.y + gap.b.y) / 2
            val side = if ((mx - MIDDLE) * nx + (my - MIDDLE) * ny >= 0) 1 else -1
            val o = GAP_OUT + abs(nx) * GAP_SLANT
            out[at] = nx.toFloat()
            out[at + 1] = ny.toFloat()
            out[at + 2] = (mx + nx * o * side).toFloat()
            out[at + 3] = (my + ny * o * side + GAP_DROP).toFloat()
        }
    }
}

/**
 * How wide a sheet is for a style, in units: where its level lines end ([lineRight]) and the view
 * box's [width]. Header's legend stands right of the box, so its sheet is wider.
 */
enum class SheetFrame(val lineRight: Float, val width: Float) {
    HEADER(lineRight = 53f, width = 70f),
    BASELINE(lineRight = 44f, width = 61f),
    ;

    companion object {
        fun of(set: IconSet): SheetFrame = when (set) {
            IconSet.HEADER -> HEADER
            IconSet.BASELINE -> BASELINE
        }
    }
}

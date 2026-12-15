package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.debug.fieldapp.SheetArt.Companion.BOX
import com.alex.karoo.doppio.app.debug.fieldapp.SheetArt.Companion.MIDDLE
import com.alex.karoo.doppio.app.field.IconAnatomy
import com.alex.karoo.doppio.app.field.IconOutline
import com.alex.karoo.doppio.app.field.MarkBox
import com.alex.karoo.doppio.app.field.PartGap
import com.alex.karoo.doppio.app.field.UnitBox
import com.alex.karoo.doppio.app.field.paint.IconMark
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * One value icon large, with its guides, for the field app's Icons page: drawn in the units of
 * the 38-unit box over the view box −7.5 −10.5 60 62.5, scaled to the view's width, as tall as
 * that box's shape.
 *
 * - Under the icon, as [layers] shows them: the unit grid, the box's centre lines, the room for
 *   marks 1 unit past the box, dashed, and the box.
 * - The icon, by [IconMark] as a field draws it, in [SheetColours.fg]; faint with [seeThrough].
 *   Over it, with [SheetLayer.PLAIN], the plain icon of its family as an outline.
 * - The shape's edges with their numbers: the shape without its marks, or the whole ink where it
 *   has none ([IconAnatomy.base], else [IconAnatomy.ink]).
 * - Each mark's edges, each coloured by how it stands against the same edge of its kind on every
 *   icon ([Fit]), with their numbers; under the box, a bottom mark's width.
 * - The smallest gaps between its parts ([PartGap]): a line from one part to the other with a
 *   tick across each end, its length in units beside it, on a halo of the card's ground.
 *
 * Strokes are in units, so they scale with the sheet; numbers are drawn in px at a size in units,
 * so they stay sharp at every size, written by [IconNumbers.fmt]. Everything is worked out in
 * [bind] but the plain icon's outline, which waits for the first draw that shows it: few sheets
 * ever do. A switch of [layers], [seeThrough] or [colours] only draws again. Main thread only, as
 * [art], [marks] and [outline].
 */
@SuppressLint("ViewConstructor")
class IconSheetView(
    context: Context,
    private val art: SheetArt,
    private val marks: IconMark,
    private val outline: IconOutline,
) : View(context) {
    /** A side of a mark's box. */
    enum class Edge { LEFT, TOP, RIGHT, BOTTOM }

    /**
     * How an edge of a mark stands: on the place every mark of its kind shares ([ALIGNED]), in
     * a place of its own on purpose ([OWN]), or off its kind's place ([OFF]).
     */
    enum class Fit { ALIGNED, OWN, OFF }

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

    private val frame = UnitFrame(VB_X, VB_Y, VB_W, VB_H)
    private var id: IconId? = null
    private var plainId: IconId? = null
    private var plainOutline: IconOutline.Area? = null
    private var plainMade = false
    private var shape: UnitBox? = null
    private var shapeNumbers: Array<String> = emptyArray()
    private var markBoxes: List<UnitBox> = emptyList()
    private var fits: Array<Fit> = emptyArray()
    private var markNumbers: Array<String> = emptyArray()
    private var gaps: List<PartGap> = emptyList()
    private var gapLabels: FloatArray = FloatArray(0)
    private var gapNumbers: Array<String> = emptyArray()

    /**
     * Shows the icon [id], built as [anatomy] says, with the plain icon [plain] behind it where
     * [SheetLayer.PLAIN] is on (none for `null` or for [id] itself). [fit] says how each edge of
     * each mark stands; by default a mark is [Fit.OWN] where it is [MarkBox.own], else
     * [Fit.ALIGNED]. Without an anatomy only the squares and the icon are drawn.
     */
    fun bind(
        id: IconId,
        anatomy: IconAnatomy?,
        plain: IconId?,
        fit: (MarkBox, Edge) -> Fit = BY_OWN,
    ) {
        this.id = id
        plainId = plain?.takeIf { it != id }
        plainOutline = null
        plainMade = false
        val shape = anatomy?.let { it.base ?: it.ink }
        this.shape = shape
        shapeNumbers = shape?.let { s ->
            arrayOf(s.l, s.t, s.r, s.b).map { IconNumbers.fmt(it, 1) }.toTypedArray()
        } ?: emptyArray()
        val marks = anatomy?.marks.orEmpty()
        markBoxes = marks.map { it.box }
        fits = Array(marks.size * EDGES.size) { fit(marks[it / EDGES.size], edge(it)) }
        markNumbers = Array(marks.size * NUMBERS_PER_MARK) { i ->
            val b = marks[i / NUMBERS_PER_MARK].box
            when (i % NUMBERS_PER_MARK) {
                0 -> IconNumbers.fmt(b.l)
                1 -> IconNumbers.fmt(b.t)
                2 -> IconNumbers.fmt(b.r)
                3 -> IconNumbers.fmt(b.b)
                else -> IconNumbers.fmt(b.r - b.l)
            }
        }
        gaps = anatomy?.gaps.orEmpty()
        gapLabels = FloatArray(gaps.size * GAP_FLOATS)
        gaps.forEachIndexed { i, gap -> label(gap, gapLabels, i * GAP_FLOATS) }
        gapNumbers = Array(gaps.size) { IconNumbers.fmt(gaps[it].units, 1) }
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
        val c = colours
        val save = frame.enter(canvas)
        art.squares(canvas, layers, c)
        val ink = if (seeThrough) faint(c.fg) else c.fg
        marks.draw(canvas, id, ICON_BOX, ink)
        if (SheetLayer.PLAIN in layers) plain()?.outline(canvas, c.plain, PLAIN_W)
        canvas.restoreToCount(save)
        if (SheetLayer.SHAPE_EDGES in layers) shapeEdges(canvas, c)
        if (SheetLayer.MARK_EDGES in layers) {
            for (i in markBoxes.indices) markEdges(canvas, c, i)
        }
        if (SheetLayer.GAPS in layers) {
            for (i in gaps.indices) gap(canvas, c, i)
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

    /** The shape's edges across the sheet, dashed, its numbers left of it and under it. */
    private fun shapeEdges(canvas: Canvas, c: SheetColours) {
        val s = shape ?: return
        val l = s.l.toFloat()
        val t = s.t.toFloat()
        val r = s.r.toFloat()
        val b = s.b.toFloat()
        val save = frame.enter(canvas)
        art.line(canvas, LINE_LEFT, t, LINE_RIGHT, t, c.edge, EDGE_W, SheetArt.EDGE_DASH)
        art.line(canvas, LINE_LEFT, b, LINE_RIGHT, b, c.edge, EDGE_W, SheetArt.EDGE_DASH)
        art.line(canvas, l, SHAPE_TOP, l, SHAPE_BOTTOM, c.edge, EDGE_W, SheetArt.EDGE_DASH)
        art.line(canvas, r, SHAPE_TOP, r, SHAPE_BOTTOM, c.edge, EDGE_W, SheetArt.EDGE_DASH)
        canvas.restoreToCount(save)
        if (SheetLayer.NUMBERS !in layers) return
        val n = shapeNumbers
        val left = Paint.Align.LEFT
        val centre = Paint.Align.CENTER
        art.text(canvas, frame, n[1], NUMBER_LEFT, s.t + SHAPE_DROP, SHAPE_SIZE, c.muted, left)
        art.text(canvas, frame, n[3], NUMBER_LEFT, s.b + SHAPE_DROP, SHAPE_SIZE, c.muted, left)
        art.text(canvas, frame, n[0], s.l, NUMBER_UNDER, SHAPE_SIZE, c.muted, centre)
        art.text(canvas, frame, n[2], s.r, NUMBER_UNDER, SHAPE_SIZE, c.muted, centre)
    }

    /**
     * The [i]th mark's four edges across the sheet, each in its fit's colour, with their numbers:
     * the top and the bottom right of the box, the left and the right above it for a top mark
     * and under it for a bottom one. A bottom mark's width under the box.
     */
    private fun markEdges(canvas: Canvas, c: SheetColours, i: Int) {
        val box = markBoxes[i]
        val l = box.l.toFloat()
        val t = box.t.toFloat()
        val r = box.r.toFloat()
        val b = box.b.toFloat()
        val left = fitColour(c, i, Edge.LEFT)
        val top = fitColour(c, i, Edge.TOP)
        val right = fitColour(c, i, Edge.RIGHT)
        val bottom = fitColour(c, i, Edge.BOTTOM)
        val save = frame.enter(canvas)
        art.line(canvas, LINE_LEFT, t, LINE_RIGHT, t, top, MARK_W, SheetArt.MARK_DASH)
        art.line(canvas, LINE_LEFT, b, LINE_RIGHT, b, bottom, MARK_W, SheetArt.MARK_DASH)
        art.line(canvas, l, MARK_TOP, l, MARK_BOTTOM, left, MARK_W, SheetArt.MARK_DASH)
        art.line(canvas, r, MARK_TOP, r, MARK_BOTTOM, right, MARK_W, SheetArt.MARK_DASH)
        canvas.restoreToCount(save)
        val numbers = SheetLayer.NUMBERS in layers
        val n = markNumbers
        val at = i * NUMBERS_PER_MARK
        if (numbers) {
            val y = if (low(box)) NUMBER_BELOW else NUMBER_ABOVE
            val start = Paint.Align.LEFT
            val end = Paint.Align.RIGHT
            art.text(canvas, frame, n[at + 1], NUMBER_RIGHT, box.t + 1, MARK_SIZE, top, start)
            art.text(canvas, frame, n[at + 3], NUMBER_RIGHT, box.b + 1, MARK_SIZE, bottom, start)
            art.text(canvas, frame, n[at], box.l + NUMBER_IN, y, MARK_SIZE, left, end)
            art.text(canvas, frame, n[at + 2], box.r - NUMBER_IN, y, MARK_SIZE, right, start)
        }
        if (!low(box)) return
        val dim = frame.enter(canvas)
        art.line(canvas, l, WIDTH_TICK_TOP, l, WIDTH_TICK_BOTTOM, c.fg, WIDTH_W)
        art.line(canvas, r, WIDTH_TICK_TOP, r, WIDTH_TICK_BOTTOM, c.fg, WIDTH_W)
        art.line(canvas, l, WIDTH_LINE, r, WIDTH_LINE, c.fg, WIDTH_W)
        canvas.restoreToCount(dim)
        if (!numbers) return
        val span = n[at + 4]
        val x = box.l - 1
        art.text(canvas, frame, span, x, WIDTH_BASE, MARK_SIZE, c.fg, Paint.Align.RIGHT, true)
    }

    /** The [i]th gap: its line with a tick across each end, its length to the outer side. */
    private fun gap(canvas: Canvas, c: SheetColours, i: Int) {
        val g = gaps[i]
        val x0 = g.a.x.toFloat()
        val y0 = g.a.y.toFloat()
        val x1 = g.b.x.toFloat()
        val y1 = g.b.y.toFloat()
        val at = i * GAP_FLOATS
        val nx = gapLabels[at]
        val ny = gapLabels[at + 1]
        val save = frame.enter(canvas)
        art.line(canvas, x0, y0, x1, y1, c.gap, GAP_W)
        art.line(canvas, x0 - nx, y0 - ny, x0 + nx, y0 + ny, c.gap, GAP_W)
        art.line(canvas, x1 - nx, y1 - ny, x1 + nx, y1 + ny, c.gap, GAP_W)
        canvas.restoreToCount(save)
        if (SheetLayer.NUMBERS !in layers) return
        val x = gapLabels[at + 2].toDouble()
        val y = gapLabels[at + 3].toDouble()
        val text = gapNumbers[i]
        art.text(canvas, frame, text, x, y, MARK_SIZE, c.gap, Paint.Align.CENTER, true, c.panel)
    }

    private fun fitColour(c: SheetColours, mark: Int, edge: Edge): Int =
        when (fits[mark * EDGES.size + edge.ordinal]) {
            Fit.ALIGNED -> c.ok
            Fit.OWN -> c.own
            Fit.OFF -> c.off
        }

    companion object {
        /** A mark's fit by its own flag alone: [Fit.OWN] where it keeps its own place. */
        val BY_OWN: (MarkBox, Edge) -> Fit = { mark, _ -> if (mark.own) Fit.OWN else Fit.ALIGNED }

        /** The view box, in units: left, top, width, height. */
        const val VB_X = -7.5f
        const val VB_Y = -10.5f
        const val VB_W = 60f
        const val VB_H = 62.5f

        /** The width the sheet takes where its parent sets none, in dp. */
        private const val DEFAULT_DP = 340f

        private val EDGES = Edge.entries
        private val ICON_BOX = RectF(0f, 0f, BOX, BOX)

        /** The icon's alpha with See-through. */
        private const val SEE_THROUGH = 0.3f

        // Widths in units.
        private const val PLAIN_W = 0.35f
        private const val EDGE_W = 0.22f
        private const val MARK_W = 0.26f
        private const val WIDTH_W = 0.35f
        private const val GAP_W = 0.5f

        // Where the lines run, in units.
        private const val LINE_LEFT = -4f
        private const val LINE_RIGHT = 43f
        private const val SHAPE_TOP = -6f
        private const val SHAPE_BOTTOM = 48f
        private const val MARK_TOP = -6.4f
        private const val MARK_BOTTOM = 44.4f
        private const val WIDTH_TICK_TOP = 41f
        private const val WIDTH_TICK_BOTTOM = 43.2f
        private const val WIDTH_LINE = 42.1f

        // Where the numbers stand and how tall they are, in units.
        private const val SHAPE_SIZE = 2.7f
        private const val MARK_SIZE = 2.9f
        private const val SHAPE_DROP = 0.9
        private const val NUMBER_LEFT = -7.2
        private const val NUMBER_UNDER = 50.9
        private const val NUMBER_RIGHT = 43.8
        private const val NUMBER_ABOVE = -7.2
        private const val NUMBER_BELOW = 47.4
        private const val NUMBER_IN = 1.4
        private const val WIDTH_BASE = 43.1

        /** A gap's number: out from its middle by this, plus this times its slant across. */
        private const val GAP_OUT = 2.6
        private const val GAP_SLANT = 1.2
        private const val GAP_DROP = 1.0

        /** Per mark: its left, top, right and bottom, then its width. */
        private const val NUMBERS_PER_MARK = 5

        /** Per gap: the unit normal across it, then where its number stands. */
        private const val GAP_FLOATS = 4

        private fun edge(i: Int): Edge = EDGES[i % EDGES.size]

        /** A bottom mark: its box's middle under the box's. */
        private fun low(box: UnitBox): Boolean = (box.t + box.b) / 2 > MIDDLE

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

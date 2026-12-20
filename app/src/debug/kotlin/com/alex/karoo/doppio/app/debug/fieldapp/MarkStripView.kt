package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.debug.fieldapp.SheetArt.Companion.BOX
import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.IconPaint
import com.alex.karoo.doppio.app.field.IconPath
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.field.paint.IconMark
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Every mark of a style once ([groups]), side by side at the height it has in its icon, for the
 * field app's Icons page: the top and the bottom of the 38-unit box and the level lines the marks
 * share run through them all, each with where it is. Under each mark its name, its width and
 * height, where its line is and how many icons carry it. Drawn in units, scaled to the view's
 * width; a change of [colours] only draws again. Main thread only, as [art].
 */
@SuppressLint("ViewConstructor")
class MarkStripView(
    context: Context,
    private val art: SheetArt,
    private val groups: List<MarkGroup>,
) : View(context) {
    var colours: SheetColours = SheetColours.LIGHT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** Each mark alone, by a made-up id, so the one drawer of icons draws it. */
    private val ids = groups.indices.map { IconId("mark_$it") }
    private val marks = IconMark(
        object : IconPaths {
            override fun of(id: IconId): IconPath? = groups.getOrNull(ids.indexOf(id))?.let {
                IconPath(it.mark.d, IconPaint.Fill(evenOdd = true), IconOrigin.OWN)
            }
        },
    )
    private val box = RectF()

    /** The level lines of all the marks, each once, from the top down. */
    private val lines: List<SharedLine> = groups.flatMap { it.lines }
        .filter { it.edge == UnitEdge.TOP || it.edge == UnitEdge.BOTTOM }
        .distinctBy { it.edge to (it.at * 10).roundToInt() }
        .sortedBy { it.at }

    /** Where each line's number stands: at its line, or lower, clear of the number above it. */
    private val numbers: List<Double> =
        lines.runningFold(Double.NEGATIVE_INFINITY) { above, line -> max(line.at, above + APART) }
            .drop(1)

    private val width = LEFT + groups.size * COLUMN + RIGHT
    private val frame = UnitFrame(-LEFT, TOP, width, HEIGHT)

    init {
        contentDescription = groups.joinToString("; ") { group ->
            listOf(group.label, size(group), place(group), count(group)).joinToString(", ")
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val most = (width * MOST_DP * resources.displayMetrics.density).roundToInt()
        val wide = MeasureSpec.getSize(widthMeasureSpec).coerceAtMost(most)
        val tall = frame.heightFor(wide.toFloat()).roundToInt()
        setMeasuredDimension(wide, resolveSize(tall, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        frame.fit(0f, 0f, w.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        val c = colours
        val end = groups.size * COLUMN
        val save = frame.enter(canvas)
        listOf(0f, BOX).forEach { art.line(canvas, 0f, it, end, it, c.box, SheetArt.BOX_W) }
        lines.forEach {
            val y = it.at.toFloat()
            art.line(canvas, 0f, y, end, y, colour(c, it.fit), LINE_W, SheetArt.LINE_DASH)
        }
        groups.forEachIndexed { i, group ->
            val x = centre(i) - ((group.mark.box.l + group.mark.box.r) / 2).toFloat()
            box.set(x, 0f, x + BOX, BOX)
            marks.draw(canvas, ids[i], box, c.fg)
        }
        canvas.restoreToCount(save)
        lines.forEachIndexed { i, line ->
            val words = IconNumbers.fmt(line.at)
            val x = (end + NUMBER_GAP).toDouble()
            val argb = colour(c, line.fit)
            art.text(canvas, frame, words, x, numbers[i] + DROP, SIZE, argb, Paint.Align.LEFT)
        }
        groups.forEachIndexed { i, group ->
            val x = centre(i).toDouble()
            val centre = Paint.Align.CENTER
            art.text(canvas, frame, group.label, x, NAME_Y, SIZE, c.fg, centre, heavy = true)
            listOf(size(group), place(group), count(group)).forEachIndexed { k, words ->
                val y = NAME_Y + (k + 1) * ROW
                art.text(canvas, frame, words, x, y, SIZE, c.muted, centre)
            }
        }
    }

    private fun centre(i: Int): Float = (i + 0.5f) * COLUMN

    private fun colour(c: SheetColours, fit: LineFit): Int = when (fit) {
        LineFit.ON -> c.ok
        LineFit.OWN -> c.own
        LineFit.OFF -> c.off
    }

    private companion object {
        // The view box, in units: room left of the first mark and for the lines' numbers right.
        const val LEFT = 1f
        const val RIGHT = 10f
        const val TOP = -7f
        const val HEIGHT = 65f

        /** A mark's column. */
        const val COLUMN = 25f

        /** The most dp a unit takes: no wider than this on a wide page. */
        const val MOST_DP = 5.4f

        const val LINE_W = 0.3f
        const val NUMBER_GAP = 0.8f
        const val SIZE = 2.6f
        const val DROP = 0.9

        /** The least from one number down to the next. */
        const val APART = 2.9

        const val NAME_Y = 46.0
        const val ROW = 3.6

        fun size(group: MarkGroup): String =
            "${IconNumbers.fmt(group.mark.box.width)} × ${IconNumbers.fmt(group.mark.box.height)}"

        /** Where the mark's level line is: "top −1.63". */
        fun place(group: MarkGroup): String {
            val line = group.lines.first { it.edge == UnitEdge.TOP || it.edge == UnitEdge.BOTTOM }
            return "${line.edge.name.lowercase()} ${IconNumbers.fmt(line.at)}"
        }

        fun count(group: MarkGroup): String =
            if (group.icons == 1) "1 icon" else "${group.icons} icons"
    }
}

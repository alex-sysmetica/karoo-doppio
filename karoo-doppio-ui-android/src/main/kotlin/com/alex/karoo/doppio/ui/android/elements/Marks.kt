package com.alex.karoo.doppio.ui.android.elements

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.withTranslation
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.android.IconSlots
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Where a mark is drawn. [box]: the place it has, in px. [ink]: the longer side of its drawing,
 * the line included. [line]: its line; 0 where the marks are filled shapes.
 */
enum class MarkSlot(val box: Float, val ink: Float, val line: Float) {
    /** The mark of a pill. */
    PILL(40f, 26f, 3f),

    /** The chevron of a row or a card. */
    CHEVRON(40f, 22f, 2.8f),

    /** The arrow of a callout. */
    CALLOUT(44f, 26f, 3f),

    /** The ✕ of a 36 px chip. */
    CHIP(24f, 19f, 2.8f),

    /** The tick in a circle of 30. */
    TICK(18f, 15f, 2.6f),

    /** The tick in a circle of 26. */
    SMALL_TICK(15f, 13f, 2.3f),

    /** The fold mark of a section header. */
    FOLD(22f, 20f, 0f),

    /** The mark of a tag. */
    TAG(18f, 16.5f, 2.1f),

    /** The arrow or the idle dot of a tab. */
    TAB(15f, 13f, 0f),
}

/**
 * The small marks, one for each id of [MarkIds]: the app's drawable `mark_<id>`, or the mark's
 * sign drawn here while the drawable is missing. One colour. Main thread only.
 */
object Marks {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val paths = HashMap<Pair<MarkId, MarkSlot>, Path>()

    /**
     * Draws [mark] centred on ([cx], [cy]) at the size of [slot], in [colour]. A drawable is
     * scaled so that its ink has the slot's size, also where the mark is not at home (a tick in
     * a circle, an arrow of a callout). An id that has neither a drawable nor a sign draws
     * nothing.
     */
    fun draw(
        canvas: Canvas,
        icons: IconSlots,
        mark: MarkId,
        slot: MarkSlot,
        cx: Float,
        cy: Float,
        colour: Int,
    ) {
        val home = homeOf(mark)
        val half = slot.ink * home.box / home.ink / 2
        box.set(cx - half, cy - half, cx + half, cy + half)
        if (icons.draw(canvas, mark, box, colour)) return
        val sign = SIGNS[mark] ?: return
        paint.color = colour
        paint.style = if (sign.filled) Paint.Style.FILL else Paint.Style.STROKE
        paint.strokeWidth = slot.line
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeJoin = Paint.Join.MITER
        val path = paths.getOrPut(mark to slot) { sign.path(slot) }
        canvas.withTranslation(cx, cy) { drawPath(path, paint) }
    }

    /** The slot a mark's drawable is made for: it fills that slot's box. */
    private fun homeOf(mark: MarkId): MarkSlot = when (mark) {
        MarkIds.CHEVRON -> MarkSlot.CHEVRON
        MarkIds.FOLD_OPEN, MarkIds.FOLD_CLOSED -> MarkSlot.FOLD
        MarkIds.TAB_UP, MarkIds.TAB_DOWN, MarkIds.TAB_LEFT, MarkIds.TAB_RIGHT,
        MarkIds.TAB_IDLE,
        -> MarkSlot.TAB
        MarkIds.AUTO_SWITCH, MarkIds.UNTESTED, MarkIds.TRIMMED, MarkIds.PAINT, MarkIds.WARNING,
        -> MarkSlot.TAG
        else -> MarkSlot.PILL
    }

    /**
     * A sign in code, on a grid of its own: lines drawn with the slot's line, or one [filled]
     * shape. [share]: how much of the slot's ink it takes. A filled shape of one point is a dot.
     */
    private class Sign(
        val filled: Boolean,
        val lines: List<List<Pair<Float, Float>>>,
        val share: Float = 1f,
    ) {
        /** The sign round (0, 0), its longer side as long as its share of the ink of [slot]. */
        fun path(slot: MarkSlot): Path {
            val points = lines.flatten()
            val left = points.minOf { it.first }
            val right = points.maxOf { it.first }
            val top = points.minOf { it.second }
            val bottom = points.maxOf { it.second }
            val path = Path()
            val ink = slot.ink * share
            val side = max(right - left, bottom - top)
            if (side == 0f) return path.apply { addCircle(0f, 0f, ink / 2, Path.Direction.CW) }
            val scale = (ink - if (filled) 0f else slot.line) / side
            for (line in lines) {
                line.forEachIndexed { i, (x, y) ->
                    val px = (x - (left + right) / 2) * scale
                    val py = (y - (top + bottom) / 2) * scale
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                if (filled) path.close()
            }
            return path
        }
    }

    private val UP = listOf(0f to 8f, 8f to 0f, 16f to 8f)
    private val DOWN = listOf(0f to 0f, 8f to 8f, 16f to 0f)
    private val LEFT = listOf(8f to 0f, 0f to 8f, 8f to 16f)
    private val RIGHT = listOf(0f to 0f, 8f to 8f, 0f to 16f)
    private val RIGHT_TIP = listOf(8f to 0f, 16f to 8f, 8f to 16f)
    private val SHAFT = listOf(0f to 8f, 16f to 8f)
    private val HOOK = listOf(0f to 6f, 5.5f to 11.5f, 16f to 0f)
    private val FALLING = listOf(0f to 0f, 14f to 14f)
    private val RISING = listOf(14f to 0f, 0f to 14f)
    private val POINT = listOf(0f to 0f)

    // The pill's newer marks, on the 24-unit grid of their drawings. Only stand-ins: Turn on and
    // Turn off draw the switch as it will be, Show all the funnel crossed out. A share above 1 is
    // the drawing's own fit: it holds two shapes, or keeps its chevrons at their size.
    private val FUNNEL =
        loop(3f to 4f, 21f to 4f, 14.5f to 12f, 14.5f to 20.5f, 9.5f to 17.5f, 9.5f to 12f)
    private val SWITCH = stadium(8f, 16f, 12f, 6.5f)
    private val BAND = listOf(3f to 12f, 21f to 12f)

    private fun lines(vararg lines: List<Pair<Float, Float>>, share: Float = 1f) =
        Sign(false, lines.toList(), share)

    /** A closed outline: [points] and the first two again, so that every corner joins. */
    private fun loop(vararg points: Pair<Float, Float>): List<Pair<Float, Float>> =
        points.toList() + points[0] + points[1]

    /** A ring of radius [r] round ([cx], [cy]) as a closed 16-gon. */
    private fun ring(cx: Float, cy: Float, r: Float): List<Pair<Float, Float>> =
        loop(*Array(16) { k -> arc(cx, cy, r, k * PI / 8) })

    /** A switch's track: a stadium whose two half circles of radius [r] stand at [x0] and [x1]. */
    private fun stadium(x0: Float, x1: Float, cy: Float, r: Float): List<Pair<Float, Float>> =
        loop(
            *Array(9) { k -> arc(x1, cy, r, -PI / 2 + k * PI / 8) },
            *Array(9) { k -> arc(x0, cy, r, PI / 2 + k * PI / 8) },
        )

    private fun arc(cx: Float, cy: Float, r: Float, a: Double): Pair<Float, Float> =
        (cx + r * cos(a)).toFloat() to (cy + r * sin(a)).toFloat()

    private fun shape(shape: List<Pair<Float, Float>>, share: Float = 1f) =
        Sign(true, listOf(shape), share)

    private val SIGNS: Map<MarkId, Sign> = mapOf(
        MarkIds.BACK to lines(LEFT, SHAFT),
        MarkIds.NEXT to lines(RIGHT_TIP, SHAFT),
        MarkIds.TICK to lines(HOOK),
        MarkIds.CLOSE to lines(FALLING, RISING, share = 0.85f),
        MarkIds.CHEVRON to lines(RIGHT),
        MarkIds.COLLAPSE to lines(
            listOf(5f to 1.4f, 12f to 7.4f, 19f to 1.4f),
            BAND,
            listOf(5f to 22.6f, 12f to 16.6f, 19f to 22.6f),
            share = 1.157f,
        ),
        MarkIds.EXPAND to lines(
            listOf(5f to 8.3f, 12f to 2.3f, 19f to 8.3f),
            BAND,
            listOf(5f to 15.7f, 12f to 21.7f, 19f to 15.7f),
            share = 1.105f,
        ),
        MarkIds.FILTER to lines(FUNNEL),
        MarkIds.FILTER_OFF to lines(
            listOf(9.5f to 4f, 22f to 4f, 16f to 11f),
            listOf(14.5f to 16.5f, 14.5f to 20.5f, 9.5f to 17.5f, 9.5f to 12f, 6f to 7.7f),
            listOf(2.5f to 2.5f, 21.5f to 21.5f),
        ),
        MarkIds.SWITCH_ON to lines(SWITCH, ring(16f, 12f, 1.5f)),
        MarkIds.SWITCH_OFF to lines(SWITCH, ring(8f, 12f, 1.5f)),
        MarkIds.CLEAR to lines(
            listOf(22f to 2f, 15f to 9f),
            loop(12.5f to 6.5f, 17.5f to 11.5f, 11.5f to 22f, 2f to 12.5f),
            listOf(8.5f to 9f, 15f to 15.5f),
        ),
        MarkIds.BIN to lines(
            listOf(3f to 6.5f, 21f to 6.5f),
            listOf(9f to 6.5f, 9f to 2.5f, 15f to 2.5f, 15f to 6.5f),
            listOf(5.5f to 6.5f, 6.5f to 21.5f, 17.5f to 21.5f, 18.5f to 6.5f),
        ),
        MarkIds.HOME to lines(
            listOf(2f to 12f, 12f to 3f, 22f to 12f),
            listOf(5f to 10f, 5f to 21f, 19f to 21f, 19f to 10f),
        ),
        MarkIds.SETUP to lines(
            listOf(0.5f to 12f, 8.5f to 12f),
            listOf(4.5f to 7.5f, 9f to 12f, 4.5f to 16.5f),
            listOf(12.5f to 5f, 18f to 5f),
            listOf(24.2f to 5f, 27f to 5f),
            ring(21.1f, 5f, 3.1f),
            listOf(12.5f to 19f, 15f to 19f),
            listOf(21.2f to 19f, 27f to 19f),
            ring(18.1f, 19f, 3.1f),
            share = 1.38f,
        ),
        MarkIds.CHANGE to lines(
            listOf(7f to 5f, 0f to 12f, 7f to 19f),
            ring(12f, 12f, 0.7f),
            listOf(17f to 5f, 24f to 12f, 17f to 19f),
            share = 1.16f,
        ),
        MarkIds.EXIT to lines(
            listOf(12f to 3f, 21f to 3f, 21f to 21f, 12f to 21f),
            listOf(17f to 12f, 2f to 12f),
            listOf(6.5f to 7.5f, 2f to 12f, 6.5f to 16.5f),
            share = 1.1f,
        ),
        MarkIds.AUTO_SWITCH to lines(
            listOf(1f to 5.2f, 15.5f to 5.2f),
            listOf(11.9f to 1.6f, 15.5f to 5.2f, 11.9f to 8.8f),
            listOf(17f to 12.8f, 2.5f to 12.8f),
            listOf(6.1f to 9.2f, 2.5f to 12.8f, 6.1f to 16.4f),
        ),
        MarkIds.UNTESTED to lines(
            listOf(4.9f to 1.5f, 13.1f to 1.5f),
            loop(
                6.8f to 1.5f, 6.8f to 6.8f, 2f to 16f, 16f to 16f, 11.2f to 6.8f, 11.2f to 1.5f,
            ),
        ),
        MarkIds.TRIMMED to lines(
            listOf(1f to 15.6f, 5.6f to 8f, 12.4f to 8f, 17f to 15.6f),
            listOf(1.5f to 3.4f, 5.3f to 3.4f),
            listOf(7.1f to 3.4f, 10.9f to 3.4f),
            listOf(12.7f to 3.4f, 16.5f to 3.4f),
        ),
        MarkIds.PAINT to lines(
            listOf(2.05f to 2.05f, 12.6f to 2.05f, 12.6f to 6.6f, 2.05f to 6.6f, 2.05f to 2.05f),
            listOf(12.6f to 4.3f, 16f to 4.3f, 16f to 9.3f, 7.3f to 9.3f, 7.3f to 16.4f),
        ),
        MarkIds.WARNING to lines(
            loop(9f to 2.2f, 16.6f to 15.8f, 1.4f to 15.8f),
            listOf(9f to 6.8f, 9f to 11f),
            listOf(9f to 12.2f, 9f to 14.2f),
        ),
        MarkIds.FOLD_OPEN to shape(DOWN),
        MarkIds.FOLD_CLOSED to shape(LEFT),
        MarkIds.TAB_UP to shape(UP),
        MarkIds.TAB_DOWN to shape(DOWN),
        MarkIds.TAB_LEFT to shape(LEFT),
        MarkIds.TAB_RIGHT to shape(RIGHT),
        MarkIds.TAB_IDLE to shape(POINT, share = 7f / 13f),
    )
}

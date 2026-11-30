package com.alex.karoo.doppio.ui.android.elements

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.withTranslation
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.android.IconSlots
import kotlin.math.max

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

    private fun lines(vararg lines: List<Pair<Float, Float>>, share: Float = 1f) =
        Sign(false, lines.toList(), share)

    private fun shape(shape: List<Pair<Float, Float>>, share: Float = 1f) =
        Sign(true, listOf(shape), share)

    private val SIGNS: Map<MarkId, Sign> = mapOf(
        MarkIds.BACK to lines(LEFT, SHAFT),
        MarkIds.NEXT to lines(RIGHT_TIP, SHAFT),
        MarkIds.TICK to lines(HOOK),
        MarkIds.CLOSE to lines(FALLING, RISING, share = 0.85f),
        MarkIds.CHEVRON to lines(RIGHT),
        MarkIds.COLLAPSE to lines(UP),
        MarkIds.EXPAND to lines(DOWN),
        MarkIds.FOLD_OPEN to shape(DOWN),
        MarkIds.FOLD_CLOSED to shape(LEFT),
        MarkIds.TAB_UP to shape(UP),
        MarkIds.TAB_DOWN to shape(DOWN),
        MarkIds.TAB_LEFT to shape(LEFT),
        MarkIds.TAB_RIGHT to shape(RIGHT),
        MarkIds.TAB_IDLE to shape(POINT, share = 7f / 13f),
    )
}

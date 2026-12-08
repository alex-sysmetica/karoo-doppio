package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.Dots

/**
 * The view of [Dots]: one dot per page from the left, the current page's one longer and darker.
 *
 * While the page slides to the next one, [leaving] is the page it comes from and [move] runs from
 * 0 to 1: the long dot stretches to the next one, its leading end first, then its trailing end
 * follows (owner, 2026-12-07, KE-93). At rest [leaving] is `-1`.
 */
class DotsView(context: Context) : ElementView<Dots>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dots: Dots? = null
    private var rest = 0
    private var current = 0

    /** The page the long dot leaves while it moves; `-1` at rest. */
    var leaving = -1
        set(value) {
            field = value
            invalidate()
        }

    /** How far the long dot has moved, from 0 to 1. */
    var move = 1f
        set(value) {
            field = value
            invalidate()
        }

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: Dots, deps: UiDeps) {
        speakOrHide(e.spoken)
        dots = e
        rest = deps.palette.dot
        current = deps.palette.dotOn
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val dots = dots ?: return
        val top = (height - DOT) / 2
        val to = dots.current
        val from = leaving.takeIf { it in 0 until dots.count && it != to } ?: to
        val p = if (from == to) 1f else move.coerceIn(0f, 1f)
        paint.color = rest
        for (i in 0 until dots.count) {
            val x = lerp(start(i, from), start(i, to), p)
            canvas.drawRoundRect(x, top, x + DOT, top + DOT, DOT / 2, DOT / 2, paint)
        }
        // The end towards the next dot leads, the other follows.
        val forward = to > from
        val lead = (p / LEAD).coerceIn(0f, 1f)
        val follow = ((p - (1 - LEAD)) / LEAD).coerceIn(0f, 1f)
        val left = lerp(start(from, from), start(to, to), if (forward) follow else lead)
        val right = lerp(
            start(from, from) + CURRENT_W,
            start(to, to) + CURRENT_W,
            if (forward) lead else follow,
        )
        paint.color = current
        canvas.drawRoundRect(left, top, right, top + DOT, DOT / 2, DOT / 2, paint)
    }

    /** Where the dot [i] starts while the long one is at [long]. */
    private fun start(i: Int, long: Int): Float =
        i * (DOT + GAP) + if (i > long) CURRENT_W - DOT else 0f

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private companion object {
        const val DOT = 12f
        const val CURRENT_W = 32f
        const val GAP = 8f

        /** Each end of the long dot moves over this share of the motion. */
        const val LEAD = 0.65f
    }
}

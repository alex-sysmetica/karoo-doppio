package com.alex.karoo.doppio.ui.android.elements

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.animation.LinearInterpolator
import com.alex.karoo.doppio.ui.Dots
import kotlin.math.abs

/**
 * The view of [Dots]: one dot per page from the left, the current page's one longer and darker.
 *
 * While the page slides to the next one, [leaving] is the place of the page it comes from in the
 * full row ([Dots.place]) and [move] runs from 0 to 1: the long dot stretches to the next one,
 * its leading end first, then its trailing end follows (KE-93). At rest [leaving] is `-1`.
 *
 * Pages the group adds or takes away between two frames ([Dots.gone]): their gaps open and their
 * dots drop in from above with a small bounce, or they rise straight out and the gaps close, all
 * at once (KE-105). Not with Reduce animation or the animator scale 0: the row is simply there.
 */
class DotsView(context: Context) : ElementView<Dots>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dots: Dots? = null
    private var rest = 0
    private var current = 0

    /** The places in the full row of the dots that come or go, and how far they are in, 0 to 1. */
    private var slots: List<Int> = emptyList()
    private var presence = 1f

    /** Whether the dots on their way come (and bounce as they land) or go (and only rise). */
    private var coming = true
    private var dropping: ValueAnimator? = null

    /** The page the long dot leaves while it moves, as its place in the full row; `-1` at rest. */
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
        val before = dots
        dots = e
        rest = deps.palette.dot
        current = deps.palette.dotOn
        val same = before != null && e.full == before.full
        // What changes hands: the pages that come, or those that go. Both at once: no motion.
        val come = if (same) before.gone - e.gone.toSet() else emptyList()
        val go = if (same) e.gone - before.gone.toSet() else emptyList()
        when {
            come.isNotEmpty() && go.isEmpty() -> drop(come, from = presenceOf(come), to = 1f)
            go.isNotEmpty() && come.isEmpty() ->
                drop(go, from = presenceOf(go, otherwise = 1f), to = 0f)
            !same || come.isNotEmpty() -> settle()
        }
        invalidate()
    }

    /** Where the dots [at] are now: in, out, or on their way. */
    private fun presenceOf(at: List<Int>, otherwise: Float = 0f): Float =
        if (dropping != null && slots == at) presence else otherwise

    private fun drop(at: List<Int>, from: Float, to: Float) {
        dropping?.cancel()
        dropping = null
        slots = at
        coming = to > from
        if (!mayMove()) {
            presence = to
            return
        }
        presence = from
        val motion = ValueAnimator.ofFloat(from, to)
        motion.duration = (DROP_MS * abs(to - from)).toLong().coerceAtLeast(1)
        motion.interpolator = LinearInterpolator()
        motion.addUpdateListener {
            presence = it.animatedValue as Float
            invalidate()
        }
        motion.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (dropping === animation) dropping = null
            }
        })
        dropping = motion
        motion.start()
    }

    /** At rest: the row as the frame says, nothing on its way. */
    private fun settle() {
        dropping?.cancel()
        dropping = null
        slots = emptyList()
        presence = 1f
    }

    override fun onDetachedFromWindow() {
        settle()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val dots = dots ?: return
        val top = (height - DOT) / 2
        val full = dots.full
        // The dots of the pages that may still come take no room while they are out.
        val out = dots.gone - slots.toSet()
        val to = dots.place(dots.current)
        val from = leaving.takeIf { it in 0 until full && it != to } ?: to
        val p = if (from == to) 1f else move.coerceIn(0f, 1f)
        val open = (presence / OPEN).coerceIn(0f, 1f)
        paint.color = rest
        for (i in 0 until full) {
            if (i in out) continue
            val x = lerp(start(i, from, open, out), start(i, to, open, out), p)
            if (i !in slots) {
                paint.alpha = 255
                canvas.drawRoundRect(x, top, x + DOT, top + DOT, DOT / 2, DOT / 2, paint)
                continue
            }
            // A dot that comes or goes: it falls into its gap once the gap is half open.
            val fall = ((presence - FALL_FROM) / (1 - FALL_FROM)).coerceIn(0f, 1f)
            val y = top - DROP * (1 - if (coming) bounce(fall) else fall)
            paint.alpha = (255 * fall.coerceAtMost(FADE) / FADE).toInt()
            canvas.drawRoundRect(x, y, x + DOT, y + DOT, DOT / 2, DOT / 2, paint)
        }
        paint.alpha = 255
        // The end towards the next dot leads, the other follows.
        val forward = to > from
        val lead = (p / LEAD).coerceIn(0f, 1f)
        val follow = ((p - (1 - LEAD)) / LEAD).coerceIn(0f, 1f)
        val fromX = start(from, from, open, out)
        val toX = start(to, to, open, out)
        val left = lerp(fromX, toX, if (forward) follow else lead)
        val right = lerp(fromX + CURRENT_W, toX + CURRENT_W, if (forward) lead else follow)
        paint.color = current
        canvas.drawRoundRect(left, top, right, top + DOT, DOT / 2, DOT / 2, paint)
    }

    /**
     * Where the dot [i] of the full row starts while the long one is at [long]: the dots [out]
     * take no room, the [slots] dots as much as their gaps are [open].
     */
    private fun start(i: Int, long: Int, open: Float, out: List<Int>): Float {
        var x = 0f
        for (j in 0 until i) {
            if (j in out) continue
            val w = (if (j == long) CURRENT_W else DOT) + GAP
            x += if (j in slots && j != long) w * open else w
        }
        return x
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    /** From 0 to 1 past 1 and back: the dot lands, dips a little lower, and settles. */
    private fun bounce(t: Float): Float {
        val u = t - 1
        return 1 + u * u * ((OVERSHOOT + 1) * u + OVERSHOOT)
    }

    private companion object {
        const val DOT = 12f
        const val CURRENT_W = 32f
        const val GAP = 8f

        /** Each end of the long dot moves over this share of the motion. */
        const val LEAD = 0.65f

        /** A dot that comes or goes: its whole motion, in ms. */
        const val DROP_MS = 480L

        /** The gap opens over the first share of it; the dot falls from this share on. */
        const val OPEN = 0.45f
        const val FALL_FROM = 0.3f

        /** How far above its place the dot starts, how soon it is opaque, how much it dips. */
        const val DROP = 18f
        const val FADE = 0.35f
        const val OVERSHOOT = 2.2f
    }
}

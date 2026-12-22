package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.ZoneLoop
import com.alex.karoo.doppio.app.ui.Cancellable
import com.alex.karoo.doppio.app.ui.FieldPreviews
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import kotlin.math.max

/**
 * The view of [FieldPair]: two fields side by side at one scale, [FieldPair.pad] from each side,
 * the gap between them what is left. With a [FieldPair.loop] both fields step through their
 * frames together, each frame for its share of the cycle, with hard cuts; without one they show
 * the still frame.
 *
 * The loop runs while the view can be seen and starts again with a new loop: it stops when the
 * rider leaves the app or the screen goes dark, and goes on where the clock is when they are back
 * (KE-163). The registry makes the view with the field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldPairView(context: Context, fieldDeps: FieldDeps) : ElementView<FieldPair>(context) {
    private val previews: FieldPreviews = fieldDeps.previews
    private val slots = List(2) { PreviewSlot(fieldDeps, context) {} }
    private val shown = arrayOfNulls<FieldShot>(2)
    private val warming = ArrayList<Cancellable>()
    private val tick = Runnable { step() }
    private var pair: FieldPair? = null
    private var started = 0L

    /** Whether the view and all that holds it can be seen: attached, the activity started. */
    private var seen = false

    /** The grey of a skeleton's shapes, the palette's `fill`. */
    private var bone = 0

    init {
        clipChildren = false
        slots.forEach { addView(it.host) }
    }

    override fun bind(e: FieldPair, deps: UiDeps) {
        speakOrHide(e.spoken)
        val old = pair
        pair = e
        bone = deps.palette.fill
        place(e)
        val again = e.loop != old?.loop || e.scale != old?.scale
        if (again) {
            started = SystemClock.uptimeMillis()
            shown.fill(null)
        }
        // The frames of now are asked for first, so they are planned first.
        step()
        if (again) warm(e.loop)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        seen = isVisible
        if (isVisible) step() else removeCallbacks(tick)
    }

    /** The two fields at their places: the gap between them is what the pads leave. */
    private fun place(e: FieldPair) {
        val scale = e.scale.toFloat()
        val w = PreviewCell.W * scale
        val h = PreviewCell.H * scale
        val gap = e.rect.w.toFloat() - 2 * e.pad - 2 * w
        slots.forEachIndexed { i, slot ->
            slot.host.layoutParams = childParams(w, h)
            slot.host.translationX = e.pad + i * (w + gap)
        }
    }

    /**
     * Plans every frame of [loop] ahead, so that each cut finds its picture ready: all but the
     * two on their way already, those of now.
     */
    private fun warm(loop: ZoneLoop?) {
        warming.forEach(Cancellable::cancel)
        warming.clear()
        loop ?: return
        for (frame in loop.a + loop.b) {
            if (frame !in shown) warming += previews.request(frame) {}
        }
    }

    /** Shows the frames of now, and comes back at the next cut while the loop runs. */
    private fun step() {
        removeCallbacks(tick)
        val e = pair ?: return
        val elapsed = SystemClock.uptimeMillis() - started
        val (a, b) = PairFrames.at(e, elapsed)
        show(0, a, e)
        show(1, b, e)
        val loop = e.loop ?: return
        if (seen) postDelayed(tick, PairFrames.untilNext(loop, elapsed))
    }

    private fun show(i: Int, shot: FieldShot, e: FieldPair) {
        if (shown[i] == shot) return
        shown[i] = shot
        slots[i].show(shot, CardLook.CARD, e.scale.toFloat(), bone = bone)
    }
}

/** Which frames a field pair shows when. Plain Kotlin, so a JVM test reaches it. */
internal object PairFrames {
    /**
     * The two shots [pair] shows [elapsedMs] into its loop: one frame of each side's loop, or the
     * pair's own still frame when it has no loop.
     */
    fun at(pair: FieldPair, elapsedMs: Long): Pair<FieldShot, FieldShot> {
        val loop = pair.loop
        if (loop == null || loop.a.isEmpty() || loop.b.isEmpty()) return pair.a to pair.b
        val a = loop.a[frame(elapsedMs, loop.a.size, loop.cycleMs)]
        val b = loop.b[frame(elapsedMs, loop.b.size, loop.cycleMs)]
        return a to b
    }

    /** The frame of [count] shown [elapsedMs] into a cycle of [cycleMs]: each holds 1/count. */
    fun frame(elapsedMs: Long, count: Int, cycleMs: Int): Int {
        val inCycle = Math.floorMod(elapsedMs, cycleMs.toLong())
        return (inCycle * count / cycleMs).toInt()
    }

    /** The ms from [elapsedMs] to the next cut of either side of [loop]; at least 1. */
    fun untilNext(loop: ZoneLoop, elapsedMs: Long): Long {
        val inCycle = Math.floorMod(elapsedMs, loop.cycleMs.toLong())
        val next = listOf(loop.a.size, loop.b.size).filter { it > 0 }.minOfOrNull { count ->
            val k = inCycle * count / loop.cycleMs + 1
            // The first ms of frame k: the smallest t with t × count ÷ cycle ≥ k.
            (k * loop.cycleMs + count - 1) / count - inCycle
        } ?: loop.cycleMs.toLong()
        return max(1L, next)
    }
}

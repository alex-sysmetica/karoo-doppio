package com.alex.karoo.doppio.app.ui.elements

import android.animation.ValueAnimator
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.shell.RideLoop
import com.alex.karoo.doppio.app.ui.Cancellable
import com.alex.karoo.doppio.app.ui.FieldPreviews

/**
 * Steps a view through the frames of a [RideLoop] (KE-206): [onFrame] runs at each one. It runs
 * while the view can be seen, as the loop of a [FieldPairView] does (KE-163), and never with the
 * system's animations off. Each time the view comes into sight the ride starts from its first
 * frame. Another loop, for a new size or a new style, goes on where the last one is.
 *
 * The frames after the one shown are planned ahead, [AHEAD] of them and never the whole ride at
 * once: the other examples of the page wait in the same queue.
 */
internal class LoopClock<S : Shot>(
    private val view: View,
    private val previews: FieldPreviews,
    private val onFrame: () -> Unit,
) {
    /** The page keeps a view a little past its edge: out there the ride goes on, undrawn. */
    private val tick = Runnable {
        if (view.getGlobalVisibleRect(shown)) {
            onFrame()
            planAhead()
        }
        next()
    }
    private val shown = Rect()
    private val planned = ArrayDeque<Cancellable>()
    private var loop: RideLoop<S>? = null
    private var seen = false

    /** When the ride began; `null` before the view is seen: its first frame waits for that. */
    private var started: Long? = null

    /** The last frame that was asked for ahead, counted from the start. */
    private var asked = 0L

    /** The frame of now, `null` where nothing moves. */
    val now: S? get() = loop?.let { LoopFrames.frame(it, LoopFrames.step(it, elapsed())) }

    /** Takes [next] over. The view shows its frame of now itself. */
    fun bind(next: RideLoop<S>?) {
        val moving = next?.takeIf { ValueAnimator.areAnimatorsEnabled() }
        if (moving == loop) return
        if (moving?.steps != loop?.steps) start()
        loop = moving
        planned.forEach(Cancellable::cancel)
        planned.clear()
        asked = 0
        next()
    }

    fun seen(isSeen: Boolean) {
        if (isSeen != seen) {
            seen = isSeen
            start()
        }
        view.removeCallbacks(tick)
        if (isSeen) tick.run()
    }

    private fun start() {
        started = if (seen) SystemClock.uptimeMillis() else null
        asked = 0
    }

    private fun planAhead() {
        val loop = loop ?: return
        val step = LoopFrames.step(loop, elapsed())
        for (i in LoopFrames.ahead(step, asked)) {
            if (planned.size == LoopFrames.AHEAD) planned.removeFirst()
            planned += previews.request(LoopFrames.frame(loop, i)) {}
            asked = i
        }
    }

    private fun next() {
        view.removeCallbacks(tick)
        val loop = loop ?: return
        if (seen) view.postDelayed(tick, LoopFrames.untilNext(loop, elapsed()))
    }

    private fun elapsed() = started?.let { SystemClock.uptimeMillis() - it } ?: 0
}

/**
 * Which frame of a loop shows when. A step counts the frames from the start, on through every
 * round. Plain Kotlin, so a JVM test reaches it.
 */
internal object LoopFrames {
    /** How many frames after the one shown are planned: most of a second. */
    const val AHEAD = 8

    fun step(loop: RideLoop<*>, elapsedMs: Long): Long = elapsedMs / loop.frameMs

    fun <S : Shot> frame(loop: RideLoop<S>, step: Long): S =
        loop.frame(Math.floorMod(step, loop.steps.size.toLong()).toInt())

    /** The steps to plan while [step] shows, after [asked], the last one that was planned. */
    fun ahead(step: Long, asked: Long): LongRange = maxOf(step, asked) + 1..step + AHEAD

    /** The ms from [elapsedMs] to the next frame; at least 1. */
    fun untilNext(loop: RideLoop<*>, elapsedMs: Long): Long =
        loop.frameMs - Math.floorMod(elapsedMs, loop.frameMs.toLong())
}

package com.alex.karoo.doppio.app.ui.elements

import android.animation.ValueAnimator
import android.os.SystemClock
import android.view.View
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.shell.FieldLoop
import com.alex.karoo.doppio.app.ui.Cancellable
import com.alex.karoo.doppio.app.ui.FieldPreviews

/**
 * Steps a view through the frames of a [FieldLoop] (KE-206): [onFrame] runs at each cut. It runs
 * while the view can be seen, as the loop of a [FieldPairView] does (KE-163), and never with the
 * system's animations off. Another loop, for a new size or a new style, goes on where the last one
 * is.
 */
internal class LoopClock(
    private val view: View,
    private val previews: FieldPreviews,
    private val onFrame: () -> Unit,
) {
    private val tick = Runnable {
        onFrame()
        next()
    }
    private val warming = ArrayList<Cancellable>()
    private var loop: FieldLoop? = null
    private var started = 0L
    private var seen = false

    /** The frame of now, `null` where nothing moves. */
    val now: FieldShot? get() = loop?.let { it.frames[LoopFrames.at(it, elapsed())] }

    /** Takes [next] over. The view shows its frame of now itself, and then calls [warm]. */
    fun bind(next: FieldLoop?) {
        val moving = next?.takeIf { ValueAnimator.areAnimatorsEnabled() }
        if (loop == null) started = SystemClock.uptimeMillis()
        if (moving == loop) return
        loop = moving
        warm()
        next()
    }

    fun seen(isSeen: Boolean) {
        seen = isSeen
        view.removeCallbacks(tick)
        if (isSeen) tick.run()
    }

    /** Plans every frame ahead, so that each cut finds its picture ready. */
    private fun warm() {
        warming.forEach(Cancellable::cancel)
        warming.clear()
        // The frame of now first: the view asks for it right after.
        val frames = loop?.frames ?: return
        val first = LoopFrames.at(checkNotNull(loop), elapsed())
        for (i in frames.indices) {
            warming += previews.request(frames[(first + i) % frames.size]) {}
        }
    }

    private fun next() {
        view.removeCallbacks(tick)
        val loop = loop ?: return
        if (seen) view.postDelayed(tick, LoopFrames.untilNext(loop, elapsed()))
    }

    private fun elapsed() = SystemClock.uptimeMillis() - started
}

/** Which frame of a loop shows when. Plain Kotlin, so a JVM test reaches it. */
internal object LoopFrames {
    fun at(loop: FieldLoop, elapsedMs: Long): Int =
        Math.floorMod(elapsedMs / loop.frameMs, loop.frames.size.toLong()).toInt()

    /** The ms from [elapsedMs] to the next cut; at least 1. */
    fun untilNext(loop: FieldLoop, elapsedMs: Long): Long =
        loop.frameMs - Math.floorMod(elapsedMs, loop.frameMs.toLong())
}

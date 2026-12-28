package com.alex.karoo.doppio.ui.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.animation.AnimationUtils
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.android.elements.ElementViewFactory
import com.alex.karoo.doppio.ui.android.elements.SkipPillView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.motion.PageTurn
import com.alex.karoo.doppio.ui.motion.PillBar
import com.alex.karoo.doppio.ui.motion.PillLook
import com.alex.karoo.doppio.ui.motion.PillMotion
import com.alex.karoo.doppio.ui.motion.PillPose
import com.alex.karoo.doppio.ui.motion.PillSlot
import java.util.EnumMap
import kotlin.math.roundToInt

/**
 * The layer of the pills ([PillBar]): the back pill, the static Next pill or the contextual pill
 * in its place, and Skip. It lies over everything else the host draws, the picture of a page
 * that leaves included, so a page's motion never carries, hides or scales a pill (KE-102).
 *
 * Its pills move as [PillMotion] plans them, slot by slot: a new one comes in from its edge, one
 * that stays moves and cross-fades to its new look at its own size, one that goes goes out the
 * way it came. To go out or fade, a slot draws a picture of what it showed, taken before the new
 * frame binds the views: a pill that goes has no view any more, and one that changes has its new
 * look already. Main thread only.
 */
@SuppressLint("ViewConstructor")
internal class PillLayer(
    context: Context,
    factory: ElementViewFactory,
    send: (ShellEvent) -> Unit,
) : ElementLayer(context, factory, send) {
    private val motion = PillMotion()

    /** The static Next pill while the contextual one stands in its place. */
    private var stoodInFor: View? = null

    /** The view that draws each slot now. */
    private val slots = EnumMap<PillSlot, View>(PillSlot::class.java)

    /** The picture of what a slot showed, for a track that takes one out or fades from it. */
    private val pictures = EnumMap<PillSlot, Bitmap>(PillSlot::class.java)
    private val picturePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var dress: UiDeps? = null
    private val tick = Runnable {
        ticking = false
        onFrame()
    }
    private var ticking = false

    /**
     * Shows the pills of [frame] with [deps], the page turning by [turn] under them. [still]:
     * every pill at its place at once (Reduce animation, the animator scale 0, the first frame).
     */
    fun show(frame: ShellFrame<*>, deps: UiDeps, presses: Presses, turn: PageTurn, still: Boolean) {
        val now = AnimationUtils.currentAnimationTimeMillis()
        val newDress = dress != null && deps !== dress
        dress = deps
        val poses = motion.poses(now)
        val drawn = motion.shown(now)
        val fresh = motion.go(PillBar.looks(frame), now, turn, newDress, still)
        // The pictures come from what is drawn now, before the views take the new frame.
        val taken = fresh.filter { it.needsPicture }.associate { track ->
            val size = drawn.getValue(track.slot).look
            track.slot to picture(track.slot, size, poses[track.slot])
        }
        for (track in fresh) pictures.remove(track.slot)
        pictures.putAll(taken)
        pictures.keys.retainAll(motion.tracks.filter { it.needsPicture }.map { it.slot }.toSet())

        show(PillBar.elements(frame), deps, presses)
        val hidden = PillBar.hidden(frame)?.let(::view)
        if (hidden !== stoodInFor) invalidate()
        stoodInFor = hidden
        slots.clear()
        for ((slot, look) in motion.looks) view(look.element.id)?.let { slots[slot] = it }
        onFrame(now)
    }

    /** Ends the motion: every pill at its place, no picture left. */
    fun finish() {
        val now = AnimationUtils.currentAnimationTimeMillis()
        motion.go(motion.looks, now, PageTurn.NONE, still = true)
        onFrame(now)
    }

    /**
     * Whether a pill is at ([x], [y]): the page and the chrome under it are out of a finger's
     * reach there. [reach]: with the tap areas past the pills' looks (Skip's), only while the
     * page is not scrolled or blurs its edges, so no content scrolled up beside a pill is ever
     * pressed as it.
     */
    fun covers(x: Int, y: Int, reach: Boolean): Boolean = shown.any { it.isAt(x, y, reach = reach) }

    /** One animation frame: every pill at its pose of [now]; ticks again while a track runs. */
    private fun onFrame(now: Long = AnimationUtils.currentAnimationTimeMillis()) {
        val poses = motion.poses(now)
        for ((slot, view) in slots) {
            val pose = poses[slot]
            val look = motion.looks[slot]
            if (pose == null || look == null) {
                view.translationX = 0f
                view.translationY = 0f
                view.alpha = 1f
                (view as? SkipPillView)?.morph(null, 1f)
            } else {
                val at = look.rect.toPx()
                view.translationX = (pose.x - at.left).toFloat()
                view.translationY = (pose.y - at.top).toFloat()
                view.alpha = (pose.opacity * pose.mix).toFloat()
                (view as? SkipPillView)?.morph(pose.morphFrom, pose.morph.toFloat())
            }
        }
        val running = motion.running(now)
        if (!running) pictures.clear()
        invalidate()
        if (running && !ticking) {
            ticking = true
            postOnAnimation(tick)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        ticking = false
        super.onDetachedFromWindow()
    }

    /**
     * A picture of what [slot] draws now, at the size of [look]: the picture it fades from, if
     * any, under its view at the share [pose] gives the view. Not its place and not its fade as a
     * whole: the next track draws those.
     */
    private fun picture(slot: PillSlot, look: PillLook, pose: PillPose?): Bitmap {
        val at = look.rect.toPx()
        val bitmap = Bitmap.createBitmap(
            at.width().coerceAtLeast(1),
            at.height().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        val mix = pose?.mix ?: 1.0
        if (mix < 1.0) pictures[slot]?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        // The views of the frame on screen: a slot on its way out has none.
        val view = slots[slot]
        if (view != null && mix > 0.0) {
            val alpha = (mix * OPAQUE).roundToInt()
            if (alpha >= OPAQUE) {
                view.draw(canvas)
            } else {
                canvas.saveLayerAlpha(0f, 0f, at.width().toFloat(), at.height().toFloat(), alpha)
                view.draw(canvas)
                canvas.restore()
            }
        }
        return bitmap
    }

    /** The pictures under the pills: what a slot showed, on its way out or fading. */
    override fun dispatchDraw(canvas: Canvas) {
        if (pictures.isNotEmpty()) {
            val poses = motion.poses(AnimationUtils.currentAnimationTimeMillis())
            for ((slot, picture) in pictures) {
                val pose = poses[slot] ?: continue
                picturePaint.alpha = (pose.opacity * OPAQUE).roundToInt()
                canvas.drawBitmap(picture, pose.x.toFloat(), pose.y.toFloat(), picturePaint)
            }
        }
        super.dispatchDraw(canvas)
    }

    /**
     * Leaves out the static pill the contextual one stands in for. Only its drawing: the view
     * stays in the tree, so a screen reader still reaches Next.
     */
    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean =
        child !== stoodInFor && super.drawChild(canvas, child, drawingTime)

    private companion object {
        const val OPAQUE = 255
    }
}

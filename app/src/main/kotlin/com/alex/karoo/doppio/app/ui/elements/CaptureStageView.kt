package com.alex.karoo.doppio.app.ui.elements

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.alex.karoo.doppio.app.shell.CaptureStage
import com.alex.karoo.doppio.app.ui.CaptureThumbs
import com.alex.karoo.doppio.ui.WHOLE
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.android.elements.SwipeView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import kotlin.math.abs
import kotlinx.coroutines.Job

/**
 * The view of [CaptureStage]: the picture in the middle, its neighbours a screen's width beside it,
 * and all three move with the finger. A video plays in a [FilmView] over its picture. Each stop
 * sits on a child: the two sides, and the picture between them.
 */
class CaptureStageView(
    context: Context,
    private val thumbs: CaptureThumbs,
) : ElementView<CaptureStage>(context), SwipeView {
    private val painter = CapturePainter()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var stage: CaptureStage? = null
    private var deps: UiDeps? = null

    /** The pictures of the three, by their captures' ids, and those being read. */
    private val pictures = HashMap<String, Bitmap>()
    private val reading = HashMap<String, Job>()

    /** How far the three stand from their places, in px, and what brings them there. */
    private var offset = 0f
    private var moving: ValueAnimator? = null

    /** What is still to be told once [moving] has brought another one here. */
    private var leads: (() -> Unit)? = null

    /** The finger has brought the next one here, so it does not come in once more. */
    private var brought = false

    private val sides = List(PARTS) { View(context) }
    private val film = FilmView(context, thumbs::uri)

    init {
        setWillNotDraw(false)
        addView(film)
        sides.forEach(::addView)
    }

    override val focus: FocusLook = FocusLook.Ring(FOCUS)

    override fun partView(part: Int): View = when (part) {
        WHOLE -> this
        else -> sides[(stage?.parts?.getOrNull(part) ?: 0) + 1]
    }

    override fun bind(e: CaptureStage, deps: UiDeps) {
        speakOrHide(e.spoken)
        val old = stage
        stage = e
        this.deps = deps
        if (old?.capture != e.capture) {
            val from = when (old?.capture) {
                null -> 0f
                e.before -> width.toFloat()
                e.after -> -width.toFloat()
                else -> 0f
            }
            stop()
            offset = 0f
            // The film stays where a swipe left it until it is told.
            shift()
            if (!brought && e.animated && from != 0f) move(from, 0f) {}
            brought = false
        }
        lay(e)
        film.show(e.capture.takeIf { e.playing })
        if (isAttachedToWindow) read()
        invalidate()
    }

    /** The children where the parts are: the sides as wide as the room beside the picture. */
    private fun lay(e: CaptureStage) {
        val w = e.rect.w.toInt()
        val h = e.rect.h.toInt()
        val pictureW = e.pictureW.toInt()
        val left = (w - pictureW) / 2
        fun put(view: View, x: Int, width: Int) {
            view.layoutParams = LayoutParams(width, h).apply { leftMargin = x }
        }
        sides.forEach { it.speakOrHide(null) }
        put(sides[0], SIDE_IN, left - 2 * SIDE_IN)
        put(sides[1], left, pictureW)
        put(sides[2], left + pictureW + SIDE_IN, left - 2 * SIDE_IN)
        put(film, left, pictureW)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        read()
    }

    override fun onDetachedFromWindow() {
        stop()
        reading.values.forEach(Job::cancel)
        reading.clear()
        pictures.clear()
        super.onDetachedFromWindow()
    }

    private fun read() {
        val stage = stage ?: return
        val wanted = listOfNotNull(stage.capture, stage.before, stage.after)
        pictures.keys.retainAll(wanted.toSet())
        val w = stage.pictureW.toInt()
        for (id in wanted) {
            if (id in pictures || reading[id]?.isActive == true) continue
            thumbs.now(id, w)?.let { pictures[id] = it } ?: load(id, w, stage.rect.h.toInt())
        }
    }

    private fun load(id: String, w: Int, h: Int) {
        val job = thumbs.load(id, w, h) {
            reading.remove(id)
            pictures[id] = it
            invalidate()
        }
        if (job.isActive) reading[id] = job
    }

    override fun swipe(dx: Float) {
        // A finger that is back before the last one's picture has come: that one is here now.
        val late = leads
        stop()
        late?.invoke()
        val stage = stage ?: return
        val end = dx > 0 && stage.before == null || dx < 0 && stage.after == null
        // Where nothing follows it gives way a little, and goes back.
        offset = if (end) dx / END else dx
        shift()
    }

    override fun letGo(dx: Float, velocity: Float, then: (next: Boolean) -> Unit) {
        val stage = stage ?: return
        val far = abs(dx) > width * FAR
        val fast = abs(velocity) > FAST && velocity * dx > 0
        val next = dx < 0
        val there = (if (next) stage.after else stage.before) != null
        if (!there || !far && !fast) return move(offset, 0f) {}
        val done = {
            brought = true
            then(next)
        }
        if (!stage.animated) return done()
        move(offset, if (next) -width.toFloat() else width.toFloat(), done)
        leads = done
    }

    private fun move(from: Float, to: Float, done: () -> Unit) {
        stop()
        offset = from
        shift()
        moving = ValueAnimator.ofFloat(from, to).apply {
            duration = MOVE_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                offset = it.animatedValue as Float
                shift()
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    private var cut = false

                    override fun onAnimationCancel(animation: Animator) {
                        cut = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (cut) return
                        leads = null
                        done()
                    }
                },
            )
            start()
        }
    }

    private fun stop() {
        moving?.cancel()
        moving = null
        leads = null
    }

    private fun shift() {
        film.translationX = offset
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val stage = stage ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val pictureW = stage.pictureW.toFloat()
        val left = (w - pictureW) / 2
        fun one(id: String?, x: Float) {
            if (id == null || x >= w || x + pictureW <= 0) return
            box.set(x, 0f, x + pictureW, height.toFloat())
            painter.picture(canvas, deps, box, pictures[id])
            if (id == stage.capture) stage.length?.let { painter.film(canvas, deps, box, it) }
        }
        one(stage.before, left + offset - w)
        one(stage.capture, left + offset)
        one(stage.after, left + offset + w)

        // The signs fade while the pictures move under them.
        val alpha = (1 - abs(offset) / w * FADE).coerceIn(0f, 1f)
        paint.color = deps.palette.muted
        paint.alpha = (alpha * OPAQUE).toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = SIGN_LINE
        if (stage.before != null) sign(canvas, left / 2, -1f)
        if (stage.after != null) sign(canvas, w - left / 2, 1f)
    }

    /** An angle at [x] that points to the left, -1, or to the right, 1. */
    private fun sign(canvas: Canvas, x: Float, way: Float) {
        val y = height / 2f
        val tip = x + way * SIGN / 2
        canvas.drawLine(x - way * SIGN / 2, y - SIGN, tip, y, paint)
        canvas.drawLine(x - way * SIGN / 2, y + SIGN, tip, y, paint)
    }

    private companion object {
        const val PARTS = 3
        const val SIDE_IN = 8
        const val FOCUS = 18

        /** From this part of the width on, or this speed in px a second, it goes to the next. */
        const val FAR = 0.25f
        const val FAST = 500f
        const val END = 4f
        const val MOVE_MS = 200L
        const val FADE = 3f
        const val OPAQUE = 255
        const val SIGN = 17f
        const val SIGN_LINE = 4f
    }
}

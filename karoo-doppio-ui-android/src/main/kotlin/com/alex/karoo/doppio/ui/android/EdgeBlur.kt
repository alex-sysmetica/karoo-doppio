package com.alex.karoo.doppio.ui.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The top or the bottom [edge] of a page that scrolls under it (`ScreenFrame.blursEdges`, KE-205):
 * the page again, more blurred the nearer to the screen's edge, with the ground's colour rising
 * over it, so what stays in place there (the dots, the version, the pills) can be read. Over the
 * page, under the chrome and the pills.
 *
 * The blur is baked, never live: a live one needs programs of its own on the Karoo's graphics
 * chip, made at the first draw (KE-174), and the setup's first page is the first thing a rider
 * sees. The part of the page that can come under the edge is drawn once at half its size, made
 * smaller and larger again until it is soft, and from then on only moved with the scroll. It is
 * made again when the page's views change ([pageChanged]). The head, which a page at rest does not
 * show, is made once the page has come in, so the first scroll finds it ready. Main thread only.
 */
@SuppressLint("ViewConstructor")
internal class EdgeBlur(
    context: Context,
    private val page: ElementLayer,
    private val edge: Edge,
) : View(context) {
    /**
     * [TOP]: the head, from the screen's top to [Dims.HEAD_H]; [BOTTOM]: from [Dims.FOOT_Y].
     * The ground's colour covers the page by [wash] from the share [washed] of the edge's height
     * on: where the dots start in the head, and the version in the foot.
     */
    enum class Edge(val wash: Float, val washed: Float) {
        TOP(wash = 0.85f, washed = 0.5f),
        BOTTOM(wash = 0.7f, washed = 0.75f),
        ;

        /**
         * Whether the edge is over what is from [top] to [bottom] on a page scrolled by [scroll].
         * A page at rest has no head ([onDraw]).
         */
        fun isOver(top: Float, bottom: Float, scroll: Int): Boolean = when (this) {
            TOP -> scroll > 0 && top - scroll < Dims.HEAD_H && bottom > scroll
            BOTTOM -> bottom - scroll > Dims.FOOT_Y && top - scroll < Dims.SCREEN_H
        }
    }

    /** What the page lies on, opaque. */
    var ground = Color.WHITE
        set(value) {
            if (field == value) return
            field = value
            wash = null
            pageChanged()
        }

    /** The height of the page's content: how far the page scrolls under the edge. */
    var pageHeight = Dims.SCREEN_H
        set(value) {
            if (field == value) return
            field = value
            pageChanged()
        }

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val at = RectF()

    /** The page's part from [partTop], [partHeight] high, once per [STEPS], sharpest first. */
    private var blurred: List<Bitmap> = emptyList()
    private var stale = true

    /** Since when a view that rides has changed under the blur, `null` while none has ([rode]). */
    private var ridden: Long? = null

    /** The view that changed last while the edge was over it. */
    private var riding: View? = null
    private var bakedAt = 0L

    /** The rising ground, one px wide: a picture, so drawing it needs no program of its own. */
    private var wash: Bitmap? = null

    init {
        setWillNotDraw(false)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /**
     * [view] has its next frame, and ten more in the next second (KE-214): the blur is made again
     * only where it is over that view, and then once in [RIDDEN_EVERY_MS], as nobody can read a
     * frame in it: never while the view only passes under it. Elsewhere an older frame is as good,
     * and the head that is made ahead stays ready.
     */
    fun rode(view: View) {
        if (!isOver(view)) return
        riding = view
        if (ridden == null) ridden = SystemClock.uptimeMillis()
        invalidate()
    }

    private fun isOver(view: View) = edge.isOver(view.y, view.y + view.height, page.scrollY)

    /** The page's views changed, more than their scroll: the blur is made again when drawn. */
    fun pageChanged() {
        stale = true
        invalidate()
        removeCallbacks(ahead)
        if (edge == Edge.TOP) postDelayed(ahead, AHEAD_MS)
    }

    /** Makes the head while the page rests; one that scrolls has it made as it is drawn. */
    private val ahead = Runnable {
        if (stale && visibility == VISIBLE && width > 0 && page.scrollY == 0) bake()
    }

    /** A page without blurred edges has no use for the pictures: they are as long as a page. */
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (this.visibility != GONE) return
        blurred = emptyList()
        stale = true
        riding = null
        ridden = null
        removeCallbacks(ahead)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(ahead)
    }

    override fun onDraw(canvas: Canvas) {
        // It only passed under the edge: nothing is left to follow.
        if (riding?.let(::isOver) == false) {
            riding = null
            ridden = null
        }
        // A page at rest has nothing over its heading: the head comes in with the scroll.
        val here = when (edge) {
            Edge.TOP -> (page.scrollY / COMES_IN).coerceIn(0f, 1f)
            Edge.BOTTOM -> 1f
        }
        if (here == 0f) return
        // A picture that moves on the page has the blur follow it at a few frames a second.
        val due = if (stale) bakedAt + BAKE_EVERY_MS else ridden?.plus(RIDDEN_EVERY_MS)
        if (due != null) {
            val wait = due - SystemClock.uptimeMillis()
            if (blurred.isEmpty() || wait <= 0) bake() else postInvalidateDelayed(wait)
        }
        // The page's top in this view, and that of the blurred part of it.
        val top = partTop() - page.scrollY - this.top
        val w = width.toFloat()
        at.set(0f, top.toFloat(), w, top + partHeight().toFloat())
        for (y in 0 until height step STRIP) {
            // From the page's side, 0, to the screen's edge, 1.
            val down = (y + STRIP / 2f) / height
            val share = if (edge == Edge.TOP) 1 - down else down
            canvas.withClip(0, y, width, min(y + STRIP, height)) {
                STEPS.forEachIndexed { i, step ->
                    val seen = step.seen(share)
                    // Whole, the next one covers it.
                    if (seen > 0 && (STEPS.getOrNull(i + 1)?.seen(share) ?: 0f) < 1) {
                        paint.alpha = (seen * here * OPAQUE).roundToInt()
                        drawBitmap(blurred[i], null, at, paint)
                    }
                }
            }
        }
        paint.alpha = (here * OPAQUE).roundToInt()
        at.set(0f, 0f, w, height.toFloat())
        canvas.drawBitmap(wash ?: washOf(height).also { wash = it }, null, at, paint)
    }

    /** Draws the edge at its place on a picture of the whole page. */
    fun drawInPlace(canvas: Canvas) {
        if (visibility != VISIBLE || height == 0) return
        canvas.withTranslation(left.toFloat(), top.toFloat()) { draw(this) }
    }

    /** The top of the blurred part, on the page. */
    private fun partTop(): Int = if (edge == Edge.TOP) 0 else Dims.FOOT_Y - OVER

    /**
     * The height of the blurred part, whole at every size it is made in: what the edge covers at
     * rest and as far as the page scrolls.
     */
    private fun partHeight(): Int {
        val covers = if (edge == Edge.TOP) Dims.HEAD_H else Dims.FOOT_H
        val high = max(pageHeight, Dims.SCREEN_H) - Dims.SCREEN_H + covers + OVER
        return ceil(high.toFloat() / SMALLEST).toInt() * SMALLEST
    }

    private fun bake() {
        val high = partHeight()
        val half = createBitmap(width / 2, high / 2)
        with(Canvas(half)) {
            drawColor(ground)
            scale(1 / 2f, 1 / 2f)
            translate(0f, -partTop().toFloat())
            page.drawWithoutRing(this)
        }
        val quarter = half.scaled(1, 2)
        val eighth = quarter.scaled(1, 2)
        val sixteenth = eighth.scaled(1, 2)
        // Larger again in steps of two: each one softens the squares of the smaller picture.
        blurred = listOf(
            quarter.scaled(2, 1),
            eighth.scaled(2, 1).scaled(2, 1),
            sixteenth.scaled(2, 1).scaled(2, 1),
        )
        // On the graphics chip before the frame that shows them, not in it.
        blurred.forEach(Bitmap::prepareToDraw)
        stale = false
        ridden = null
        riding = null
        bakedAt = SystemClock.uptimeMillis()
    }

    /** This picture at [times] / [by] of its size: two by two px become one, or one four. */
    private fun Bitmap.scaled(times: Int, by: Int): Bitmap {
        val to = createBitmap(max(1, width * times / by), max(1, height * times / by))
        val whole = RectF(0f, 0f, to.width.toFloat(), to.height.toFloat())
        Canvas(to).drawBitmap(this, null, whole, softly)
        return to
    }

    private val softly = Paint(Paint.FILTER_BITMAP_FLAG)

    /** The ground's colour, from nothing at the page's side to [Edge.wash], [high] px high. */
    private fun washOf(high: Int): Bitmap {
        val colours = RISE.map {
            ColorUtils.setAlphaComponent(ground, (it * edge.wash * OPAQUE).roundToInt())
        }
        val from = if (edge == Edge.TOP) high.toFloat() else 0f
        val to = if (edge == Edge.TOP) high * (1 - edge.washed) else high * edge.washed
        val rise = Paint()
        rise.shader = LinearGradient(
            0f, from, 0f, to, colours.toIntArray(), null, Shader.TileMode.CLAMP,
        )
        return createBitmap(1, high).also { Canvas(it).drawPaint(rise) }
    }

    /** One blur, coming in from the share [from] of the edge's height, whole at [full]. */
    private class Step(val from: Float, val full: Float) {
        fun seen(share: Float): Float = ((share - from) / (full - from)).coerceIn(0f, 1f)
    }

    private companion object {
        /**
         * The three blurs, the weakest first: each comes in over the one before. One strong blur
         * alone would show the sharp words through its own faint start.
         */
        val STEPS = listOf(Step(0f, 0.2f), Step(0.15f, 0.45f), Step(0.4f, 0.8f))

        /** The edge is drawn in strips this high, each with its own share of the blurs. */
        const val STRIP = 4

        /** How far past the edge the blurred part goes, so its own border is never seen. */
        const val OVER = 32

        /** The smallest picture is one of this many parts of the page's size. */
        const val SMALLEST = 16

        /** The scroll the head has come in at. */
        const val COMES_IN = 24f

        const val BAKE_EVERY_MS = 250L

        /** The same while only a view on a ride has changed under it. */
        const val RIDDEN_EVERY_MS = 1000L

        /** How long after a page's last change its head is made: a page comes in within 320 ms. */
        const val AHEAD_MS = 400L

        /** How the wash rises, in even steps: slow at first, so it has no border. */
        val RISE = listOf(0f, 0.08f, 0.26f, 0.5f, 0.74f, 0.92f, 1f)

        const val OPAQUE = 255
    }
}

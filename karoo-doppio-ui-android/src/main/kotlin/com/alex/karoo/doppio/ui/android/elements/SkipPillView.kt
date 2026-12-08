package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.view.View
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The view of [SkipPill]: a fully round pill with its word in the middle, at the right of its
 * room, as wide as the word needs ([Dims.SKIP_W] at least). A finger presses it over its whole
 * `touch`, past the pill it draws ([reach]). The ring goes round the pill drawn: [pill] is the
 * pill's box, the ring's part. When only its word changes, the pill layer [morph]s it: the pill's
 * width slides from the old word's to the new one's, and the new word stands in it at once, kept
 * inside the pill while it grows (owner, 2026-12-08: the slide is good, a fading word was not).
 */
class SkipPillView(context: Context) : ElementView<SkipPill>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = TextPen()
    private var word = ""
    private val pill = View(context)
    private val clip = Path()

    /** The word it morphs from, `null` when it does not, and how far: 0 the old, 1 the new. */
    private var from: String? = null
    private var progress = 1f

    override val reach = Rect()

    init {
        setWillNotDraw(false)
        addView(pill)
    }

    override fun partView(part: Int): View = pill

    /** Round ends, as the pill's. */
    override val focus: FocusLook
        get() = FocusLook.Ring(
            height / 2 + Dims.PILL_RING_GAP + Dims.RING,
            gap = Dims.PILL_RING_GAP,
        )

    override fun bind(e: SkipPill, deps: UiDeps) {
        speakOrHide(e.spoken)
        word = e.word
        val touch = e.touch ?: e.rect
        reach.set(
            (e.rect.x - touch.x).roundToInt().coerceAtLeast(0),
            (e.rect.y - touch.y).roundToInt().coerceAtLeast(0),
            (touch.x + touch.w - e.rect.x - e.rect.w).roundToInt().coerceAtLeast(0),
            (touch.y + touch.h - e.rect.y - e.rect.h).roundToInt().coerceAtLeast(0),
        )
        paint.color = deps.palette.fill2
        pen.set(deps.fonts, TextFamily.SANS, WORD_WEIGHT, WORD_SIZE, deps.palette.link)
        placePill()
        invalidate()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        placePill()
    }

    /**
     * Draws the morph from the word [from] at [progress] (0 … 1), or none with [from] `null`:
     * the pill layer calls it on every frame of its motion.
     */
    fun morph(from: String?, progress: Float) {
        val next = if (progress >= 1f) null else from
        if (next == this.from && progress == this.progress) return
        this.from = next
        this.progress = if (next == null) 1f else progress
        placePill()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val old = from
        val left = w - pillWidth()
        canvas.drawRoundRect(left, 0f, w, h, h / 2, h / 2, paint)
        if (old == null) {
            pen.draw(canvas, word, left, 0f, w - left, h, TextAlign.CENTER)
            return
        }
        // The new word at once, centred in the pill as it slides, never past its round ends.
        canvas.save()
        clip.rewind()
        clip.addRoundRect(left, 0f, w, h, h / 2, h / 2, Path.Direction.CW)
        canvas.clipPath(clip)
        pen.draw(canvas, word, left, 0f, w - left, h, TextAlign.CENTER)
        canvas.restore()
    }

    /** The width of the pill for [text]: the word and [Dims.SKIP_PAD] to either end. */
    private fun widthFor(text: String): Float = (pen.width(text) + 2 * Dims.SKIP_PAD)
        .coerceIn(Dims.SKIP_W.toFloat(), max(Dims.SKIP_W, width).toFloat())

    /** The pill's width now: its word's, or on the way there from the old word's. */
    private fun pillWidth(): Float {
        val old = from ?: return widthFor(word)
        val a = widthFor(old)
        return a + (widthFor(word) - a) * progress
    }

    private fun placePill() {
        if (width == 0) return
        pill.layout((width - pillWidth()).roundToInt(), 0, width, height)
    }

    private companion object {
        const val WORD_SIZE = 22f
        const val WORD_WEIGHT = 600
    }
}

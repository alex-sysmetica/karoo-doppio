package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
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
 * pill's box, the ring's part.
 */
class SkipPillView(context: Context) : ElementView<SkipPill>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = TextPen()
    private var word = ""
    private val pill = View(context)

    override val reach = Rect()

    init {
        setWillNotDraw(false)
        addView(pill)
    }

    override fun partView(part: Int): View = pill

    /** Round ends, as the pill's. */
    override val focus: FocusLook
        get() = FocusLook.Ring(height / 2 + Dims.RING_GAP + Dims.RING)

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

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val left = w - pillWidth()
        canvas.drawRoundRect(left, 0f, w, h, h / 2, h / 2, paint)
        pen.draw(canvas, word, left, 0f, w - left, h, TextAlign.CENTER)
    }

    /** The pill's width: its word and [Dims.SKIP_PAD] to either end, in [Dims.SKIP_W] … room. */
    private fun pillWidth(): Float = (pen.width(word) + 2 * Dims.SKIP_PAD)
        .coerceIn(Dims.SKIP_W.toFloat(), max(Dims.SKIP_W, width).toFloat())

    private fun placePill() {
        if (width == 0) return
        pill.layout((width - pillWidth()).roundToInt(), 0, width, height)
    }

    private companion object {
        const val WORD_SIZE = 22f
        const val WORD_WEIGHT = 600
    }
}

package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.roundToInt

/**
 * The view of [SkipPill]: a fully round pill with its word in the middle. A finger presses it
 * over its whole `touch`, past the pill it draws ([reach]).
 */
class SkipPillView(context: Context) : ElementView<SkipPill>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = TextPen()
    private var word = ""

    override val reach = Rect()

    init {
        setWillNotDraw(false)
    }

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
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, paint)
        pen.draw(canvas, word, 0f, 0f, w, h, TextAlign.CENTER)
    }

    private companion object {
        const val WORD_SIZE = 22f
        const val WORD_WEIGHT = 600
    }
}

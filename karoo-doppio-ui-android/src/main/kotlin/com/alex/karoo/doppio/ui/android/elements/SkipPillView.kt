package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Dims

/** The view of [SkipPill]: a fully round pill with its word in the middle. */
class SkipPillView(context: Context) : ElementView<SkipPill>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = TextPen()
    private var word = ""

    init {
        setWillNotDraw(false)
    }

    /** Round ends, as the pill's. */
    override val focus: FocusLook
        get() = FocusLook.Ring(height / 2 + Dims.RING_GAP + Dims.RING)

    override fun bind(e: SkipPill, deps: UiDeps) {
        speakOrHide(e.spoken)
        word = e.word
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

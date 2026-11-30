package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.Dots

/** The view of [Dots]: one dot per page from the left, the current page's one longer and darker. */
class DotsView(context: Context) : ElementView<Dots>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dots: Dots? = null
    private var rest = 0
    private var current = 0

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: Dots, deps: UiDeps) {
        speakOrHide(e.spoken)
        dots = e
        rest = deps.palette.dot
        current = deps.palette.dotOn
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val dots = dots ?: return
        val top = (height - DOT) / 2
        var x = 0f
        for (i in 0 until dots.count) {
            val w = if (i == dots.current) CURRENT_W else DOT
            paint.color = if (i == dots.current) current else rest
            canvas.drawRoundRect(x, top, x + w, top + DOT, DOT / 2, DOT / 2, paint)
            x += w + GAP
        }
    }

    private companion object {
        const val DOT = 12f
        const val CURRENT_W = 32f
        const val GAP = 8f
    }
}

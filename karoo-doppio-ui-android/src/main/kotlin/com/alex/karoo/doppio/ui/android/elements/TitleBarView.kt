package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.android.TextPen

/** The view of [TitleBar]: the title in the middle, a line inside the bottom edge. */
class TitleBarView(context: Context) : ElementView<TitleBar>(context) {
    private val ground = Paint()
    private val line = Paint()
    private val pen = TextPen()
    private var text = ""

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: TitleBar, deps: UiDeps) {
        speakOrHide(e.spoken)
        text = e.text
        ground.color = deps.palette.page
        line.color = deps.palette.line
        val ink = deps.palette.text
        pen.set(deps.fonts, TextFamily.SANS, TITLE_WEIGHT, TITLE_SIZE, ink, TITLE_TRACKING)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, ground)
        canvas.drawRect(0f, h - LINE, w, h, line)
        val top = (h - LINE - TITLE_SIZE) / 2
        pen.draw(canvas, text, 0f, top, w, TITLE_SIZE, TextAlign.CENTER)
    }

    private companion object {
        const val LINE = 2f
        const val TITLE_SIZE = 25f
        const val TITLE_WEIGHT = 600

        /** In em. */
        const val TITLE_TRACKING = 0.05f
    }
}

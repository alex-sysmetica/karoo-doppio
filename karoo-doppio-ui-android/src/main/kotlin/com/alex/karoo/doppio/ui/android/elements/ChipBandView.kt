package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.ChipBand

/** The view of [ChipBand]: the page's ground with a line inside its bottom edge. */
class ChipBandView(context: Context) : ElementView<ChipBand>(context) {
    private val ground = Paint()
    private val line = Paint()

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: ChipBand, deps: UiDeps) {
        speakOrHide(e.spoken)
        ground.color = deps.palette.page
        line.color = deps.palette.divider
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, ground)
        canvas.drawRect(0f, h - LINE, w, h, line)
    }

    private companion object {
        const val LINE = 2f
    }
}

package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Dims

/** The view of [Link]: its text in the middle, no ground. */
class LinkView(context: Context) : ElementView<Link>(context) {
    private val pen = TextPen()
    private var text = ""

    init {
        setWillNotDraw(false)
    }

    /** Round ends, as a pill's. */
    override val focus: FocusLook
        get() = FocusLook.Ring(height / 2 + Dims.RING_GAP + Dims.RING)

    override fun bind(e: Link, deps: UiDeps) {
        speakOrHide(e.spoken)
        text = e.text
        pen.set(deps.fonts, TextFamily.SANS, TEXT_WEIGHT, TEXT_SIZE, deps.palette.link)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val top = (height - TEXT_SIZE) / 2
        pen.draw(canvas, text, 0f, top, width.toFloat(), TEXT_SIZE, TextAlign.CENTER)
    }

    private companion object {
        /** A dialog button's word on the Karoo: 12 sp, SemiBold. */
        const val TEXT_SIZE = 23f
        const val TEXT_WEIGHT = 600
    }
}

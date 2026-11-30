package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.android.TextPen

/** The view of [VersionLabel]: the version, faint, in the middle of its place. */
class VersionLabelView(context: Context) : ElementView<VersionLabel>(context) {
    private val pen = TextPen()
    private var text = ""

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: VersionLabel, deps: UiDeps) {
        speakOrHide(e.spoken)
        text = e.text
        pen.set(deps.fonts, TextStyle.MONO, deps.palette.version)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        pen.draw(canvas, text, 0f, 0f, width.toFloat(), height.toFloat(), TextAlign.CENTER)
    }
}

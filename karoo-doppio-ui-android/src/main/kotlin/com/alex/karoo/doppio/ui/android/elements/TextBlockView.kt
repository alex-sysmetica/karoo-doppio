package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.colourOf
import java.util.Locale

/**
 * The view of [Text]: the element's lines, one by one at the style's pitch, at the text's own size
 * where it has one. It never wraps, and a line that is too long runs out of the view. An eyebrow
 * is centred in its height, every other style starts at the top.
 */
class TextBlockView(context: Context) : ElementView<Text>(context) {
    private val pen = TextPen()
    private var text: Text? = null
    private var lines: List<String> = emptyList()

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: Text, deps: UiDeps) {
        speakOrHide(e.spoken)
        text = e
        // The style's own capitals, never by the system's language: that is not the app's.
        lines = if (e.style.caps) e.lines.map { it.uppercase(Locale.ROOT) } else e.lines
        val style = e.style
        val size = (e.sizePx ?: style.sizePx).toFloat()
        val colour = if (e.accent) deps.palette.accent else deps.palette.colourOf(style)
        pen.set(deps.fonts, style.family, style.weight, size, colour, style.trackingEm.toFloat())
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val text = text ?: return
        val pitch = text.pitchPx.toFloat()
        val spare = if (text.style == TextStyle.EYEBROW) height - lines.size * pitch else 0f
        for (i in lines.indices) {
            val top = spare / 2 + i * pitch
            pen.draw(canvas, lines[i], 0f, top, width.toFloat(), pitch, text.align)
        }
    }
}

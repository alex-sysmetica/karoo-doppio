package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen

/** The view of [MarkText]: a mark in the accent colour, with or without a text after it. */
class MarkTextView(context: Context) : ElementView<MarkText>(context) {
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPen()
    private val tag = TagMark()
    private var shown: MarkText? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: MarkText, deps: UiDeps) {
        speakOrHide(e.spoken)
        shown = e
        this.deps = deps
        disc.color = deps.palette.accent
        text.set(deps.fonts, TextStyle.BODY, deps.palette.text)
        tag.bind(
            e.takeIf { it.look == MarkLook.TAG }
                ?.let { Tag(it.mark, it.lines.single(), TagAt.BELOW, it.colour) },
            deps,
        )
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val e = shown ?: return
        val deps = deps ?: return
        val palette = deps.palette
        when (e.look) {
            MarkLook.LIST -> {
                // The disc stands on the first line.
                val middle = LINE / 2
                canvas.drawCircle(DISC / 2, middle, DISC / 2, disc)
                Marks.draw(
                    canvas, deps.icons, e.mark, MarkSlot.SMALL_TICK, DISC / 2, middle,
                    palette.onAccent,
                )
                e.lines.forEachIndexed { i, line ->
                    text.draw(canvas, line, TEXT_X, i * LINE, 0f, LINE)
                }
            }
            MarkLook.ALONE -> Marks.draw(
                canvas, deps.icons, e.mark, MarkSlot.PILL, width / 2f, height / 2f, palette.accent,
            )
            MarkLook.TAG -> tag.draw(canvas, 0f, height / 2f)
        }
    }

    private companion object {
        const val DISC = MarkText.DISC.toFloat()
        const val TEXT_X = MarkText.TEXT_X.toFloat()
        val LINE = TextStyle.BODY.pitchPx.toFloat()
    }
}

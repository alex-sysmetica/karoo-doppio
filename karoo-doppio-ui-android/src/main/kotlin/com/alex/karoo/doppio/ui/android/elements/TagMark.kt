package com.alex.karoo.doppio.ui.android.elements

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.android.TextPen
import kotlin.math.floor

/**
 * Draws a [Tag]: its outline, mark and word in its own colour, else the accent colour. It has no
 * fill, so a selected card and a focused row show through it. A tag that warns is filled in the
 * warning colour instead, and needs no outline. One per view, so a draw allocates
 * nothing.
 */
class TagMark {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = LINE
    }
    private val pen = TextPen()
    private val box = RectF()
    private var tag: Tag? = null
    private var deps: UiDeps? = null
    private var ink = 0

    fun bind(tag: Tag?, deps: UiDeps) {
        this.tag = tag
        this.deps = deps
        ink = when {
            tag?.warns == true -> deps.palette.onWarning
            else -> tag?.colour?.let(deps.palette::swatch) ?: deps.palette.accent
        }
        pen.set(deps.fonts, Tag.STYLE, ink)
    }

    /**
     * Draws the tag from [left], its middle at [around] or half a pixel above it: the outline and
     * the mark are sharp on whole pixels only. Nothing without a tag.
     */
    fun draw(canvas: Canvas, left: Float, around: Float) {
        val tag = tag ?: return
        val deps = deps ?: return
        val w = Tag.width(pen.width(tag.text).toDouble()).toFloat()
        val half = LINE / 2
        val top = floor(around - H / 2)
        val middle = top + H / 2
        box.set(left + half, top + half, left + w - half, top + H - half)
        if (tag.warns) {
            box.set(left, top, left + w, top + H)
            paint.style = Paint.Style.FILL
            paint.color = deps.palette.warning
        } else {
            paint.style = Paint.Style.STROKE
            paint.color = ink
        }
        val radius = box.height() / 2
        canvas.drawRoundRect(box, radius, radius, paint)
        val markX = left + PAD_START + MARK / 2
        Marks.draw(canvas, deps.icons, tag.mark, MarkSlot.TAG, markX, middle, ink)
        pen.draw(canvas, tag.text, left + PAD_START + MARK + MARK_GAP, top, 0f, H)
    }

    private companion object {
        const val LINE = 2f
        const val H = Tag.H.toFloat()
        const val PAD_START = Tag.PAD_START.toFloat()
        const val MARK = Tag.MARK.toFloat()
        const val MARK_GAP = Tag.MARK_GAP.toFloat()
    }
}

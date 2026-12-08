package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The view of [Swatch]: the colour in a circle over its name. The selected one is on a grey tile,
 * its circle as large as its room, with no white gap or ring of another colour round it (owner,
 * 2026-12-08, KE-105).
 */
class SwatchView(context: Context) : ElementView<Swatch>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = TextPen()
    private var swatch: Swatch? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override val focus: FocusLook =
        FocusLook.Ring(outerRadius = RADIUS.toInt() + Dims.RING_GAP + Dims.RING)

    override fun bind(e: Swatch, deps: UiDeps) {
        speakOrHide(e.spoken)
        swatch = e
        this.deps = deps
        pen.set(deps.fonts, TextFamily.SANS, NAME_WEIGHT, NAME_LINE, deps.palette.text)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val swatch = swatch ?: return
        val palette = deps?.palette ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (swatch.selected) {
            paint.color = palette.selectedFill
            canvas.drawRoundRect(0f, 0f, w, h, RADIUS, RADIUS, paint)
        }
        // The room round the circle is part of it, so a selected tile has the same space above
        // the ring as below the name.
        val circle = 2 * (DOT_R + ROOM)
        val top = (h - circle - GAP - NAME_LINE) / 2
        val y = top + circle / 2
        val colour = palette.swatch(swatch.colour)
        if (swatch.selected) {
            disc(canvas, w / 2, y, DOT_R + ROOM, colour)
        } else {
            disc(canvas, w / 2, y, DOT_R + LINE, palette.swatchRing)
            disc(canvas, w / 2, y, DOT_R, colour)
        }
        pen.draw(canvas, swatch.name, 0f, top + circle + GAP, w, NAME_LINE, TextAlign.CENTER)
    }

    private fun disc(canvas: Canvas, x: Float, y: Float, radius: Float, colour: Int) {
        paint.color = colour
        canvas.drawCircle(x, y, radius, paint)
    }

    private companion object {
        const val RADIUS = 16f

        /** The radius of the colour's circle. */
        const val DOT_R = 30f

        /** Round the circle: room a selected one grows into. */
        const val ROOM = 7f

        /** The thin ring of a swatch that is not selected. */
        const val LINE = 2f

        /** Between the circle's room and the name. */
        const val GAP = 6f

        /**
         * The name: 20 px Medium in the text colour, between the design's 16 and the page intro's
         * 23, which read too big in black (owner, 2026-12-08, KE-105). Its line box is its size.
         */
        const val NAME_LINE = 20f
        const val NAME_WEIGHT = 500
    }
}

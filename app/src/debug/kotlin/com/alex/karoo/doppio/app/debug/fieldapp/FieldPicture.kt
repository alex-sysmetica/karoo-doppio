package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import kotlin.math.max
import kotlin.math.min

/**
 * A field as the engine planned it and the app painted it, under its icon on the Icons page: each
 * Karoo pixel a square of [zoom] tablet pixels, never filtered, in a thin frame of [line], centred.
 * Where it does not fit at [zoom], it takes the largest whole zoom at which it does. Until its
 * [picture] comes, the empty frame holds its place, [wide] by [tall] Karoo px.
 */
@SuppressLint("ViewConstructor")
class FieldPicture(context: Context, private val wide: Int, private val tall: Int) : View(context) {
    var picture: Bitmap? = null
        set(value) {
            if (field === value) return
            field = value
            invalidate()
        }

    /** Tablet px per Karoo px. */
    var zoom: Int = 1
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            invalidate()
        }

    var line: Int = 0
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private val pixels = Paint().apply { isFilterBitmap = false }
    private val frame = Paint().apply { style = Paint.Style.STROKE }
    private val target = Rect()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val free = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
        val width = if (free) wide * zoom + 2 * EDGE else MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(width, resolveSize(tall * fit(width) + 2 * EDGE, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val z = fit(width)
        val left = (width - wide * z) / 2
        target.set(left, EDGE, left + wide * z, EDGE + tall * z)
        picture?.let { canvas.drawBitmap(it, null, target, pixels) }
        frame.color = line
        frame.strokeWidth = EDGE.toFloat()
        val half = EDGE / 2f
        canvas.drawRect(
            target.left - half, target.top - half, target.right + half, target.bottom + half, frame,
        )
    }

    private fun fit(width: Int): Int = max(1, min(zoom, (width - 2 * EDGE) / wide))

    private companion object {
        /** The frame, in px, outside the picture. */
        const val EDGE = 2
    }
}

package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import android.view.View
import android.view.ViewGroup
import kotlin.math.max
import kotlin.math.min

/**
 * Lays its children in [columns] columns of one width, row by row, [hGap] and [vGap] apart. Each
 * child gets exactly the column's width; each row is as tall as its tallest child, the children
 * at its top. It takes the width its parent gives it, so it needs a parent that gives one.
 */
@SuppressLint("ViewConstructor")
class ColumnGrid(context: Context, private val hGap: Int, private val vGap: Int) :
    ViewGroup(context) {
    /** How many children stand side by side; a change lays them out again. */
    var columns: Int = 1
        set(value) {
            val n = value.coerceAtLeast(1)
            if (field == n) return
            field = n
            requestLayout()
        }

    /** The column's width, from the last measure. */
    private var cell = 0

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val wide = MeasureSpec.getSize(widthSpec)
        val inner = wide - paddingLeft - paddingRight
        cell = ((inner - hGap * (columns - 1)) / columns).coerceAtLeast(0)
        val exact = MeasureSpec.makeMeasureSpec(cell, MeasureSpec.EXACTLY)
        val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        var tall = 0
        var column = 0
        var tallest = 0
        for (k in 0 until childCount) {
            val child = getChildAt(k)
            if (child.visibility == GONE) continue
            child.measure(exact, free)
            if (column == columns) {
                tall += tallest + vGap
                column = 0
                tallest = 0
            }
            tallest = max(tallest, child.measuredHeight)
            column++
        }
        tall += tallest + paddingTop + paddingBottom
        setMeasuredDimension(wide, resolveSize(tall, heightSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        var y = paddingTop
        var column = 0
        var tallest = 0
        for (k in 0 until childCount) {
            val child = getChildAt(k)
            if (child.visibility == GONE) continue
            if (column == columns) {
                y += tallest + vGap
                column = 0
                tallest = 0
            }
            val x = paddingLeft + column * (cell + hGap)
            child.layout(x, y, x + child.measuredWidth, y + child.measuredHeight)
            tallest = max(tallest, child.measuredHeight)
            column++
        }
    }

    override fun generateDefaultLayoutParams(): LayoutParams =
        LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
}

/** A line of the Icons page's key, with its words. */
enum class KeyItem(val text: String) {
    BOX("The icon’s 38-unit box"),
    ROOM("Room for marks, 1 unit past the box"),
    CENTRE("The box’s centre lines"),
    SHAPE("Edges of the shape"),
    ALIGNED("Edge of a mark, the same on every icon"),
    OWN("Edge of a mark with its own place, kept on purpose"),
    OFF("Edge of a mark, not aligned"),
    GAP("Smallest gap between two parts"),
    WIDTH("How wide a bottom mark is"),
    PLAIN("Our plain icon behind, when switched on"),
    FAMILY("Family line: the family's arrows and bars stand on it"),
    EDGES("Nearest and farthest edge of a lap group, across families"),
}

/**
 * The sample of a [KeyItem] on the Icons page, in the colours of the sheets ([colours]), drawn on
 * a square of 22 units scaled to the view. A change of [colours] only draws again.
 */
@SuppressLint("ViewConstructor")
class KeySwatch(context: Context, private val item: KeyItem) : View(context) {
    var colours: SheetColours = SheetColours.LIGHT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        pathEffect = when (item) {
            KeyItem.ROOM -> DashPathEffect(floatArrayOf(3f, 2.4f), 0f)
            KeyItem.SHAPE -> DashPathEffect(floatArrayOf(2f, 2f), 0f)
            KeyItem.ALIGNED, KeyItem.OWN, KeyItem.OFF -> DashPathEffect(floatArrayOf(3f, 2f), 0f)
            KeyItem.FAMILY -> DashPathEffect(floatArrayOf(1.5f, 2.5f), 0f)
            else -> null
        }
    }

    override fun onDraw(canvas: Canvas) {
        val save = canvas.save()
        val scale = min(width, height) / SIDE
        canvas.scale(scale, scale)
        when (item) {
            KeyItem.BOX -> square(canvas, colours.box, THICK)
            KeyItem.ROOM -> square(canvas, colours.room, THIN)
            KeyItem.CENTRE -> {
                pen(colours.mid, THIN)
                canvas.drawLine(MID, 1f, MID, SIDE - 1f, paint)
                canvas.drawLine(1f, MID, SIDE - 1f, MID, paint)
            }
            KeyItem.SHAPE -> across(canvas, colours.edge, THIN)
            KeyItem.ALIGNED -> across(canvas, colours.ok, THICK)
            KeyItem.OWN -> across(canvas, colours.own, THICK)
            KeyItem.OFF -> across(canvas, colours.off, THICK)
            KeyItem.GAP -> {
                pen(colours.gap, HEAVY)
                canvas.drawLine(3f, MID, 19f, MID, paint)
                canvas.drawLine(3f, 7f, 3f, 15f, paint)
                canvas.drawLine(19f, 7f, 19f, 15f, paint)
            }
            KeyItem.WIDTH -> {
                pen(colours.fg, THIN)
                canvas.drawLine(2f, 6f, 2f, 16f, paint)
                canvas.drawLine(20f, 6f, 20f, 16f, paint)
                canvas.drawLine(2f, MID, 20f, MID, paint)
            }
            KeyItem.PLAIN -> {
                pen(colours.plain, THICK)
                canvas.drawCircle(MID, MID, RING, paint)
            }
            KeyItem.FAMILY -> {
                pen(colours.ok, THICK)
                canvas.drawLine(MID, 1f, MID, SIDE - 1f, paint)
            }
            KeyItem.EDGES -> {
                pen(colours.muted, THIN)
                canvas.drawLine(7f, 1f, 7f, SIDE - 1f, paint)
                canvas.drawLine(15f, 1f, 15f, SIDE - 1f, paint)
            }
        }
        canvas.restoreToCount(save)
    }

    private fun pen(argb: Int, width: Float) {
        paint.color = argb
        paint.strokeWidth = width
    }

    private fun square(canvas: Canvas, argb: Int, width: Float) {
        pen(argb, width)
        canvas.drawRect(2f, 2f, SIDE - 2f, SIDE - 2f, paint)
    }

    private fun across(canvas: Canvas, argb: Int, width: Float) {
        pen(argb, width)
        canvas.drawLine(1f, MID, SIDE - 1f, MID, paint)
    }

    private companion object {
        /** The square's side and middle, in units. */
        const val SIDE = 22f
        const val MID = 11f
        const val RING = 8f

        /** Line widths in units. */
        const val THIN = 1.4f
        const val THICK = 1.6f
        const val HEAVY = 1.8f
    }
}

/** Sets a span of text in [face], one of the typefaces the app's fonts already hold. */
class FaceSpan(private val face: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(paint: TextPaint) {
        paint.typeface = face
    }

    override fun updateMeasureState(paint: TextPaint) {
        paint.typeface = face
    }
}

package com.alex.karoo.doppio.ui.android.elements

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.alex.karoo.doppio.ui.android.UiPalette
import kotlin.math.ceil
import kotlin.math.max

/**
 * The soft shadow of a card on the drafting paper: a blur of 6 px, 2 px down, round the card and
 * never under it, its corners of the radius [corner] at scale 1. [high] times as wide and as far
 * down for a card that is lifted (KE-242). Drawn in the card's own frame:
 * scaled from the top-left corner and turned about the view's centre with the card.
 *
 * The blur is made once, on the CPU, into a bitmap the size of the scaled card and its margin,
 * then only that bitmap is drawn. Blurring the card on every draw cost each frame of a page's
 * zoom some 4 ms and its first frames 10 to 25 ms more on the Karoo, as the zoom's scale changes
 * from frame to frame, so More on the menu opened sluggishly the first time (KE-108). On the
 * graphics chip the blur also needs programs of its own: the first page with one after an install
 * stood still while they were made (KE-174).
 */
class CardShadow(private val corner: Float, private val high: Float = 1f) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val card = Path()
    private var ink = 0
    private var ground = 0
    private var baked: Baked? = null

    /** Takes the shadow's colour, and an opaque ground for the card that is never drawn. */
    fun dress(palette: UiPalette) {
        if (palette.cellShadow != ink || palette.page != ground) baked = null
        ink = palette.cellShadow
        ground = palette.page
    }

    /**
     * Draws the shadow of a card of [w] × [h], scaled by [scale] and turned by [rotationDeg] about
     * ([pivotX], [pivotY]). The scale is worked into the sizes, not the canvas, so the blur is as
     * wide as the scaled card's.
     */
    fun draw(
        canvas: Canvas,
        w: Int,
        h: Int,
        scale: Float,
        rotationDeg: Float,
        pivotX: Float,
        pivotY: Float,
    ) {
        val shadow = bake(w, h, scale)
        val save = canvas.save()
        if (rotationDeg != 0f) canvas.rotate(rotationDeg, pivotX, pivotY)
        canvas.drawBitmap(shadow.bitmap, -shadow.margin, -shadow.margin, bitmapPaint)
        canvas.restoreToCount(save)
    }

    /** The shadow of a card of [w] × [h] at [scale], made once and kept while they stay. */
    private fun bake(w: Int, h: Int, scale: Float): Baked {
        baked?.takeIf { it.w == w && it.h == h && it.scale == scale }?.let { return it }
        val cardW = w * scale
        val cardH = h * scale
        // Three sigmas hold the whole blur; the offset down comes on top.
        val lift = scale * high
        val margin = ceil(BLUR_REACH * SIGMA * lift + DOWN * lift).toInt().toFloat()
        val bitmap = Bitmap.createBitmap(
            ceil(cardW + 2 * margin).toInt(),
            ceil(cardH + 2 * margin).toInt(),
            Bitmap.Config.ARGB_8888,
        )
        // No density: any canvas draws it pixel for pixel, as the picture slots' bitmaps.
        bitmap.density = Bitmap.DENSITY_NONE
        val radius = corner * scale
        card.rewind()
        card.addRoundRect(0f, 0f, cardW, cardH, radius, radius, Path.Direction.CW)
        paint.color = ground
        paint.setShadowLayer(blurRadius(lift), 0f, DOWN * lift, ink)
        Canvas(bitmap).apply {
            translate(margin, margin)
            clipOutPath(card)
            drawPath(card, paint)
        }
        return Baked(w, h, scale, bitmap, margin).also { baked = it }
    }

    private class Baked(
        val w: Int,
        val h: Int,
        val scale: Float,
        val bitmap: Bitmap,
        val margin: Float,
    )

    /** The radius `setShadowLayer` takes for a blur of sigma `SIGMA × scale`. */
    private fun blurRadius(scale: Float): Float =
        max(MIN_RADIUS, (SIGMA * scale - SIGMA_BASE) / SIGMA_PER_RADIUS)

    private companion object {
        /** A blur of 6 px: sigma 3. */
        const val SIGMA = 3f
        const val DOWN = 2f

        /** How many sigmas from the card's edge the blur still shows. */
        const val BLUR_REACH = 3f

        // Skia turns a shadow's radius into the blur's sigma as 0.57735 × radius + 0.5.
        const val SIGMA_PER_RADIUS = 0.57735f
        const val SIGMA_BASE = 0.5f

        /** A radius of 0 would draw no shadow at all. */
        const val MIN_RADIUS = 0.1f
    }
}

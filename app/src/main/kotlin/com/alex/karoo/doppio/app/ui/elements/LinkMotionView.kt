package com.alex.karoo.doppio.app.ui.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import com.alex.karoo.doppio.app.shell.LinkMotion
import com.alex.karoo.doppio.ui.android.UiPalette
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import kotlin.math.PI
import kotlin.math.sin

/**
 * The view of [LinkMotion]: the Karoo on the left, the phone on the right, a dotted arc between
 * them, and [SHEETS] small pictures on it in the rider's colour. It draws itself anew [FRAME_MS]
 * apart, and only while it is on screen.
 */
class LinkMotionView(context: Context) : ElementView<LinkMotion>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var palette: UiPalette? = null
    private var moves = false
    private val next = Runnable(::invalidate)

    init {
        setWillNotDraw(false)
    }

    override val rides: Boolean get() = moves

    override fun bind(e: LinkMotion, deps: UiDeps) {
        speakOrHide(e.spoken)
        palette = deps.palette
        moves = e.animated
        invalidate()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(next)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val palette = palette ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val time = if (moves) SystemClock.uptimeMillis() % ROUND_MS / ROUND_MS.toFloat() else 0.2f
        val from = w * 0.21f
        val to = w * 0.79f
        val floor = h - 6

        arc(canvas, palette, from, to, h)
        karoo(canvas, palette, from, floor)
        phone(canvas, palette, to, floor, time)
        for (i in 0 until SHEETS) {
            sheet(canvas, palette, (time + i / SHEETS.toFloat()) % 1f, from, to, h)
        }

        removeCallbacks(next)
        if (moves) postDelayed(next, FRAME_MS)
    }

    /** Where a sheet is at [at] of its way: up over the gap and down again. */
    private fun heightAt(at: Float, h: Float): Float =
        h * 0.60f - sin(at * PI).toFloat() * h * 0.42f

    private fun arc(canvas: Canvas, palette: UiPalette, from: Float, to: Float, h: Float) {
        paint.style = Paint.Style.FILL
        paint.color = palette.line
        for (i in 0..DOTS) {
            val at = i / DOTS.toFloat()
            canvas.drawCircle(from + (to - from) * at, heightAt(at, h), 3f, paint)
        }
    }

    /** The bike computer: wide, with a rounded body and two fields on its screen. */
    private fun karoo(canvas: Canvas, palette: UiPalette, x: Float, floor: Float) {
        block(canvas, palette.text, x, floor, 104f, 160f, 18f)
        block(canvas, palette.page, x, floor - 14, 84f, 132f, 6f)
        block(canvas, palette.fill2, x, floor - 82, 72f, 54f, 5f)
        block(canvas, palette.fill2, x, floor - 22, 72f, 54f, 5f)
    }

    /** The phone: slimmer, and a grid on its screen where the sheets land one after the other. */
    private fun phone(canvas: Canvas, palette: UiPalette, x: Float, floor: Float, time: Float) {
        block(canvas, palette.text, x, floor, 92f, 176f, 20f)
        block(canvas, palette.page, x, floor - 8, 78f, 160f, 13f)
        // Each sheet that lands lights the next tile up for a while.
        val landed = time * SHEETS
        for (i in 0 until TILES) {
            val age = ((landed - i) % TILES + TILES) % TILES
            val on = age < 1f
            paint.style = Paint.Style.FILL
            paint.color = if (on) palette.accent else palette.fill2
            val left = x - 31 + i % 2 * 33
            val top = floor - 156 + i / 2 * 50
            box.set(left, top, left + 29, top + 44)
            canvas.drawRoundRect(box, 4f, 4f, paint)
        }
    }

    private fun sheet(
        canvas: Canvas,
        palette: UiPalette,
        at: Float,
        from: Float,
        to: Float,
        h: Float,
    ) {
        // It grows out of the one screen and shrinks into the other.
        val size = minOf(1f, at / 0.18f, (1f - at) / 0.18f)
        if (size <= 0f) return
        val x = from + (to - from) * at
        val y = heightAt(at, h)
        val w = 21f * size
        val tall = 34f * size
        box.set(x - w, y - tall, x + w, y + tall)
        paint.style = Paint.Style.FILL
        paint.color = palette.accent
        canvas.drawRoundRect(box, 7f * size, 7f * size, paint)
        paint.color = palette.onAccent
        box.set(x - w * 0.62f, y - tall * 0.66f, x + w * 0.62f, y - tall * 0.08f)
        canvas.drawRoundRect(box, 3f * size, 3f * size, paint)
        box.set(x - w * 0.62f, y + tall * 0.12f, x + w * 0.62f, y + tall * 0.66f)
        canvas.drawRoundRect(box, 3f * size, 3f * size, paint)
    }

    /** A box [w] × [h] that stands on [floor], its middle at [x]. */
    private fun block(
        canvas: Canvas,
        colour: Int,
        x: Float,
        floor: Float,
        w: Float,
        h: Float,
        corner: Float,
    ) {
        paint.style = Paint.Style.FILL
        paint.color = colour
        box.set(x - w / 2, floor - h, x + w / 2, floor)
        canvas.drawRoundRect(box, corner, corner, paint)
    }

    private companion object {
        const val SHEETS = 3
        const val TILES = 6
        const val DOTS = 18

        /** One sheet's way from the Karoo to the phone. */
        const val ROUND_MS = 3_600L

        /** 30 frames a second. */
        const val FRAME_MS = 33L
    }
}

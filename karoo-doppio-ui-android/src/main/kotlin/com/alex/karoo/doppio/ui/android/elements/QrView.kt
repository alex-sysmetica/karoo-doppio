package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.Qr
import kotlin.math.min

/**
 * The view of [Qr]: a light box with the code in its middle. Every module has the same whole
 * number of px, the largest that leaves the quiet zone free.
 */
class QrView(context: Context) : ElementView<Qr>(context) {
    private val light = Paint(Paint.ANTI_ALIAS_FLAG)

    // No smoothing: the modules stand on whole px.
    private val dark = Paint()
    private var rows: List<String> = emptyList()
    private var module = 0

    init {
        setWillNotDraw(false)
    }

    /** Throws on a matrix that is no QR code or does not fit into the element, naming it. */
    override fun bind(e: Qr, deps: UiDeps) {
        val size = e.rows.size
        require(size >= SMALLEST && e.rows.all { it.length == size }) {
            "The matrix of ${e.id.id} is no square of $SMALLEST modules or more: $size rows"
        }
        module = min(e.rect.w, e.rect.h).toInt() / (size + 2 * QUIET)
        require(module >= 1) { "${e.id.id} has no room for $size modules a side" }
        speakOrHide(e.spoken)
        rows = e.rows
        light.color = deps.palette.qrLight
        dark.color = deps.palette.qrDark
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), RADIUS, RADIUS, light)
        val left = (width - rows.size * module) / 2
        val top = (height - rows.size * module) / 2
        rows.forEachIndexed { y, row ->
            var x = 0
            while (x < row.length) {
                // Dark modules side by side are one box.
                val from = x
                while (x < row.length && row[x] == DARK) x++
                if (x > from) {
                    canvas.drawRect(
                        (left + from * module).toFloat(),
                        (top + y * module).toFloat(),
                        (left + x * module).toFloat(),
                        (top + (y + 1) * module).toFloat(),
                        dark,
                    )
                }
                x++
            }
        }
    }

    private companion object {
        const val RADIUS = 16f
        const val DARK = '1'

        /** The free modules round the code. */
        const val QUIET = 4

        /** The modules a side of the smallest QR code. */
        const val SMALLEST = 21
    }
}

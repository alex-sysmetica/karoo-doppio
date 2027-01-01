package com.alex.karoo.doppio.app.ui.elements

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import androidx.core.graphics.withClip
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import kotlin.math.max

/**
 * Draws the picture of a capture, on a card of the page Screenshots and large on its own page: the
 * picture with round corners, and on a video's the play sign and how long it is.
 */
internal class CapturePainter {
    private val pen = TextPen()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val label = RectF()
    private val part = Rect()
    private val path = Path()

    /**
     * [picture] fills [box] and is cut where its shape differs, as a video's can by a line. Until
     * it is read, `null`, its place is grey.
     */
    fun picture(canvas: Canvas, deps: UiDeps, box: RectF, picture: Bitmap?) {
        paint.style = Paint.Style.FILL
        paint.color = deps.palette.fill
        if (picture == null) {
            canvas.drawRoundRect(box, CORNER, CORNER, paint)
        } else {
            val scale = max(box.width() / picture.width, box.height() / picture.height)
            val partW = (box.width() / scale).toInt()
            val partH = (box.height() / scale).toInt()
            val left = (picture.width - partW) / 2
            val top = (picture.height - partH) / 2
            part.set(left, top, left + partW, top + partH)
            path.rewind()
            path.addRoundRect(box, CORNER, CORNER, Path.Direction.CW)
            canvas.withClip(path) { drawBitmap(picture, part, box, paint) }
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = deps.palette.line
        canvas.drawRoundRect(box, CORNER, CORNER, paint)
    }

    /** The play sign in the middle of [box], and the [length] in its corner. */
    fun film(canvas: Canvas, deps: UiDeps, box: RectF, length: String) {
        val palette = deps.palette
        val x = box.centerX()
        val y = box.centerY()
        paint.style = Paint.Style.FILL
        paint.color = palette.accent
        canvas.drawCircle(x, y, PLAY, paint)
        paint.color = palette.onAccent
        path.rewind()
        path.moveTo(x - PLAY * 0.28f, y - PLAY * 0.42f)
        path.lineTo(x + PLAY * 0.47f, y)
        path.lineTo(x - PLAY * 0.28f, y + PLAY * 0.42f)
        path.close()
        canvas.drawPath(path, paint)
        pen.set(deps.fonts, TextStyle.CAPTION, palette.page)
        val w = pen.width(length) + 2 * LENGTH_PAD
        val right = box.right - CORNER
        val bottom = box.bottom - CORNER
        label.set(right - w, bottom - LENGTH_H, right, bottom)
        paint.color = palette.text
        canvas.drawRoundRect(label, CORNER, CORNER, paint)
        pen.draw(canvas, length, label.left, label.top, w, LENGTH_H, TextAlign.CENTER)
    }

    companion object {
        const val CORNER = 5f
        private const val PLAY = 34f
        private const val LENGTH_H = 30f
        private const val LENGTH_PAD = 8f
    }
}

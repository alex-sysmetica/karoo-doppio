package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.TrimGeometry
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.android.PictureMaker
import com.alex.karoo.doppio.ui.android.PictureParts

/**
 * Draws the picture of Trim the peaks (KE-240), `PictureIds.TRIM_PEAKS`: the temperature of a winter
 * ride, on the white of a card. What counts is a line in the page's colour; the two warm peaks, out
 * of the home and of a café, are dashed and grey. The page writes their names over them
 * ([TrimGeometry]).
 */
internal class TrimChart : PictureMaker {
    override fun make(parts: PictureParts, picture: PictureRef): Bitmap {
        val colour = picture.tint?.let { ColourId(it.name) } ?: ColourIds.KAROO
        val palette = AppPalette.of(colour, night = parts.look != null)
        val w = TrimGeometry.W.toFloat()
        val h = TrimGeometry.H.toFloat()
        val chart = Bitmap.createBitmap(
            TrimGeometry.W, TrimGeometry.H, Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(chart)
        canvas.drawColor(palette.page)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = palette.line
        canvas.drawRect(0f, h - EDGE, w, h, paint)
        paint.style = Paint.Style.STROKE
        paint.color = palette.chevron
        paint.strokeWidth = TRIMMED_LINE
        paint.pathEffect = DashPathEffect(floatArrayOf(DASH, GAP), 0f)
        canvas.drawPath(trimmed(), paint)
        paint.color = palette.accent
        paint.strokeWidth = COUNTED_LINE
        paint.pathEffect = null
        canvas.drawPath(counted(), paint)
        return chart
    }

    /** Out of the warm home, and up and down again in the café. */
    private fun trimmed() = Path().apply {
        moveTo(24f, 20f)
        cubicTo(34f, 66f, 52f, 118f, 96f, 124f)
        moveTo(262f, 126f)
        cubicTo(270f, 66f, 282f, 42f, 312f, 38f)
        cubicTo(330f, 40f, 340f, 118f, 372f, 124f)
    }

    /** The air of the road, before the café and after it. */
    private fun counted() = Path().apply {
        moveTo(96f, 124f)
        cubicTo(130f, 130f, 150f, 118f, 180f, 124f)
        cubicTo(210f, 130f, 240f, 130f, 262f, 126f)
        moveTo(372f, 124f)
        cubicTo(400f, 130f, 430f, 116f, 456f, 122f)
    }

    private companion object {
        const val EDGE = 2f
        const val TRIMMED_LINE = 4f
        const val COUNTED_LINE = 5f
        const val DASH = 8f
        const val GAP = 6f
    }
}

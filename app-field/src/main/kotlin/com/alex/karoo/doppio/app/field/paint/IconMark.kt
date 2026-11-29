// STUB: owned by F2
package com.alex.karoo.doppio.app.field.paint

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.IconPaths

/**
 * The one place that turns a value icon into a drawing: the icon [id] in [box], in the colour
 * [argb].
 *
 * The stub reads no path. For every id it draws the build's stand-in for an icon without a
 * drawing: a filled square from unit 4 to unit 34 of the 38-unit box, with a corner radius of 4
 * units, in [argb]. So it also stands for the unset tile's glyph until the real painter lands.
 * It never throws.
 */
@Suppress("UNUSED_PARAMETER")
class IconMark(icons: IconPaths) {
    fun draw(canvas: Canvas, id: IconId, box: RectF, argb: Int) {
        val unitX = box.width() / BOX_UNITS
        val unitY = box.height() / BOX_UNITS
        val square = RectF(
            box.left + STAND_IN_FROM * unitX,
            box.top + STAND_IN_FROM * unitY,
            box.left + STAND_IN_TO * unitX,
            box.top + STAND_IN_TO * unitY,
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = argb
        }
        canvas.drawRoundRect(square, STAND_IN_RADIUS * unitX, STAND_IN_RADIUS * unitY, paint)
    }

    private companion object {
        /** The side of an icon's box, in units: every path is drawn in it. */
        const val BOX_UNITS = 38f

        /** The stand-in square's first and last unit on both axes, and its corner radius. */
        const val STAND_IN_FROM = 4f
        const val STAND_IN_TO = 34f
        const val STAND_IN_RADIUS = 4f
    }
}

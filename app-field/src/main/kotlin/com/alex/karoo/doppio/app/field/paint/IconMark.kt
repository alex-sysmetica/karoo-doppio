package com.alex.karoo.doppio.app.field.paint

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.IconPaint
import com.alex.karoo.doppio.app.field.IconPath
import com.alex.karoo.doppio.app.field.IconPaths

/**
 * The one place that turns a value icon into a drawing: the icon id in a box, in one colour.
 *
 * - Every path is in the units of the 38-unit box, scaled by `box ÷ 38`.
 * - It draws the parts of [IconParts]: a fill with its rule, a stroke with round joins, or the
 *   filled subpaths of a union, joined with `Path.op(…, UNION)`.
 * - An id without a path draws `dp_glyph`, the placeholder icon. A table without `dp_glyph`
 *   draws nothing for such an id.
 * - A drawing may reach past its box (Baseline's average bar 4.75 units above it): it is never
 *   clipped.
 *
 * It keeps each drawing once parsed, so it is not thread-safe: one per holder, as its painter.
 */
class IconMark(private val icons: IconPaths) {
    private val drawings = HashMap<IconId, List<Part>>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Draws [id] into [box], scaled from the 38-unit box, in [argb]. */
    fun draw(canvas: Canvas, id: IconId, box: RectF, argb: Int) {
        val parts = drawings.getOrPut(id) { parts(icons.of(id) ?: icons.of(IconIds.DP_GLYPH)) }
        if (parts.isEmpty()) return
        val save = canvas.save()
        canvas.translate(box.left, box.top)
        canvas.scale(box.width() / BOX_UNITS, box.height() / BOX_UNITS)
        paint.color = argb
        for (part in parts) {
            paint.strokeOf(part.stroke)
            canvas.drawPath(part.path, paint)
        }
        canvas.restoreToCount(save)
    }

    /** A parsed part: its path, and its stroke where it is stroked, else it is filled. */
    private class Part(val path: Path, val stroke: IconPaint.Stroke? = null)

    private companion object {
        /** The side of an icon's box, in units: every path is drawn in it. */
        const val BOX_UNITS = 38f

        /**
         * The parts of [icon], parsed; none without an icon. Where the parts of a union cannot be
         * united, each is filled on its own, as the retired field mock filled them.
         */
        fun parts(icon: IconPath?): List<Part> {
            if (icon == null) return emptyList()
            val parts = IconParts.of(icon).map(::parsed)
            if (icon.paint != IconPaint.Union) return parts
            val united = Path()
            val joined = parts.all { united.op(it.path, Path.Op.UNION) }
            return if (joined) listOf(Part(united)) else parts
        }

        /** [part] parsed. [IconParts] gives no union part: it would be filled non-zero. */
        fun parsed(part: IconPart): Part {
            val path = PathParser.createPathFromPathData(part.d)
            return when (val paint = part.paint) {
                is IconPaint.Fill -> {
                    if (paint.evenOdd) path.fillType = Path.FillType.EVEN_ODD
                    Part(path)
                }
                is IconPaint.Stroke -> Part(path, paint)
                IconPaint.Union -> Part(path)
            }
        }

        /** Sets [paint] to fill, or to stroke as [stroke] says: round joins, its cap. */
        fun Paint.strokeOf(stroke: IconPaint.Stroke?) {
            if (stroke == null) {
                style = Paint.Style.FILL
                return
            }
            style = Paint.Style.STROKE
            strokeWidth = stroke.width.toFloat()
            strokeCap = if (stroke.roundCap) Paint.Cap.ROUND else Paint.Cap.BUTT
            strokeJoin = Paint.Join.ROUND
        }
    }
}

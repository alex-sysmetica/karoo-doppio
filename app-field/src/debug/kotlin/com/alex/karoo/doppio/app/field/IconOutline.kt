package com.alex.karoo.doppio.app.field

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.paint.IconMark
import com.alex.karoo.doppio.app.field.paint.IconPart
import com.alex.karoo.doppio.app.field.paint.IconParts

/**
 * DEBUG BUILDS ONLY (src/debug): a value icon, or one mark of it, as the area its ink covers, for
 * the field app's Icons page, drawn as an outline or filled: to lay drawings over each other and
 * see where each one ends. A debug outline, not how an icon is drawn: [IconMark] draws every
 * icon and stays the one place that does. Only this module parses paths (module rule 7).
 *
 * - A drawing splits into the parts [IconMark] draws ([IconParts]): a fill with its rule, a
 *   stroke turned into the area it covers, or the subpaths of a union. A mark's shape is one
 *   fill with its rule.
 * - The parts are united into the one area they cover, so an outline runs round the ink, not
 *   round each part or each overlapping subpath. Where they cannot be united, each part keeps
 *   its own outline, as [IconMark] fills each part on its own then.
 * - Every path is in the units of the 38-unit box: the caller scales the canvas to them, so a
 *   width is in units too.
 * - An id without a drawing has no area: no `dp_glyph` stands in for it here.
 *
 * It keeps each area once made, so it is not thread-safe: main thread only.
 */
class IconOutline(private val icons: IconPaths) {
    private val drawings = HashMap<IconId, Area?>()
    private val shapes = HashMap<MarkShape, Area>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }

    /** The area of [id]'s drawing; `null` for an id without one (a choice id). */
    fun of(id: IconId): Area? {
        if (id in drawings) return drawings[id]
        val area = icons.of(id)?.let { icon -> Area(united(IconParts.of(icon).map(::parsed))) }
        drawings[id] = area
        return area
    }

    /** The area of one shape of a mark. */
    fun of(shape: MarkShape): Area = shapes.getOrPut(shape) { Area(united(listOf(parsed(shape)))) }

    /**
     * The areas of [mark]: its shapes, or, for a lap badge, whose shape is not in the table, the
     * circle of its ring ([MarkBox.ring]).
     */
    fun of(mark: MarkBox): List<Area> {
        val ring = mark.ring ?: return mark.shapes.map(::of)
        val oval = Path().apply {
            addOval(
                RectF(ring.l.toFloat(), ring.t.toFloat(), ring.r.toFloat(), ring.b.toFloat()),
                Path.Direction.CW,
            )
        }
        return listOf(Area(listOf(oval)))
    }

    /** One drawing's area: one path, or its parts where they could not be united. */
    inner class Area internal constructor(private val paths: List<Path>) {
        /**
         * Its outline in [argb], [width] units wide: centred on the ink's edge, or, when
         * [inside], all of it inside the ink, so the line's outer side is where the ink ends.
         */
        fun outline(canvas: Canvas, argb: Int, width: Float, inside: Boolean = false) {
            paint.style = Paint.Style.STROKE
            paint.color = argb
            // Inside: twice as wide, clipped to the area, so the half outside is cut away.
            paint.strokeWidth = if (inside) width * 2 else width
            for (path in paths) {
                if (!inside) {
                    canvas.drawPath(path, paint)
                    continue
                }
                val save = canvas.save()
                canvas.clipPath(path)
                canvas.drawPath(path, paint)
                canvas.restoreToCount(save)
            }
        }

        /** The area filled in [argb]. */
        fun fill(canvas: Canvas, argb: Int) {
            paint.style = Paint.Style.FILL
            paint.color = argb
            for (path in paths) canvas.drawPath(path, paint)
        }
    }

    private companion object {
        /**
         * How much a stroke is blown up before it is turned into an area: the stroker follows a
         * curve to about a unit of its own space, far too coarse in the 38-unit box.
         */
        const val FINE = 64f

        /** [part] as a path that fills its area: a stroke becomes the area it covers. */
        fun parsed(part: IconPart): Path {
            val path = PathParser.createPathFromPathData(part.d)
            return when (val paint = part.paint) {
                is IconPaint.Fill -> path.apply {
                    if (paint.evenOdd) fillType = Path.FillType.EVEN_ODD
                }
                is IconPaint.Stroke -> stroked(path, paint)
                IconPaint.Union -> path
            }
        }

        fun parsed(shape: MarkShape): Path = PathParser.createPathFromPathData(shape.d).apply {
            if (shape.evenOdd) fillType = Path.FillType.EVEN_ODD
        }

        /** The area [stroke] covers along [path], as [IconMark] strokes it: round joins. */
        fun stroked(path: Path, stroke: IconPaint.Stroke): Path {
            val big = Path(path).apply { transform(Matrix().apply { setScale(FINE, FINE) }) }
            val pen = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke.width.toFloat() * FINE
                strokeCap = if (stroke.roundCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                strokeJoin = Paint.Join.ROUND
            }
            val area = Path()
            pen.getFillPath(big, area)
            area.transform(Matrix().apply { setScale(1 / FINE, 1 / FINE) })
            return area
        }

        /** [parts] united into one area; the parts as they are where that fails. */
        fun united(parts: List<Path>): List<Path> {
            val area = Path()
            val joined = parts.all { area.op(it, Path.Op.UNION) }
            return if (joined) listOf(area) else parts
        }
    }
}

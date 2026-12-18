package com.alex.karoo.doppio.app.field

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser

/**
 * DEBUG BUILDS ONLY (src/debug), a proof of concept: builds the path of a value icon whose
 * modifiers stand in a legend column beside its shape, by cutting paths, as the icons' generator
 * cuts a shape round a badge. Not how an icon is drawn: [paint.IconMark] draws it as any other.
 * Only this module parses paths (module rule 7), so the field app hands it path data and gets
 * path data back.
 *
 * Every path is in the units of the 38-unit box. A result is written as straight lines that
 * follow each curve to [ERROR] units, as `M`, `L` and `Z`.
 */
object LegendCut {
    /** One path: its data, and whether it is filled with the even-odd rule. */
    data class Shape(val d: String, val evenOdd: Boolean)

    /**
     * A built icon: its path data [d], filled with the even-odd rule where [evenOdd]; the top
     * and bottom of all its ink ([inkTop], [inkBottom]) and of its shape alone ([shapeTop],
     * [shapeBottom]); and the shape's left and right ([shapeLeft], [shapeRight]).
     */
    data class Built(
        val d: String,
        val evenOdd: Boolean,
        val inkTop: Double,
        val inkBottom: Double,
        val shapeTop: Double,
        val shapeBottom: Double,
        val shapeLeft: Double,
        val shapeRight: Double,
    )

    /** How finely a curve is followed, in units. */
    const val ERROR = 0.03f

    /** Far past any icon, in units: the edges of a cut that takes a side away. */
    private const val FAR = 1000f

    /** How much a mark is grown before it is taken out of a drawing, to take it out whole. */
    private const val CLEAN = 0.4f

    /**
     * How much a stroke is blown up before it is turned into an area: the stroker follows a
     * curve to about a unit of its own space, far too coarse in the 38-unit box.
     */
    private const val FINE = 16f

    /**
     * The shape of an icon without its marks: [drawing] with each of [marks] taken out, grown by
     * a little. Where [plain] is given and the shape left has no ink outside it, [plain] is the
     * shape instead: the plain drawing whole, without the cuts the marks made.
     */
    fun shape(drawing: Shape, marks: List<Shape>, plain: Shape?): Shape {
        val left = path(drawing)
        if (marks.isNotEmpty()) {
            left.op(grown(union(marks.map(::path)), CLEAN), Path.Op.DIFFERENCE)
        }
        if (plain != null) {
            val extra = Path(left).apply { op(path(plain), Path.Op.DIFFERENCE) }
            val bounds = RectF().also { extra.computeBounds(it, true) }
            if (extra.isEmpty || bounds.width() < 1f && bounds.height() < 1f) return plain
        }
        return Shape(svg(left), left.fillType == Path.FillType.EVEN_ODD)
    }

    /**
     * [shape] with [marks] drawn on. Where a mark's box comes within [gap] units of the shape, one
     * straight upright cut, [gap] left of the nearest such mark, takes the side of the shape past
     * it away: no round bite. The whole side, top to bottom; where [local], only the part beside
     * the marks that meet it, [gap] above and below them, with straight edges; none where not
     * [trim] (the marks were placed clear of it already). The marks must not overlap each other.
     */
    fun build(
        shape: Shape,
        marks: List<Shape>,
        gap: Float,
        local: Boolean = false,
        trim: Boolean = true,
    ): Built {
        val cut = path(shape)
        val markPaths = marks.map(::path)
        val meeting = markPaths.mapNotNull { mark ->
            val box = RectF().also { mark.computeBounds(it, true) }
            val near = Path().apply {
                addRect(box.left - gap, box.top - gap, box.right + gap, box.bottom + gap,
                    Path.Direction.CW)
            }
            val meets = Path(cut).apply { op(near, Path.Op.INTERSECT) }
            if (meets.isEmpty) null else box
        }
        if (trim && meeting.isNotEmpty()) {
            val edge = meeting.minOf { it.left } - gap
            val top = if (local) meeting.minOf { it.top } - gap else -FAR
            val bottom = if (local) meeting.maxOf { it.bottom } + gap else FAR
            val away = Path().apply { addRect(edge, top, FAR, bottom, Path.Direction.CW) }
            cut.op(away, Path.Op.DIFFERENCE)
        }
        val shapeBounds = RectF().also { cut.computeBounds(it, true) }
        val all = Path(cut)
        markPaths.forEach { all.op(it, Path.Op.UNION) }
        val inkBounds = RectF().also { all.computeBounds(it, true) }
        return Built(
            d = svg(all),
            evenOdd = all.fillType == Path.FillType.EVEN_ODD,
            inkTop = inkBounds.top.toDouble(),
            inkBottom = inkBounds.bottom.toDouble(),
            shapeTop = shapeBounds.top.toDouble(),
            shapeBottom = shapeBounds.bottom.toDouble(),
            shapeLeft = shapeBounds.left.toDouble(),
            shapeRight = shapeBounds.right.toDouble(),
        )
    }

    /**
     * Whether [marks], grown by [gap] units all round, leave [shape] untouched: measured on their
     * real outlines, not their boxes, so a round mark may stand nearer.
     */
    fun clears(shape: Shape, marks: List<Shape>, gap: Float): Boolean {
        val near = grown(union(marks.map(::path)), gap)
        return Path(path(shape)).apply { op(near, Path.Op.INTERSECT) }.isEmpty
    }

    /**
     * The clear units between [shape] and [marks] on their real outlines, to [ERROR] or so: the
     * most they can be grown by and still leave [shape] untouched. 0 where they touch.
     */
    fun distance(shape: Shape, marks: List<Shape>): Double {
        if (!clears(shape, marks, ERROR)) return 0.0
        var lo = ERROR
        var hi = FAR_GAP
        repeat(SEARCH_STEPS) {
            val mid = (lo + hi) / 2
            if (clears(shape, marks, mid)) lo = mid else hi = mid
        }
        return lo.toDouble()
    }

    /** [distance]'s widest look and its steps. */
    private const val FAR_GAP = 16f
    private const val SEARCH_STEPS = 14

    /** The right of [shape]'s ink between [top] and [bottom], in units; `null` if it has none. */
    fun right(shape: Shape, top: Double, bottom: Double): Double? {
        val band = Path().apply {
            addRect(-FAR, top.toFloat(), FAR, bottom.toFloat(), Path.Direction.CW)
        }
        val inBand = path(shape).apply { op(band, Path.Op.INTERSECT) }
        if (inBand.isEmpty) return null
        return RectF().also { inBand.computeBounds(it, true) }.right.toDouble()
    }

    /** The left, top, right and bottom of [shape]'s ink, in units. */
    fun bounds(shape: Shape): UnitBox {
        val r = RectF().also { path(shape).computeBounds(it, true) }
        return UnitBox(r.left.toDouble(), r.top.toDouble(), r.right.toDouble(), r.bottom.toDouble())
    }

    private fun path(shape: Shape): Path = PathParser.createPathFromPathData(shape.d).apply {
        fillType = if (shape.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
    }

    private fun union(paths: List<Path>): Path {
        val all = Path()
        paths.forEach { all.op(it, Path.Op.UNION) }
        return all
    }

    /** [path]'s area grown by [by] units all round, with round corners. */
    private fun grown(path: Path, by: Float): Path {
        val big = Path(path).apply { transform(Matrix().apply { setScale(FINE, FINE) }) }
        val pen = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 2 * by * FINE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val rim = Path()
        pen.getFillPath(big, rim)
        rim.transform(Matrix().apply { setScale(1 / FINE, 1 / FINE) })
        return Path(path).apply { op(rim, Path.Op.UNION) }
    }

    /** [path] as path data: straight lines along every contour, each contour closed. */
    private fun svg(path: Path): String {
        val points = path.approximate(ERROR)
        val out = StringBuilder()
        var last = Float.NaN
        var i = 0
        while (i + 2 < points.size) {
            val fraction = points[i]
            val start = i == 0 || fraction == last
            if (start && i > 0) out.append('Z')
            out.append(if (start) 'M' else 'L')
            out.append(num(points[i + 1])).append(',').append(num(points[i + 2]))
            last = fraction
            i += 3
        }
        if (out.isNotEmpty()) out.append('Z')
        return out.toString()
    }

    private fun num(v: Float): String {
        val r = Math.round(v * 1000) / 1000.0
        return if (r == Math.floor(r)) r.toLong().toString() else r.toString()
    }
}

package com.alex.karoo.doppio.app.debug.fieldapp

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.iconDrop
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.GuideKind
import com.alex.karoo.doppio.app.field.GuideSet
import com.alex.karoo.doppio.app.field.Guides
import com.alex.karoo.doppio.app.field.Ink
import com.alex.karoo.doppio.app.field.InkMeasure

/**
 * Draws a field's [Guides] over its picture: where each element's ink or box ends, the cell's
 * margins and its header band, one colour per [GuideKind]. Text is measured with the faces and
 * the paint flags the painter draws with, so a box ends where the ink ends. Main thread only.
 */
class GuideArt(fonts: FontBook) : InkMeasure {
    private val faces = Face.entries.associateWith { face ->
        Paint().apply {
            isAntiAlias = true
            isSubpixelText = true
            isLinearText = true
            hinting = Paint.HINTING_OFF
            typeface = fonts.typeface(face)
        }
    }
    private val path = Path()
    private val bounds = RectF()
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun line(op: DrawOp.Line): Ink? {
        val paint = faces.getValue(op.face).apply { textSize = op.size.toFloat() }
        return ink(paint, op.text, op.x, op.baseline, 1.0)?.let { box ->
            val grow = op.outline / 2
            Ink(box.l - grow, box.t - grow, box.r + grow, box.b + grow)
        }
    }

    override fun glyph(op: DrawOp.Glyph): Ink? {
        // The glyph's own face: a second value in Narrow draws in the name's face.
        val paint = faces.getValue(op.face).apply { textSize = op.size.toFloat() }
        val ink = ink(paint, op.ch.toString(), op.x, op.baseline, op.scaleY)
        // A bold glyph's outline is drawn round it, inside its squeeze.
        return if (op.stroke > 0.0) ink?.stroked(op.stroke, op.scaleY) else ink
    }

    private fun ink(paint: Paint, text: String, x: Double, y: Double, scaleY: Double): Ink? {
        path.rewind()
        paint.getTextPath(text, 0, text.length, 0f, 0f, path)
        if (path.isEmpty) return null
        path.computeBounds(bounds, true)
        val top = y + bounds.top * scaleY
        return Ink(x + bounds.left, top, x + bounds.right, y + bounds.bottom * scaleY)
    }

    /** The guides of [plan], planned in the cell [cellKey]. */
    fun of(plan: FieldPlan, cellKey: String): GuideSet =
        Guides.of(plan, CellTableGen.byKey(cellKey), this)

    /**
     * The icon guides of [plan] in the cell [cellKey]: aligned, not, and where they belong; in
     * [baseline], only each icon's centre, on the name's or as far under it as [drop] says.
     */
    fun icons(
        plan: FieldPlan,
        cellKey: String,
        baseline: Boolean = false,
        fixedSecond: GuideKind? = null,
    ): GuideSet = Guides.alignment(
        plan, CellTableGen.byKey(cellKey), ProbeIcons.ink::shapeOf, this, baseline, fixedSecond,
        drop(cellKey, baseline),
    )

    /**
     * Draws [set] over a picture shown at [zoom], its cell's top-left corner at ([dx], [dy])
     * picture px. Lines are one picture pixel per zoom step wide, on the pixel grid.
     */
    fun draw(
        canvas: Canvas,
        set: GuideSet,
        w: Int,
        h: Int,
        zoom: Int,
        dx: Float = 0f,
        dy: Float = 0f,
    ) {
        val z = zoom.toFloat()
        val half = z / 2
        stroke.strokeWidth = z
        set.lines.forEach { line ->
            style(line.kind, z, line.dashed)
            val at = Math.round(line.at * z) + half
            if (line.across) {
                canvas.drawLine(dx, dy + at, dx + w * z, dy + at, stroke)
            } else {
                canvas.drawLine(dx + at, dy, dx + at, dy + h * z, stroke)
            }
        }
        set.boxes.forEach { box ->
            style(box.kind, z)
            val l = dx + Math.round(box.l * z) + half
            val t = dy + Math.round(box.t * z) + half
            val r = dx + Math.round(box.r * z) - half
            val b = dy + Math.round(box.b * z) - half
            canvas.drawRect(l, t, maxOf(l, r), maxOf(t, b), stroke)
        }
    }

    private fun style(kind: GuideKind, z: Float, dashed: Boolean = false) {
        stroke.color = COLOURS.getValue(kind)
        stroke.pathEffect = when {
            dashed -> DashPathEffect(floatArrayOf(3 * z, 2 * z), 0f)
            else -> kindDash(kind, z)
        }
    }

    private fun kindDash(kind: GuideKind, z: Float): DashPathEffect? =
        when (kind) {
            GuideKind.MARGIN, GuideKind.EDGE -> DashPathEffect(floatArrayOf(4 * z, 3 * z), 0f)
            GuideKind.BAND -> DashPathEffect(floatArrayOf(9 * z, 4 * z), 0f)
            GuideKind.ICON_MOVED -> DashPathEffect(floatArrayOf(5 * z, 3 * z), 0f)
            GuideKind.MAIN_SHAPE -> DashPathEffect(floatArrayOf(z, 2 * z), 0f)
            else -> null
        }

    companion object {
        /** How far under the name's centre the icons of the cell [key] belong; 0 in Header. */
        fun drop(key: String, baseline: Boolean): Double {
            val cell = CellTableGen.byKey(key) ?: return 0.0
            val layout = if (baseline) Layout.BASELINE else Layout.HEADER
            return SecondaryRules.CURRENT.iconDrop(cell, layout)
        }

        /**
         * One colour per kind, chosen to read on white, black and the zone colours. A debug
         * overlay: no rider ever sees these.
         */
        val COLOURS: Map<GuideKind, Int> = mapOf(
            GuideKind.EDGE to 0xFFE5484D.toInt(),
            GuideKind.MARGIN to 0xFF00A2C7.toInt(),
            GuideKind.BAND to 0xFFFFB224.toInt(),
            GuideKind.ICON to 0xFFD6409F.toInt(),
            GuideKind.NAME to 0xFF6E56CF.toInt(),
            GuideKind.MAIN to 0xFFF76808.toInt(),
            GuideKind.SECOND to 0xFF3E63DD.toInt(),
            GuideKind.SHAPE to 0xFF30A46C.toInt(),
            GuideKind.MAIN_SHAPE to 0xFF30A46C.toInt(),
            GuideKind.MAIN_CENTRE to 0xFF30A46C.toInt(),
            GuideKind.MAIN_OFF to 0xFFE5484D.toInt(),
            GuideKind.ICON_KEPT to 0xFF30A46C.toInt(),
            GuideKind.ICON_CLOSE to 0xFFF5B400.toInt(),
            GuideKind.ICON_HOME to 0xFF6B6B6B.toInt(),
            GuideKind.ICON_MOVED to 0xFFE5484D.toInt(),
            GuideKind.ICON_UNJUDGED to 0xFF8E4EC6.toInt(),
            // The legend's two line styles, in a grey that reads on both themes.
            GuideKind.CENTRE_LINE to 0xFF9A9A9A.toInt(),
            GuideKind.ICON_EDGES to 0xFF9A9A9A.toInt(),
            GuideKind.ALIGNED to 0xFF30A46C.toInt(),
            GuideKind.NOT_ALIGNED to 0xFFE5484D.toInt(),
            // Where a red icon belongs: a light grey that shows on white, black and the zones.
            GuideKind.IDEAL to 0xFF8C8C8C.toInt(),
        )

        /** Whether [kind] is drawn dashed: the legend draws it the same way. */
        fun dashed(kind: GuideKind) = kind == GuideKind.MARGIN || kind == GuideKind.EDGE ||
            kind == GuideKind.BAND || kind == GuideKind.ICON_MOVED ||
            kind == GuideKind.MAIN_SHAPE || kind == GuideKind.ICON_EDGES
    }
}

package com.alex.karoo.doppio.app.field.paint

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.field.textPaint
import kotlin.math.roundToInt

/**
 * Paints a plan: one loop over its ops, in list order, each op as the conventions of `DrawOp`
 * say. [draw] draws no background and no card, and never measures or aligns. Not thread-safe: one
 * painter per holder. [FontBook] and [IconPaths] are shared.
 *
 * Every text is painted with the paint it was measured with (`textPaint`): anti-aliased,
 * sub-pixel, linear, no hinting. A [DrawOp.Line] is drawn whole, on its face's chain typeface,
 * so a name keeps the kerning Android gives it. A glyph's stroke is not measured: the engine
 * grows its ink by the stroke's width.
 */
class FieldPainter(fonts: FontBook, icons: IconPaths) {
    private val texts: Map<Face, Paint> =
        Face.entries.associateWith { textPaint(fonts.typeface(it)) }

    private val shapes = Paint(Paint.ANTI_ALIAS_FLAG)
    private val marks = IconMark(icons)
    private val path = Path()
    private val rect = RectF()

    /**
     * Paints the cards of [plan] and then what is over them, each colour role resolved through
     * [palette]. A card is cut at its edges: the foot of a '/' would reach the one below.
     */
    fun draw(canvas: Canvas, plan: FieldPlan, palette: FieldPalette) {
        for (card in plan.cards) {
            val save = if (card.alpha < 1) layer(canvas, card) else canvas.save()
            canvas.translate(card.x.toFloat(), card.y.toFloat())
            canvas.scale(card.scale.f, card.scale.f)
            canvas.clipRect(0f, 0f, card.plan.w.toFloat(), card.plan.h.toFloat())
            draw(canvas, card.plan, palette)
            canvas.restoreToCount(save)
        }
        drawOps(canvas, plan.ops) { palette.argb(it) }
    }

    /**
     * The ground of [palette] behind the whole of [plan], where it has one (KE-230): inside the
     * line the Karoo draws round the cell, whose corners it has.
     */
    fun ground(canvas: Canvas, plan: FieldPlan, palette: FieldPalette) {
        val fill = palette.ground ?: return
        rect.set(CELL_LINE, CELL_LINE, plan.w - CELL_LINE, plan.h - CELL_LINE)
        val radius = FieldTokensGen.page.cornerRadius - CELL_LINE
        canvas.drawRoundRect(rect, radius, radius, fill(fill.argb))
    }

    private fun FieldPalette.argb(role: ColourRole): Int = fill(role).argb

    private val Fill.argb: Int
        get() = when (this) {
            is Fill.Solid -> argb
        }

    /** A layer for a faint [card]: what is drawn in it is laid down as one, at the card's alpha. */
    private fun layer(canvas: Canvas, card: PlacedCard): Int {
        val x = card.x.toFloat()
        val y = card.y.toFloat()
        rect.set(x, y, x + (card.plan.w * card.scale).f, y + (card.plan.h * card.scale).f)
        return canvas.saveLayerAlpha(rect, (card.alpha * 255).roundToInt())
    }

    /** Paints [ops], each colour role resolved through [argb]: for a caller with no palette. */
    fun drawOps(canvas: Canvas, ops: List<DrawOp>, argb: (ColourRole) -> Int) {
        for (op in ops) {
            when (op) {
                is DrawOp.Glyph -> glyph(canvas, op, argb(op.role))
                is DrawOp.Line -> line(canvas, op, argb(op.role))
                is DrawOp.Box -> box(canvas, op, argb(op.role))
                is DrawOp.Poly -> poly(canvas, op, argb(op.role))
                is DrawOp.Icon -> {
                    rect.set(op.x.f, op.y.f, (op.x + op.box).f, (op.y + op.box).f)
                    marks.draw(canvas, op.id, rect, argb(op.role))
                }
                is DrawOp.Arc -> arc(canvas, op, argb(op.role))
                is DrawOp.Stroke -> stroke(canvas, op, argb(op.role))
            }
        }
    }

    /**
     * One character of a value in its face, left-aligned at its own origin.
     * [DrawOp.Glyph.scaleY] squeezes it about that origin, its stroke too. A lifted glyph's
     * origin is already in the op. Its [DrawOp.Glyph.stroke] makes it heavier.
     */
    private fun glyph(canvas: Canvas, op: DrawOp.Glyph, argb: Int) {
        val paint = text(op.face, op.size, argb, op.stroke)
        val ch = op.ch.toString()
        if (op.scaleY == 1.0) {
            canvas.drawText(ch, op.x.f, op.baseline.f, paint)
            return
        }
        val save = canvas.save()
        canvas.translate(op.x.f, op.baseline.f)
        canvas.scale(1f, op.scaleY.f)
        canvas.drawText(ch, 0f, 0f, paint)
        canvas.restoreToCount(save)
    }

    /**
     * A text in a label face, turned by [DrawOp.Line.turnDeg] about its origin. An outline strokes
     * the same text again, with round joins.
     */
    private fun line(canvas: Canvas, op: DrawOp.Line, argb: Int) {
        val save = canvas.save()
        if (op.turnDeg != 0.0) canvas.rotate(op.turnDeg.f, op.x.f, op.baseline.f)
        val paint = text(op.face, op.size, argb, 0.0)
        canvas.drawText(op.text, op.x.f, op.baseline.f, paint)
        if (op.outline > 0.0) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = op.outline.f
            paint.strokeJoin = Paint.Join.ROUND
            canvas.drawText(op.text, op.x.f, op.baseline.f, paint)
        }
        canvas.restoreToCount(save)
    }

    /**
     * The paint of a text of [face] at [size] in [argb]; a [stroke] above 0 px draws its outline
     * too, that wide with round joins, so the glyphs grow heavier on their own advances. Glyphs
     * and lines share the paint of a face, and a line leaves it stroked: style, width and join
     * are set on every call.
     */
    private fun text(face: Face, size: Double, argb: Int, stroke: Double): Paint =
        texts.getValue(face).apply {
            style = if (stroke > 0.0) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
            strokeWidth = stroke.f
            strokeJoin = Paint.Join.ROUND
            color = argb
            textSize = size.f
        }

    /**
     * A filled rectangle with round corners, its colour's alpha times the op's. [DrawOp.Box.upTo]
     * cuts it on the right, at a whole px, where a clip is as sharp as an edge. The other three
     * sides are cut a px outside the box, so their soft edges stay.
     */
    private fun box(canvas: Canvas, op: DrawOp.Box, argb: Int) {
        val paint = fill(argb, op.alpha)
        val save = canvas.save()
        op.upTo?.let { canvas.clipRect((op.l - 1).f, (op.t - 1).f, it.f, (op.b + 1).f) }
        rect.set(op.l.f, op.t.f, op.r.f, op.b.f)
        if (op.radius > 0.0) {
            canvas.drawRoundRect(rect, op.radius.f, op.radius.f, paint)
        } else {
            canvas.drawRect(rect, paint)
        }
        canvas.restoreToCount(save)
    }

    /** A closed polygon, filled non-zero. */
    private fun poly(canvas: Canvas, op: DrawOp.Poly, argb: Int) {
        polyline(op.pts)
        path.close()
        path.fillType = Path.FillType.WINDING
        canvas.drawPath(path, fill(argb))
    }

    /** An arc stroked with round ends, about its centre, angles clockwise from 3 o'clock. */
    private fun arc(canvas: Canvas, op: DrawOp.Arc, argb: Int) {
        val paint = stroke(argb, op.width, round = true)
        rect.set((op.cx - op.r).f, (op.cy - op.r).f, (op.cx + op.r).f, (op.cy + op.r).f)
        canvas.drawArc(rect, op.startDeg.f, op.sweepDeg.f, false, paint)
    }

    /** A stroked line through the points: round ends and joins, or flat ends and miter joins. */
    private fun stroke(canvas: Canvas, op: DrawOp.Stroke, argb: Int) {
        polyline(op.pts)
        canvas.drawPath(path, stroke(argb, op.width, op.round))
    }

    /** [path] reset to the open line through [pts], a flat list `[x0, y0, x1, y1, …]`. */
    private fun polyline(pts: List<Double>) {
        path.rewind()
        for (i in 0 until pts.size / 2) {
            val x = pts[2 * i].f
            val y = pts[2 * i + 1].f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
    }

    private fun fill(argb: Int, alpha: Double = 1.0): Paint = shapes.apply {
        reset()
        isAntiAlias = true
        style = Paint.Style.FILL
        color = if (alpha.isNaN() || alpha >= 1.0) argb else withAlpha(argb, alpha)
    }

    private fun stroke(argb: Int, width: Double, round: Boolean): Paint = shapes.apply {
        reset()
        isAntiAlias = true
        style = Paint.Style.STROKE
        color = argb
        strokeWidth = width.f
        strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        strokeJoin = if (round) Paint.Join.ROUND else Paint.Join.MITER
        strokeMiter = CANVAS_MITER_LIMIT
    }

    private companion object {
        /** The miter limit of the web canvas the retired field mock drew on; Android's own is 4. */
        const val CANVAS_MITER_LIMIT = 10f

        /** The line the Karoo draws round a cell, along the edge of its view, in px. */
        const val CELL_LINE = 1f

        val Double.f: Float get() = toFloat()

        /** [argb] with its alpha times [alpha]. */
        fun withAlpha(argb: Int, alpha: Double): Int =
            (argb and RGB) or ((Color.alpha(argb) * alpha.coerceIn(0.0, 1.0)).roundToInt() shl 24)

        const val RGB = 0x00FFFFFF
    }
}

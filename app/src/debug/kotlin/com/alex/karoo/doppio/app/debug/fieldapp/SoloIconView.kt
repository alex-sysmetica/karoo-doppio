package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.PartGap
import com.alex.karoo.doppio.app.field.paint.IconMark
import kotlin.math.ceil

/**
 * DEBUG ONLY, a proof of concept ([HeaderLegend]): one icon alone in its legend look, its own
 * variant ([HeaderLegend.variants], the last), large with its box, the room and the column line,
 * then at the Karoo's sizes (36, 33 and 29 px) 1:1 on the cell's ground. Many stand in a row on
 * the Icons page so a family of icons can be compared side by side.
 *
 * [marks] must hold the legend icons ([ProbeIcons.paths]). Main thread only, as [marks].
 */
@SuppressLint("ViewConstructor")
class SoloIconView(context: Context, private val marks: IconMark) : View(context) {
    var colours: SheetColours = SheetColours.LIGHT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /**
     * The guides the top bar has on ([SheetLayer]): the box ([SheetLayer.BOX]), the room
     * ([SheetLayer.ROOM]), and the family line and the groups' edges ([SheetLayer.MARK_EDGES]).
     */
    var layers: SheetLayers = SheetLayers.of(SheetLayer.entries)
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** The dark theme's small copies: white on black. */
    var dark: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** The Icons page's Size ([IconSize.poc]): the large drawing [UNIT] times it px a unit. */
    var scale: Int = 1
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            invalidate()
        }

    private var today: IconId? = null
    private var variant: HeaderLegend.Variant? = null
    private var label: String = ""
    private val density = resources.displayMetrics.density
    private val box = RectF()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ground = Paint().apply { style = Paint.Style.FILL }
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = LABEL_DP * density
        typeface = Typeface.MONOSPACE
    }
    private val dash = DashPathEffect(floatArrayOf(3 * density, 2 * density), 0f)
    private val dots = DashPathEffect(floatArrayOf(1.5f * density, 2.5f * density), 0f)

    /** Shows [icon] alone in its legend look, in [shown] or its own, [name] above it. */
    fun bind(icon: IconId, name: String, shown: HeaderLegend.Variant? = null) {
        today = icon
        variant = shown
        label = name
        requestLayout()
        invalidate()
    }

    private fun legend(): IconId? =
        today?.let { HeaderLegend.legend(it, variant ?: HeaderLegend.variants(it).last()) }

    private fun unit(): Float = UNIT * scale

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val unit = unit()
        val legend = legend()
        val bigWide = (legend?.let { HeaderLegend.wide(it) } ?: WIDE).toFloat() * unit
        val smallWide = PartGap.SIZES.sumOf { smallWide(it) + 2 * MARGIN_PX + PAIR_PX.toInt() }
        val wide = maxOf(bigWide, smallWide.toFloat(), words.measureText(label))
        val tall = label() + (ROOM_TOP + UNITS + ROOM_BOTTOM) * unit + gap() +
            PartGap.SIZES.max() + 2 * MARGIN_PX
        setMeasuredDimension(
            resolveSize(ceil(wide + paddingLeft + paddingRight).toInt(), widthMeasureSpec),
            resolveSize(ceil(tall + paddingTop + paddingBottom).toInt(), heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        val legend = legend() ?: return
        val unit = unit()
        val left = paddingLeft.toFloat()
        var y = paddingTop.toFloat()
        val ready = HeaderLegend.isBuilt(legend)
        words.color = colours.muted
        canvas.drawText(if (ready) label else "$label · building", left, y - words.ascent(), words)
        y += label() + ROOM_TOP * unit
        if (!ready) return
        // Large: the 38-unit box, the legend's room dashed, the column line in green.
        val side = UNITS * unit
        box.set(left, y, left + side, y + side)
        marks.draw(canvas, legend, box, colours.fg)
        pen.pathEffect = null
        pen.strokeWidth = density
        if (SheetLayer.BOX in layers) {
            pen.color = colours.box
            canvas.drawRect(box, pen)
        }
        pen.pathEffect = dash
        if (SheetLayer.ROOM in layers) {
            pen.color = colours.room
            val room = left + HeaderLegend.wide(legend).toFloat() * unit
            canvas.drawRect(left + side, y, room, y + side, pen)
        }
        if (SheetLayer.MARK_EDGES in layers) {
            val top = y - ROOM_TOP * unit
            val bottom = y + side + ROOM_BOTTOM * unit
            // Grey: the nearest and the farthest a lap group's edge stands, across families.
            HeaderLegend.groupEdges()?.let { (near, far) ->
                pen.pathEffect = null
                pen.color = colours.muted
                listOf(near, far).forEach {
                    val x = left + it.toFloat() * unit
                    canvas.drawLine(x, top, x, bottom, pen)
                }
            }
            // Green dots: the family line, where the family's arrows and bars stand centred.
            HeaderLegend.familyLine(legend)?.let {
                pen.pathEffect = dots
                pen.color = colours.ok
                pen.strokeWidth = 1.5f * density
                val x = left + it.toFloat() * unit
                canvas.drawLine(x, top, x, bottom, pen)
                pen.strokeWidth = density
            }
        }
        y += side + ROOM_BOTTOM * unit + gap()
        // Small: 1:1 at each Karoo size, on the cell's ground, at whole pixels.
        val theme = if (dark) FieldTokensGen.colors.dark else FieldTokensGen.colors.light
        ground.color = Color.parseColor(theme.cell)
        var x = kotlin.math.floor(left)
        val row = kotlin.math.floor(y)
        for (size in PartGap.SIZES) {
            val wide = smallWide(size)
            canvas.drawRect(x, row, x + wide + 2 * MARGIN_PX, row + size + 2 * MARGIN_PX, ground)
            box.set(x + MARGIN_PX, row + MARGIN_PX, x + MARGIN_PX + size, row + MARGIN_PX + size)
            marks.draw(canvas, legend, box, Color.parseColor(theme.text))
            x += wide + 2 * MARGIN_PX + PAIR_PX
        }
    }

    private fun smallWide(size: Int): Int {
        val wide = legend()?.let { HeaderLegend.wide(it) } ?: WIDE
        return ceil(size * wide / UNITS).toInt()
    }

    private fun label(): Float = (LABEL_DP + LABEL_GAP_DP) * density

    private fun gap(): Float = GAP_DP * density

    private companion object {
        const val UNITS = 38f
        const val WIDE = HeaderLegend.WIDE

        /** px a unit in the large drawing at Size Medium. */
        const val UNIT = 3f

        /** Units of room drawn round the large box: a mark may reach 2 above, 1 elsewhere. */
        const val ROOM_TOP = 2f
        const val ROOM_BOTTOM = 1f

        const val GAP_DP = 8f
        const val LABEL_DP = 11f
        const val LABEL_GAP_DP = 6f

        /** px round a small copy, and after one. */
        const val MARGIN_PX = 4
        const val PAIR_PX = 6f
    }
}

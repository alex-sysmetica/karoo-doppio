package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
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
import kotlin.math.floor

/**
 * DEBUG ONLY, a proof of concept ([HeaderLegend]): one icon as it is today and with its
 * modifiers in a legend column, in each of its variants ([HeaderLegend.variants]), side by side.
 *
 * - Large: each in its box, the 38-unit square in the box colour; a legend's extra width dashed
 *   in the room colour, and the column's centre line in green.
 * - Small: each at the Karoo's sizes (36, 33 and 29 px) on the theme's cell ground, 1:1 on
 *   whole pixels: on the tablet, whose density is the Karoo's, the Karoo's own pixels.
 *
 * [marks] must hold the legend icons ([ProbeIcons.paths]). Main thread only, as [marks].
 */
@SuppressLint("ViewConstructor")
class LegendPocView(context: Context, private val marks: IconMark) : View(context) {
    var colours: SheetColours = SheetColours.LIGHT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /**
     * The Icons page's Size ([IconSize.poc]): the large drawings up to [MAX_UNIT] times it px a
     * unit, the Karoo-size copies drawn 1:1 and shown times it, whole pixels kept.
     */
    var scale: Int = 1
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            invalidate()
        }

    /** The dark theme's small copies: white on black. */
    var dark: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private var today: IconId? = null
    private val density = resources.displayMetrics.density
    private val box = RectF()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ground = Paint().apply { style = Paint.Style.FILL }
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = LABEL_DP * density
        typeface = Typeface.MONOSPACE
    }
    private val sharp = Paint().apply { isFilterBitmap = false }
    private val dash = DashPathEffect(floatArrayOf(3 * density, 2 * density), 0f)

    /** Shows [icon], an icon of [HeaderLegend.IDS], today and in each variant. */
    fun bind(icon: IconId) {
        today = icon
        fixed = null
        invalidate()
    }

    /** Shows [icon] today beside [shown], each a label and an icon, in place of its variants. */
    fun bindFixed(icon: IconId, shown: List<kotlin.Pair<String, IconId>>) {
        today = icon
        fixed = shown
        invalidate()
    }

    private var fixed: List<kotlin.Pair<String, IconId>>? = null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wide = MeasureSpec.getSize(widthMeasureSpec)
        val unit = unit(wide)
        val tall = label() + (ROOM_TOP + UNITS + ROOM_BOTTOM) * unit + gap() +
            label() + smallTall() * scale + paddingTop + paddingBottom
        setMeasuredDimension(wide, resolveSize(ceil(tall).toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val icon = today ?: return
        val unit = unit(width)
        val left = paddingLeft.toFloat()
        var y = paddingTop.toFloat()

        // Large: today, then each variant, each with its box.
        var x = left
        text(canvas, "Today", x, y)
        val top = y + label() + ROOM_TOP * unit
        large(canvas, icon, x, top, unit, legend = false)
        x += UNITS * unit + gap()
        // A legend icon is built off the main thread; until then its place says so.
        val variants = HeaderLegend.variants(icon)
        val shown = fixed
        val columns = shown
            ?: variants.map { HeaderLegend.label(icon, it) to HeaderLegend.legend(icon, it) }
        val ready = shown != null || columns.all { HeaderLegend.isBuilt(it.second) }
        for ((name, legend) in columns) {
            text(canvas, if (ready) name else "$name · building", x, y)
            if (ready) large(canvas, legend, x, top, unit, legend = true)
            x += HeaderLegend.wide(legend).toFloat() * unit + gap()
        }
        y = top + (UNITS + ROOM_BOTTOM) * unit + gap()

        // Small: at each Karoo size, today then each variant, on the cell's ground.
        val names = columns.joinToString(", ") { it.first.take(1) }
        text(canvas, PartGap.SIZES.joinToString(" · ", postfix = " px: today, $names"), left, y)
        y += label()
        val row = floor(y)
        if (scale == 1) {
            smalls(canvas, icon, columns.map { it.second }, ready, floor(left), row)
            return
        }
        // Drawn 1:1, then shown [scale] times bigger without smoothing: the Karoo's own pixels.
        val wide = ceil((width - paddingRight - left) / scale).toInt().coerceAtLeast(1)
        val tall = ceil(smallTall()).toInt()
        val sheet = Bitmap.createBitmap(wide, tall, Bitmap.Config.ARGB_8888)
        smalls(Canvas(sheet), icon, columns.map { it.second }, ready, 0f, 0f)
        canvas.save()
        canvas.translate(floor(left), row)
        canvas.scale(scale.toFloat(), scale.toFloat())
        canvas.drawBitmap(sheet, 0f, 0f, sharp)
        canvas.restore()
        sheet.recycle()
    }

    /** At each Karoo size, [icon] today then each of [legends], from ([x0], [row]). */
    private fun smalls(
        canvas: Canvas,
        icon: IconId,
        legends: List<IconId>,
        ready: Boolean,
        x0: Float,
        row: Float,
    ) {
        var x = x0
        for (size in PartGap.SIZES) {
            x = small(canvas, icon, x, row, size, size) + PAIR_PX
            if (!ready) continue
            for (legend in legends) {
                x = small(canvas, legend, x, row, size, legendWide(size, legend)) + PAIR_PX
            }
            x += GROUP_PX
        }
    }

    /** [id] in a 38-unit square at ([x], [y]), [unit] px a unit, with its guides. */
    private fun large(
        canvas: Canvas,
        id: IconId,
        x: Float,
        y: Float,
        unit: Float,
        legend: Boolean,
    ) {
        val side = UNITS * unit
        box.set(x, y, x + side, y + side)
        marks.draw(canvas, id, box, colours.fg)
        pen.pathEffect = null
        pen.strokeWidth = density
        pen.color = colours.box
        canvas.drawRect(box, pen)
        if (!legend) return
        pen.pathEffect = dash
        pen.color = colours.room
        canvas.drawRect(x + side, y, x + HeaderLegend.wide(id).toFloat() * unit, y + side, pen)
        pen.color = colours.ok
        val line = x + HeaderLegend.column(id).toFloat() * unit
        canvas.drawLine(line, y - ROOM_TOP * unit, line, y + side + ROOM_BOTTOM * unit, pen)
    }

    /**
     * [id] at [size] px on the cell's ground, [wide] px of box across, [MARGIN_PX] round it, at
     * whole pixels. Gives the x after it.
     */
    private fun small(canvas: Canvas, id: IconId, x: Float, y: Float, size: Int, wide: Int): Float {
        val theme = if (dark) FieldTokensGen.colors.dark else FieldTokensGen.colors.light
        ground.color = Color.parseColor(theme.cell)
        canvas.drawRect(x, y, x + wide + 2 * MARGIN_PX, y + size + 2 * MARGIN_PX, ground)
        box.set(x + MARGIN_PX, y + MARGIN_PX, x + MARGIN_PX + size, y + MARGIN_PX + size)
        marks.draw(canvas, id, box, Color.parseColor(theme.text))
        return x + wide + 2 * MARGIN_PX
    }

    private fun text(canvas: Canvas, value: String, x: Float, y: Float) {
        words.color = colours.muted
        canvas.drawText(value, x, y - words.ascent(), words)
    }

    /**
     * px a unit in the large drawings, so all of them fit [wide]: whole or half px, 2 to
     * [MAX_UNIT] times [scale].
     */
    private fun unit(wide: Int): Float {
        val legends = HeaderLegend.Variant.entries.size
        val room = wide - paddingLeft - paddingRight - legends * gap()
        val fits = room / (UNITS + legends * WIDE)
        return (floor(fits * 2) / 2).coerceIn(MIN_UNIT, MAX_UNIT * scale)
    }

    private fun label(): Float = (LABEL_DP + LABEL_GAP_DP) * density

    private fun gap(): Float = GAP_DP * density

    private fun smallTall(): Float = (PartGap.SIZES.max() + 2 * MARGIN_PX).toFloat()

    private companion object {
        const val UNITS = 38f
        val WIDE = HeaderLegend.WIDE.toFloat()

        /** Units of room drawn round the large boxes: a mark may reach 2 above, 1 elsewhere. */
        const val ROOM_TOP = 2f
        const val ROOM_BOTTOM = 1f

        const val MIN_UNIT = 2f
        const val MAX_UNIT = 5f
        const val GAP_DP = 12f
        const val LABEL_DP = 11f
        const val LABEL_GAP_DP = 6f

        /** px round a small copy, for what reaches past its box; after a copy; between sizes. */
        const val MARGIN_PX = 4
        const val PAIR_PX = 6f
        const val GROUP_PX = 18f

        /** [legend]'s box at [size] px: the 38-unit square widened to [HeaderLegend.wide]. */
        fun legendWide(size: Int, legend: IconId): Int =
            ceil(size * HeaderLegend.wide(legend) / UNITS).toInt()
    }
}

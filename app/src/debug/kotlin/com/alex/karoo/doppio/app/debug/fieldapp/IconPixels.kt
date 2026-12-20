package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.paint.IconMark
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The Icons page's icons at the Karoo's own sizes, a pixel at a time, as a field gets them: drawn
 * by [IconMark] into a bitmap, on the theme's cell ground in its text colour, black on white or
 * white on black.
 *
 * Each picture holds the 38-unit box at ([MARGIN], [MARGIN]) and as much round it, so a mark past
 * the box shows; a Header drawing's picture is as wide as its legend needs ([widthOf], in units).
 * It is rasterised at a whole-pixel offset: a field may place an icon at a fractional one, which
 * can shift its pixels by one. Each picture is made once and kept; main thread only, as [marks].
 */
class IconRasters(private val marks: IconMark, private val widthOf: (IconId) -> Double?) {
    private val made = HashMap<Key, Bitmap>()
    private val box = RectF()

    /** The px across the picture of [id] at [size] px, made or not. */
    fun wide(id: IconId, size: Int): Int =
        ceil(size * (widthOf(id) ?: BOX) / BOX).toInt() + 2 * MARGIN

    /** [id] at [size] px in the [dark] or light theme. */
    fun of(id: IconId, size: Int, dark: Boolean): Bitmap = made.getOrPut(Key(id, size, dark)) {
        val bitmap = Bitmap.createBitmap(wide(id, size), tall(size), Bitmap.Config.ARGB_8888)
        bitmap.density = Bitmap.DENSITY_NONE
        val theme = if (dark) FieldTokensGen.colors.dark else FieldTokensGen.colors.light
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor(theme.cell))
        val at = MARGIN.toFloat()
        box.set(at, at, at + size, at + size)
        marks.draw(canvas, id, box, Color.parseColor(theme.text))
        bitmap
    }

    private data class Key(val id: IconId, val size: Int, val dark: Boolean)

    companion object {
        /** The Karoo's icon boxes, in px, largest first. */
        val SIZES: List<Int> = listOf(36, 33, 29)

        /** The px round the box in each picture: Baseline's bar ends 4.5 px above a 36 px one. */
        const val MARGIN = 6

        private const val BOX = 38.0

        /** The px down a picture at [size] px. */
        fun tall(size: Int): Int = size + 2 * MARGIN
    }
}

/**
 * One value icon at the Karoo's own sizes ([sizes], 36, 33 and 29 px by default), side by side
 * and centred, each picture of [rasters] shown 1:1 on whole pixels: on the tablet, whose density
 * is the Karoo's, these are the Karoo's own pixels. The pictures are fetched on the first draw,
 * and again on the first draw after a change of theme ([dark]): a copy never drawn, as one
 * switched off, makes none.
 */
@SuppressLint("ViewConstructor")
class SmallCopiesView(
    context: Context,
    private val rasters: IconRasters,
    private val sizes: List<Int> = IconRasters.SIZES,
) : View(context) {
    /** The dark theme's pictures: white on black. */
    var dark: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            drop()
        }

    private var id: IconId? = null
    private var pictures: List<Bitmap>? = null
    private val gap = (GAP_DP * resources.displayMetrics.density).roundToInt()
    private val target = Rect()
    private val paint = Paint().apply { isFilterBitmap = false }

    /** Shows [id]. */
    fun bind(id: IconId) {
        this.id = id
        drop()
        requestLayout()
    }

    /** Lets the pictures go, to be fetched on the next draw. */
    private fun drop() {
        pictures = null
        invalidate()
    }

    /** The pictures of the icon shown, fetched once per icon and theme; none before a bind. */
    private fun pictures(): List<Bitmap> {
        pictures?.let { return it }
        val id = id ?: return emptyList()
        return sizes.map { rasters.of(id, it, dark) }.also { pictures = it }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wide = natural() + paddingLeft + paddingRight
        val tall = tallest() + paddingTop + paddingBottom
        setMeasuredDimension(
            resolveSize(wide, widthMeasureSpec),
            resolveSize(tall, heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        val inner = width - paddingLeft - paddingRight
        var x = paddingLeft + max(0, (inner - natural()) / 2)
        val tallest = tallest()
        for (picture in pictures()) {
            val y = paddingTop + (tallest - picture.height) / 2
            target.set(x, y, x + picture.width, y + picture.height)
            canvas.drawBitmap(picture, null, target, paint)
            x += picture.width + gap
        }
    }

    /** The row's width: the pictures and the gaps between them. */
    private fun natural(): Int {
        val id = id ?: return 0
        return sizes.sumOf { rasters.wide(id, it) } + gap * (sizes.size - 1).coerceAtLeast(0)
    }

    private fun tallest(): Int = sizes.maxOfOrNull { IconRasters.tall(it) } ?: 0

    private companion object {
        /** Between two copies. */
        const val GAP_DP = 12f
    }
}

/**
 * One value icon at the Karoo's own sizes ([sizes]), each picture of [rasters] enlarged [zoom]
 * times, every Karoo pixel a square of tablet pixels, never filtered (nearest neighbour). The
 * pictures stand in one centred row: where they do not fit at [zoom], they all take the largest
 * whole zoom at which they do. Only at zoom 1 do they wrap onto a new row.
 *
 * The pictures are rasterised at a whole-pixel offset, as [IconRasters] says: a field may place
 * an icon at a fractional one. They are fetched on the first draw, and again on the first draw
 * after a change of theme ([dark]): a view never drawn, as one switched off, makes none. [zoom]
 * only lays out and draws again.
 */
@SuppressLint("ViewConstructor")
class PixelView(
    context: Context,
    private val rasters: IconRasters,
    private val sizes: List<Int> = IconRasters.SIZES,
) : View(context) {
    /** The dark theme's pictures: white on black. */
    var dark: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            drop()
        }

    /** Tablet px per Karoo px: one of [ZOOMS] by the page's size, or any whole number. */
    var zoom: Int = ZOOMS[1]
        set(value) {
            val zoom = value.coerceAtLeast(1)
            if (field == zoom) return
            field = zoom
            requestLayout()
            invalidate()
        }

    private var id: IconId? = null
    private var pictures: List<Bitmap>? = null
    private val gap = (GAP_DP * resources.displayMetrics.density).roundToInt()
    private val target = Rect()
    private val paint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
    }

    /** Where each picture goes at the laid-out width: left and top px, its width and height. */
    private var places = IntArray(0)

    /** Shows [id]. */
    fun bind(id: IconId) {
        this.id = id
        drop()
        requestLayout()
    }

    /** Lets the pictures go, to be fetched on the next draw. */
    private fun drop() {
        pictures = null
        invalidate()
    }

    /** The pictures of the icon shown, fetched once per icon and theme; none before a bind. */
    private fun pictures(): List<Bitmap> {
        pictures?.let { return it }
        val id = id ?: return emptyList()
        return sizes.map { rasters.of(id, it, dark) }.also { pictures = it }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val free = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
        val given = MeasureSpec.getSize(widthMeasureSpec)
        val wide = if (free) Int.MAX_VALUE else given
        val tall = place(wide)
        val width = if (free) natural() + paddingLeft + paddingRight else given
        setMeasuredDimension(width, resolveSize(tall, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        place(w)
    }

    override fun onDraw(canvas: Canvas) {
        val pictures = pictures()
        for (i in pictures.indices) {
            val at = i * PLACE
            if (at + PLACE > places.size) return
            val left = places[at]
            val top = places[at + 1]
            target.set(left, top, left + places[at + 2], top + places[at + 3])
            canvas.drawBitmap(pictures[i], null, target, paint)
        }
    }

    /** The pictures' widths in Karoo px, made or not. */
    private fun widths(): List<Int> = id?.let { id -> sizes.map { rasters.wide(id, it) } }.orEmpty()

    /** The pictures in one row at [zoom]. */
    private fun natural(): Int {
        val widths = widths()
        return widths.sumOf { it * zoom } + gap * (widths.size - 1).coerceAtLeast(0)
    }

    /** Lays the pictures out in [width] px; gives the height they take, padding included. */
    private fun place(width: Int): Int {
        val widths = widths()
        val inner = if (width == Int.MAX_VALUE) width else width - paddingLeft - paddingRight
        val total = widths.sum()
        val gaps = gap * (widths.size - 1).coerceAtLeast(0)
        val z = if (total == 0 || inner == Int.MAX_VALUE) {
            zoom
        } else {
            zoom.coerceAtMost(max(1, (inner - gaps) / total))
        }
        val out = IntArray(widths.size * PLACE)
        var row = 0
        var y = paddingTop
        while (row < widths.size) {
            var end = row
            var used = 0
            while (end < widths.size) {
                val next = used + (if (end > row) gap else 0) + widths[end] * z
                if (end > row && next > inner) break
                used = next
                end++
            }
            var x = paddingLeft + if (inner == Int.MAX_VALUE) 0 else max(0, (inner - used) / 2)
            var tall = 0
            for (i in row until end) {
                val wide = widths[i] * z
                val high = IconRasters.tall(sizes[i]) * z
                out[i * PLACE] = x
                out[i * PLACE + 1] = y
                out[i * PLACE + 2] = wide
                out[i * PLACE + 3] = high
                x += wide + gap
                tall = max(tall, high)
            }
            y += tall + if (end < widths.size) gap else 0
            row = end
        }
        places = out
        return y + paddingBottom
    }

    companion object {
        /** The zooms for the page's sizes, Medium, Large and Huge: 4, 8 and 12. */
        val ZOOMS: List<Int> = listOf(4, 8, 12)

        /** Between two pictures, across and down. */
        private const val GAP_DP = 10f

        /** Per picture in [places]. */
        private const val PLACE = 4
    }
}

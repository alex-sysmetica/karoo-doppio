package com.alex.karoo.doppio.app.debug.fieldapp

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathEffect
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.PlexFamily

/**
 * A layer of the Icons page that can be switched on and off, in the order of its top bar, with
 * its button's [label]. [guide]: one of the guides that Hide all guides switches together.
 * [shown]: on until the page is told otherwise.
 */
enum class SheetLayer(val label: String, val guide: Boolean, val shown: Boolean = true) {
    BOX("Box", guide = true),
    ROOM("Room", guide = true),
    CENTRE("Centre lines", guide = true),
    SHAPE_EDGES("Shape edges", guide = true),
    MARK_EDGES("Mark edges", guide = true),
    GAPS("Gaps", guide = true),
    NUMBERS("Numbers", guide = true),
    GRID("Unit grid", guide = false, shown = false),
    PLAIN("Plain icon", guide = false, shown = false),
    SMALL("Small copies", guide = false),
    PIXELS("Pixels", guide = false),
}

/**
 * The layers that are on, one bit per [SheetLayer] by its order. A view keeps one and draws
 * again when it changes; nothing is rebuilt.
 */
@JvmInline
value class SheetLayers(val bits: Int) {
    operator fun contains(layer: SheetLayer): Boolean = bits and bit(layer) != 0

    /** These layers with [layer] on or off. */
    fun with(layer: SheetLayer, on: Boolean): SheetLayers =
        SheetLayers(if (on) bits or bit(layer) else bits and bit(layer).inv())

    /** These layers with [layer] switched over. */
    fun toggled(layer: SheetLayer): SheetLayers = with(layer, layer !in this)

    /** True while any guide shows: the top bar then offers to hide them all. */
    val anyGuide: Boolean get() = SheetLayer.entries.any { it.guide && it in this }

    /** These layers with every guide on or off, the others as they are. */
    fun withGuides(on: Boolean): SheetLayers =
        SheetLayer.entries.filter { it.guide }.fold(this) { all, layer -> all.with(layer, on) }

    /** The layers that are on, in the top bar's order. */
    fun toSet(): Set<SheetLayer> = SheetLayer.entries.filterTo(LinkedHashSet()) { it in this }

    companion object {
        /** Every layer on that is on by default: all but the unit grid and the plain icon. */
        val DEFAULT: SheetLayers = of(SheetLayer.entries.filter { it.shown })

        fun of(layers: Iterable<SheetLayer>): SheetLayers =
            SheetLayers(layers.fold(0) { bits, layer -> bits or bit(layer) })

        private fun bit(layer: SheetLayer): Int = 1 shl layer.ordinal
    }
}

/**
 * The colours of the Icons page's drawings, light and dark. A debug overlay: no rider ever sees
 * these.
 *
 * - [panel]: the card's ground, under the gaps' numbers as their halo. [fg]: the icon and a
 *   bottom mark's width. [muted]: the shape's numbers.
 * - [box], [room], [mid], [grid], [grid5]: the squares under a drawing; [grid5] is every fifth
 *   line of the unit grid.
 * - [edge]: the shape's edges. [ok], [own], [off]: a mark's edge on the place its kind shares,
 *   in a place of its own on purpose, or off its kind's place. [gap]: the gaps.
 * - [plain]: the plain icon behind a drawing. [tones]: the drawings laid over each other on one
 *   box, one tone each, by their order.
 */
data class SheetColours(
    val panel: Int,
    val fg: Int,
    val muted: Int,
    val box: Int,
    val room: Int,
    val mid: Int,
    val grid: Int,
    val grid5: Int,
    val edge: Int,
    val ok: Int,
    val own: Int,
    val off: Int,
    val gap: Int,
    val plain: Int,
    val tones: List<Int>,
) {
    /** The tone of the [index]th drawing on one box; past the last tone they start again. */
    fun tone(index: Int): Int = tones[Math.floorMod(index, tones.size)]

    companion object {
        val LIGHT = SheetColours(
            panel = 0xFFFFFFFF.toInt(),
            fg = 0xFF1B2124.toInt(),
            muted = 0xFF5C676C.toInt(),
            box = 0xFF2F6FD0.toInt(),
            room = 0xFF8A969B.toInt(),
            mid = 0xFFBCC4C4.toInt(),
            grid = 0xFFE2E6E6.toInt(),
            grid5 = 0xFFC9D0D1.toInt(),
            edge = 0xFFA9B2B4.toInt(),
            ok = 0xFF0E7A48.toInt(),
            own = 0xFF7A45B8.toInt(),
            off = 0xFFB4420A.toInt(),
            gap = 0xFFB0186E.toInt(),
            plain = 0xFF0B7E9E.toInt(),
            tones = listOf(
                0xFF1B2124, 0xFFB57600, 0xFFC2304A, 0xFF0E7A48, 0xFF7A45B8, 0xFF0B7E9E,
                0xFF8A5A2B, 0xFFC2409A, 0xFF6E8B00, 0xFFD06A00, 0xFF3F7D78, 0xFF8C2F6B,
            ).map { it.toInt() },
        )

        val DARK = SheetColours(
            panel = 0xFF1C2326.toInt(),
            fg = 0xFFE6EBEC.toInt(),
            muted = 0xFF9AA6AB.toInt(),
            box = 0xFF6FA3F2.toInt(),
            room = 0xFF87949A.toInt(),
            mid = 0xFF465359.toInt(),
            grid = 0xFF283236.toInt(),
            grid5 = 0xFF37444A.toInt(),
            edge = 0xFF5C6A70.toInt(),
            ok = 0xFF4CD08E.toInt(),
            own = 0xFFBE97F5.toInt(),
            off = 0xFFFF9A5C.toInt(),
            gap = 0xFFFF86C0.toInt(),
            plain = 0xFF5CC8E6.toInt(),
            tones = listOf(
                0xFFE6EBEC, 0xFFF0BE45, 0xFFFF7E92, 0xFF4CD08E, 0xFFBE97F5, 0xFF5CC8E6,
                0xFFD9A878, 0xFFF58AD0, 0xFFBBD35A, 0xFFFFA94D, 0xFF86D8CC, 0xFFE39AC4,
            ).map { it.toInt() },
        )

        /**
         * The colours for [look]'s theme on its card's surface: the icon, a bottom mark's width
         * and the first tone in its ink, the shape's numbers in its muted ink.
         */
        fun of(look: Look): SheetColours {
            val theme = if (look.dark) DARK else LIGHT
            return theme.copy(
                panel = look.c.surface,
                fg = look.c.ink,
                muted = look.c.muted,
                tones = listOf(look.c.ink) + theme.tones.drop(1),
            )
        }
    }
}

/**
 * A view box in units placed in a view: the canvas's matrix for strokes in units, and where a
 * point in units lands in px, for text drawn at the view's own resolution.
 */
class UnitFrame(val x: Float, val y: Float, val w: Float, val h: Float) {
    /** Px per unit. */
    var scale = 1f
        private set
    private var left = 0f
    private var top = 0f

    /** Places the view box with its top-left corner at ([left], [top]) px, [width] px wide. */
    fun fit(left: Float, top: Float, width: Float) {
        this.left = left
        this.top = top
        scale = if (w > 0f) width / w else 1f
    }

    /** The px a view box [width] px wide is tall. */
    fun heightFor(width: Float): Float = width * h / w

    fun px(ux: Double): Float = left + (ux.toFloat() - x) * scale

    fun py(uy: Double): Float = top + (uy.toFloat() - y) * scale

    /** Saves [canvas] and maps it to units; give the count back to `restoreToCount`. */
    fun enter(canvas: Canvas): Int {
        val save = canvas.save()
        canvas.translate(left, top)
        canvas.scale(scale, scale)
        canvas.translate(-x, -y)
        return save
    }
}

/**
 * What the Icons page's drawings share: their paints, the mono face of their numbers, and the
 * squares under a drawing. One per page; main thread only: a view sets a paint's colour and
 * size before each use. Strokes go in units, through a canvas a [UnitFrame] has mapped; text
 * goes in px, at a size in units times the frame's scale, so it stays sharp at any size.
 */
class SheetArt(fonts: FontBook) {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isSubpixelText = true
        typeface = fonts.plex(PlexFamily.MONO, MEDIUM)
    }
    private val heavy = Paint(label).apply { typeface = fonts.plex(PlexFamily.MONO, SEMIBOLD) }
    private val rim = Paint(heavy).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    /**
     * The squares under a drawing, in units, as [layers] shows them: the unit grid, the box's
     * centre lines, the room for marks 1 unit past the box, dashed, and the box.
     */
    fun squares(canvas: Canvas, layers: SheetLayers, c: SheetColours) {
        if (SheetLayer.GRID in layers) {
            path(canvas, GRID_LINES, c.grid, GRID_W)
            path(canvas, GRID_FIFTHS, c.grid5, GRID5_W)
        }
        if (SheetLayer.CENTRE in layers) {
            line(canvas, MIDDLE, CENTRE_TOP, MIDDLE, CENTRE_BOTTOM, c.mid, MID_W)
            line(canvas, CENTRE_LEFT, MIDDLE, CENTRE_RIGHT, MIDDLE, c.mid, MID_W)
        }
        if (SheetLayer.ROOM in layers) rect(canvas, -1f, -1f, 39f, 39f, c.room, ROOM_W, ROOM_DASH)
        if (SheetLayer.BOX in layers) rect(canvas, 0f, 0f, BOX, BOX, c.box, BOX_W)
    }

    /** A line in units, [width] units wide, dashed by [dash] in units. */
    fun line(
        canvas: Canvas,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        argb: Int,
        width: Float,
        dash: PathEffect? = null,
    ) {
        pen(argb, width, dash)
        canvas.drawLine(x0, y0, x1, y1, stroke)
    }

    fun rect(
        canvas: Canvas,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        argb: Int,
        width: Float,
        dash: PathEffect? = null,
    ) {
        pen(argb, width, dash)
        canvas.drawRect(l, t, r, b, stroke)
    }

    fun path(canvas: Canvas, path: Path, argb: Int, width: Float, dash: PathEffect? = null) {
        pen(argb, width, dash)
        canvas.drawPath(path, stroke)
    }

    /**
     * [text] in px, its baseline at the unit point ([x], [y]) of [frame], [size] units tall;
     * [heavy] in the heavier face. A [halo] colour other than 0 draws a rim of it round the
     * letters first, [HALO_W] units wide, so they read over lines.
     */
    fun text(
        canvas: Canvas,
        frame: UnitFrame,
        text: String,
        x: Double,
        y: Double,
        size: Float,
        argb: Int,
        align: Paint.Align,
        heavy: Boolean = false,
        halo: Int = 0,
    ) {
        val px = frame.px(x)
        val py = frame.py(y)
        if (halo != 0) {
            rim.textSize = size * frame.scale
            rim.textAlign = align
            rim.strokeWidth = HALO_W * frame.scale
            rim.color = halo
            canvas.drawText(text, px, py, rim)
        }
        val paint = if (heavy) this.heavy else label
        paint.textSize = size * frame.scale
        paint.textAlign = align
        paint.color = argb
        canvas.drawText(text, px, py, paint)
    }

    private fun pen(argb: Int, width: Float, dash: PathEffect?) {
        stroke.color = argb
        stroke.strokeWidth = width
        stroke.pathEffect = dash
    }

    companion object {
        /** The side of the icon's box and its middle, in units. */
        const val BOX = 38f
        const val MIDDLE = 19f

        /** Widths in units. */
        const val BOX_W = 0.4f
        const val ROOM_W = 0.3f
        const val MID_W = 0.25f
        const val GRID_W = 0.08f
        const val GRID5_W = 0.14f
        const val HALO_W = 0.9f

        private const val MEDIUM = 500
        private const val SEMIBOLD = 600
        private const val CENTRE_TOP = -6f
        private const val CENTRE_BOTTOM = 44f
        private const val CENTRE_LEFT = -5f
        private const val CENTRE_RIGHT = 43f

        /** Where the unit grid starts and ends, in units; every fifth line is heavier. */
        private const val GRID_FROM = -4
        private const val GRID_TO = 42
        private const val FIFTH = 5

        /** Dashes in units: the room's, the shape's edges' and the marks' edges'. */
        val ROOM_DASH = DashPathEffect(floatArrayOf(1.2f, 0.9f), 0f)
        val EDGE_DASH = DashPathEffect(floatArrayOf(0.5f, 0.5f), 0f)
        val MARK_DASH = DashPathEffect(floatArrayOf(0.9f, 0.6f), 0f)

        private val GRID_LINES = grid(fifths = false)
        private val GRID_FIFTHS = grid(fifths = true)

        private fun grid(fifths: Boolean): Path = Path().apply {
            val from = GRID_FROM.toFloat()
            val to = GRID_TO.toFloat()
            for (k in GRID_FROM..GRID_TO) {
                if ((k % FIFTH == 0) != fifths) continue
                moveTo(k.toFloat(), from)
                lineTo(k.toFloat(), to)
                moveTo(from, k.toFloat())
                lineTo(to, k.toFloat())
            }
        }
    }
}

package com.alex.karoo.doppio.app.core.field

/**
 * The only way the engine learns a width, an ink box or a pixel row. The engine never sees a
 * font.
 *
 * [id] names the value font and the rasteriser, and is part of every cache key. [standIn] is
 * true when the value face is not the Karoo's own.
 */
interface FieldMetrics {
    val id: String
    val standIn: Boolean

    /** Canvas `measureText` semantics. */
    fun text(face: Face, sizePx: Double, text: String): TextBox

    /** Paints `probe.ops`; the first and last row with half coverage or more. */
    fun rows(probe: RowProbe): RowSpan

    /** One glyph at x = sizePx / 2, baseline 1.5 × sizePx, on a square of 2 × sizePx. */
    fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk>
}

/**
 * One `text` query in px at the asked size: the advance, and the ink box measured from the text
 * origin, with the signs of the canvas API.
 */
data class TextBox(
    val advance: Double,
    val inkLeft: Double,
    val inkRight: Double,
    val ascent: Double,
    val descent: Double,
)

/** One request to rasterise: the ops, the probe bitmap's size, the baseline's row, the key. */
data class RowProbe(
    val ops: List<DrawOp>,
    val w: Int,
    val h: Int,
    val baselineRow: Int,
    val key: RowKey,
)

/** The identity of a row probe: a cache key and a fixture key only. */
sealed interface RowKey {
    /**
     * [grey] is ignored on Android. [flat]: glyphs below the baseline are left out. [face]: the
     * second value's narrow face is [Face.LABEL]. [stroke]: each glyph's outline in px
     * ([DrawOp.Glyph.stroke]); 0.0 without bold.
     */
    data class Value(
        val text: String,
        val sizePx: Int,
        val baseFrac: Double,
        val anchor: Anchor,
        val xFrac: Double,
        val grey: Boolean,
        val flat: Boolean,
        val face: Face = Face.VALUE,
        val stroke: Double = 0.0,
    ) : RowKey

    data class Label(
        val text: String,
        val face: Face,
        val sizePx: Double,
        val baseFrac: Double,
        val xFrac: Double,
    ) : RowKey
}

/**
 * The first and the last pixel row with half coverage or more, relative to `baselineRow`. A
 * probe without ink gives `RowSpan(-baselineRow, -baselineRow)`.
 */
data class RowSpan(val first: Int, val last: Int)

/** One pixel row of a single glyph: its summed coverage in px and its centre. */
data class RowInk(val y: Int, val sum: Double, val cx: Double)

/**
 * The three text faces of a field. [LABEL] (weight 500) also draws the no-data words and the
 * unset hint; [CHIP] is weight 700.
 */
enum class Face { VALUE, LABEL, CHIP }

/** How a value run is placed: by its ink's left or right edge, or its advance box's right edge. */
enum class Anchor { INK_LEFT, INK_RIGHT, RIGHT }

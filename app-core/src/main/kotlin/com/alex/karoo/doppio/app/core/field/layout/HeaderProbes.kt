package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.RowKey
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.math.JsMath

/** The first and the last pixel row a drawing inks at half or more, as rows of the cell. */
internal data class InkRows(val first: Int, val last: Int)

/**
 * The pixel rows Header's gaps are counted in. Each drawing is painted alone on a probe bitmap,
 * with the fractions of a pixel of its place, and its rows are turned back into rows of the
 * cell. A value is painted with the outline it is given, which grows its rows. A row is asked
 * once per text, size, fractions and outline: the engine's cache keeps it.
 */
internal object HeaderProbes {
    /** The probe bitmap's width, and the x of a drawing placed by its left or right edge. */
    private const val PROBE_W = 480
    private const val PAD = 4
    private const val RIGHT_X = 470

    /** How far under the baseline a probe reaches, in sizes. */
    private const val DEPTH = 0.4

    /**
     * The rows of value [text] at [size] px on [baseline], placed with [anchor] at [x]. [grey]:
     * in the second value's colour. [flat]: without the glyphs that reach below the baseline.
     * [bold]: each glyph's outline, painted and in the key. Its rectangles and compact slash
     * are painted as without heavy marks ([RunBold.marks]), which the key does not hold: no
     * reference text has either. [font]: the second value's face.
     */
    fun value(
        text: String,
        size: Int,
        baseline: Double,
        anchor: Anchor,
        x: Double,
        grey: Boolean,
        flat: Boolean,
        le: LayoutEnv,
        bold: RunBold,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): InkRows {
        val whole = JsMath.floor(baseline)
        val baseFrac = baseline - whole
        val row = size + PAD
        val xFrac = x - JsMath.floor(x)
        val at = (if (anchor == Anchor.INK_LEFT) PAD else RIGHT_X) + xFrac
        val face = ValueRun.face(font)
        val key = RowKey.Value(text, size, baseFrac, anchor, xFrac, grey, flat, face, bold.stroke)
        val span = rows(key, row, size.toDouble(), le) {
            val role = if (grey) ColourRole.Secondary else ColourRole.Text
            val y = row + baseFrac
            ValueRun.place(
                text, size, anchor, at, y, role, le, bold.copy(marks = false), flat = flat,
                font = font,
            )
        }
        return InkRows(span.first + whole, span.last + whole)
    }

    /** The rows of a name [line] where the header put it. */
    fun line(line: NameLine, le: LayoutEnv): InkRows {
        val whole = JsMath.floor(line.baseline)
        val baseFrac = line.baseline - whole
        val row = JsMath.ceil(line.size) + PAD
        val xFrac = line.x - JsMath.floor(line.x)
        val key = RowKey.Label(line.text, Face.LABEL, line.size, baseFrac, xFrac)
        val span = rows(key, row, line.size, le) {
            val text = ColourRole.Text
            listOf(NameLines.lineOp(line.text, PAD + xFrac, row + baseFrac, line.size, text))
        }
        return InkRows(span.first + whole, span.last + whole)
    }

    private inline fun rows(
        key: RowKey,
        baselineRow: Int,
        size: Double,
        le: LayoutEnv,
        crossinline ops: () -> List<DrawOp>,
    ): RowSpan = le.cache.of(RowsKey(le.metrics.id, key)) {
        val h = baselineRow + JsMath.ceil(DEPTH * size) + PAD
        le.metrics.rows(RowProbe(ops(), PROBE_W, h, baselineRow, key))
    }

    private data class RowsKey(override val metricsId: String, val key: RowKey) :
        CacheKey<RowSpan>
}

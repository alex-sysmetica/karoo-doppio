package com.alex.karoo.doppio.app.field

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.graphics.createBitmap
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import java.nio.ByteBuffer

/**
 * Rasterises row probes and single glyphs. It paints with a painter of its own, as a ride frame
 * is painted, into a bitmap that holds alpha only: every role is opaque black. It never places
 * anything: the ops arrive with final coordinates. Not thread-safe, like its painter.
 */
internal class InkRowProbe(fonts: FontBook, icons: IconPaths) {
    private val painter = FieldPainter(fonts, icons)

    /** The first and the last row of [probe] with half coverage or more. */
    fun rows(probe: RowProbe): RowSpan =
        paint(probe.w, probe.h, probe.ops).span(probe.baselineRow)

    /** Every row's ink of one glyph on a square of 2 × [sizePx]. */
    fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
        paint(2 * sizePx, 2 * sizePx, listOf(glyphOp(face, sizePx, ch))).inks()

    private fun paint(w: Int, h: Int, ops: List<DrawOp>): AlphaRows {
        val bitmap = createBitmap(w, h, Bitmap.Config.ALPHA_8)
        painter.drawOps(Canvas(bitmap), ops) { Color.BLACK }
        val alpha = ByteArray(bitmap.byteCount)
        bitmap.copyPixelsToBuffer(ByteBuffer.wrap(alpha))
        return AlphaRows(alpha, bitmap.rowBytes, w, h).also { bitmap.recycle() }
    }
}

/** The glyph of [InkRowProbe.glyphRows]: at x = [sizePx] ÷ 2, on a baseline of 1.5 × [sizePx]. */
internal fun glyphOp(face: Face, sizePx: Int, ch: Char): DrawOp {
    val x = sizePx / 2.0
    val baseline = 1.5 * sizePx
    val size = sizePx.toDouble()
    return when (face) {
        Face.VALUE -> DrawOp.Glyph(ch, x, baseline, size, ColourRole.Text)
        Face.LABEL, Face.CHIP ->
            DrawOp.Line(ch.toString(), x, baseline, size, face, ColourRole.Text)
    }
}

/** The rows of an alpha picture of [w] × [h] px. One row takes [stride] bytes of [alpha]. */
internal class AlphaRows(
    private val alpha: ByteArray,
    private val stride: Int,
    private val w: Int,
    private val h: Int,
) {
    /**
     * The first and the last row with a pixel of half coverage or more, counted from
     * [baselineRow]. Without such a pixel both are `-baselineRow`.
     */
    fun span(baselineRow: Int): RowSpan {
        val inked = (0 until h).filter { y -> (0 until w).any { x -> at(x, y) >= HALF } }
        val first = inked.firstOrNull() ?: 0
        val last = inked.lastOrNull() ?: 0
        return RowSpan(first - baselineRow, last - baselineRow)
    }

    /** Every row: its summed coverage in px and the centre of that ink, 0 without ink. */
    fun inks(): List<RowInk> = (0 until h).map { y ->
        var sum = 0L
        var moment = 0L
        for (x in 0 until w) {
            sum += at(x, y)
            moment += at(x, y).toLong() * x
        }
        RowInk(y, sum / FULL, if (sum == 0L) 0.0 else moment.toDouble() / sum)
    }

    private fun at(x: Int, y: Int): Int = alpha[y * stride + x].toInt() and 0xFF

    private companion object {
        /** A pixel counts from this alpha on: half way from nothing to opaque. */
        const val HALF = 128
        const val FULL = 255.0
    }
}

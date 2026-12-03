package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowSpan
import org.junit.Assert.assertEquals
import org.junit.Test

/** How a probe reads its alpha bitmap, and the op it paints for a single glyph. */
class InkRowProbeTest {

    @Test
    fun aRowCountsFromHalfCoverageOn() {
        val rows = picture(
            listOf(127, 127, 127),
            listOf(0, 128, 0),
            listOf(255, 0, 0),
            listOf(127, 0, 127),
        )
        assertEquals(RowSpan(1, 2), rows.span(baselineRow = 0))
    }

    @Test
    fun aSpanIsCountedFromTheBaseline() {
        val rows = picture(listOf(0), listOf(200), listOf(0), listOf(200), listOf(0))
        assertEquals(RowSpan(-2, 0), rows.span(baselineRow = 3))
    }

    @Test
    fun aProbeWithoutInkGivesItsTopRowTwice() {
        val rows = picture(listOf(0, 127), listOf(127, 0), listOf(0, 0))
        assertEquals(RowSpan(-2, -2), rows.span(baselineRow = 2))
    }

    @Test
    fun anInkRowHoldsItsCoverageAndItsCentre() {
        val rows = picture(listOf(0, 255, 0, 255), listOf(0, 0, 0, 0), listOf(0, 0, 51, 0))
        assertEquals(
            listOf(RowInk(0, 2.0, 2.0), RowInk(1, 0.0, 0.0), RowInk(2, 0.2, 2.0)),
            rows.inks(),
        )
    }

    /** A bitmap's rows can be longer than its width: the bytes behind the width are not ink. */
    @Test
    fun theBytesBehindARowAreNotInk() {
        val alpha = byteArrayOf(0, -1, -1, 0, 0, -1, -1, 0)
        val rows = AlphaRows(alpha, stride = 4, w = 1, h = 2)
        assertEquals(RowSpan(0, 0), rows.span(baselineRow = 0))
        assertEquals(listOf(RowInk(0, 0.0, 0.0), RowInk(1, 0.0, 0.0)), rows.inks())
    }

    @Test
    fun aValueGlyphSitsAtHalfItsSizeOnOneAndAHalf() {
        assertEquals(
            DrawOp.Glyph('/', 100.0, 300.0, 200.0, ColourRole.Text),
            glyphOp(Face.VALUE, 200, '/'),
        )
        assertEquals(
            DrawOp.Glyph('1', 12.5, 37.5, 25.0, ColourRole.Text),
            glyphOp(Face.VALUE, 25, '1'),
        )
    }

    @Test
    fun aLabelGlyphIsALineOfItsFace() {
        listOf(Face.LABEL, Face.CHIP).forEach { face ->
            assertEquals(
                DrawOp.Line("H", 50.0, 150.0, 100.0, face, ColourRole.Text),
                glyphOp(face, 100, 'H'),
            )
        }
    }

    private fun picture(vararg rows: List<Int>): AlphaRows {
        val alpha = rows.flatMap { it }.map { it.toByte() }.toByteArray()
        return AlphaRows(alpha, stride = rows[0].size, w = rows[0].size, h = rows.size)
    }
}

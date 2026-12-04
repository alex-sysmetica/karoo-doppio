package com.alex.karoo.doppio.app.field.paint

import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.IconPaint
import com.alex.karoo.doppio.app.field.IconPath
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * How an icon splits into the parts [IconMark] draws. The generated table holds no `Stroke` and
 * no `Union` row, so these hand-made rows are the only proof of those two paints.
 */
class IconPartsTest {

    @Test
    fun aFillIsOnePartWithItsRule() {
        val d = "M2,2L36,2L36,36L2,36ZM10,10L28,10L28,28L10,28Z"
        assertEquals(
            listOf(IconPart(d, IconPaint.Fill(evenOdd = true))),
            IconParts.of(row(d, IconPaint.Fill(evenOdd = true))),
        )
        assertEquals(
            listOf(IconPart(d, IconPaint.Fill(evenOdd = false))),
            IconParts.of(row(d, IconPaint.Fill(evenOdd = false))),
        )
    }

    @Test
    fun aStrokeIsOnePartWithItsWidthAndCap() {
        val d = "M6,19L19,6L32,19M19,6L19,34"
        assertEquals(
            listOf(IconPart(d, IconPaint.Stroke(width = 3.0, roundCap = false))),
            IconParts.of(row(d, IconPaint.Stroke(width = 3.0, roundCap = false))),
        )
        assertEquals(
            listOf(IconPart(d, IconPaint.Stroke(width = 2.5, roundCap = true))),
            IconParts.of(row(d, IconPaint.Stroke(width = 2.5, roundCap = true))),
        )
    }

    @Test
    fun aUnionIsOneNonZeroPartPerSubpathSplitBeforeEachMove() {
        val first = "M4,30L19,4L34,30Z"
        val second = "M12,30L19,18L26,30Z"
        val third = "M17,34L21,34L21,37L17,37Z"
        val parts = IconParts.of(row(first + second + third, IconPaint.Union))
        val nonZero = IconPaint.Fill(evenOdd = false)
        assertEquals(
            listOf(IconPart(first, nonZero), IconPart(second, nonZero), IconPart(third, nonZero)),
            parts,
        )
    }

    /** A union's subpaths may be set apart by spaces: the split keeps each subpath's text. */
    @Test
    fun aUnionSplitKeepsTheTextOfEachSubpath() {
        val d = "M4,4L24,4L24,24L4,24Z M14,14L14,34L34,34L34,14Z"
        assertEquals(
            listOf("M4,4L24,4L24,24L4,24Z ", "M14,14L14,34L34,34L34,14Z"),
            IconParts.of(row(d, IconPaint.Union)).map { it.d },
        )
    }

    private fun row(d: String, paint: IconPaint) = IconPath(d, paint, IconOrigin.OWN)
}

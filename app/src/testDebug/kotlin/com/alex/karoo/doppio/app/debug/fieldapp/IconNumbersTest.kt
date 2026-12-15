package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.MarkKind
import com.alex.karoo.doppio.app.field.PartGap
import com.alex.karoo.doppio.app.field.UnitPoint
import com.alex.karoo.doppio.app.field.gen.IconAnatomyGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IconNumbersTest {
    private val o = UnitPoint(0.0, 0.0)

    private fun inside(units: Double) = PartGap(null, units, o, o, null, null, null)

    private fun lines(id: IconId) =
        IconNumbers.gapLines(IconAnatomyGen.of(id)!!.gaps).map { it.text }

    @Test
    fun twoDecimalsAtMostTheirTrailingZerosDropped() {
        assertEquals("2.84", IconNumbers.fmt(2.84))
        assertEquals("2.5", IconNumbers.fmt(2.5))
        assertEquals("3", IconNumbers.fmt(3.0))
        assertEquals("10", IconNumbers.fmt(10.0))
        assertEquals("100.5", IconNumbers.fmt(100.5))
        assertEquals("25.21", IconNumbers.fmt(25.21))
        assertEquals("0.13", IconNumbers.fmt(0.125))
        assertEquals("1", IconNumbers.fmt(1.005))
        assertEquals("28", IconNumbers.fmt(28.0))
        assertEquals("36.5", IconNumbers.fmt(36.5))
        assertEquals("0.01", IconNumbers.fmt(0.006))
    }

    @Test
    fun theZerosOfAWholeNumberStay() {
        assertEquals("100", IconNumbers.fmt(100.0))
        assertEquals("120", IconNumbers.fmt(120.0, 1))
        assertEquals("40", IconNumbers.fmt(40.0, 0))
        assertEquals("−40", IconNumbers.fmt(-40.0))
        assertEquals("1000", IconNumbers.fmt(999.999))
    }

    @Test
    fun numbersRoundHalfAwayFromZeroOnTheExactValue() {
        // 30.75 is exact in binary: half away from zero, either side of it.
        assertEquals("30.8", IconNumbers.fmt(30.75, 1))
        assertEquals("−30.8", IconNumbers.fmt(-30.75, 1))
        assertEquals("3", IconNumbers.fmt(2.5, 0))
        assertEquals("−3", IconNumbers.fmt(-2.5, 0))
        // 2.675 is a little under in binary, so it rounds down.
        assertEquals("2.67", IconNumbers.fmt(2.675))
    }

    @Test
    fun aMinusIsTheMinusSign() {
        assertEquals("−1", IconNumbers.fmt(-1.0))
        assertEquals("−2", IconNumbers.fmt(-2.0))
        assertEquals("−2.08", IconNumbers.fmt(-2.08))
        assertEquals('\u2212', IconNumbers.MINUS)
        assertEquals('−', IconNumbers.MINUS)
    }

    @Test
    fun aValueThatRoundsToZeroIsZero() {
        assertEquals("0", IconNumbers.fmt(0.004))
        assertEquals("0", IconNumbers.fmt(-0.004))
        assertEquals("0", IconNumbers.fmt(-0.03, 1))
        assertEquals("0", IconNumbers.fmt(0.04, 1))
        assertEquals("0", IconNumbers.fmt(0.0))
        assertEquals("0", IconNumbers.fmt(-0.0))
        assertEquals("0", IconNumbers.fmt(1e-12))
        assertEquals("0", IconNumbers.fmt(-0.4, 0))
    }

    @Test
    fun zeroIsZeroAtEveryNumberOfDecimals() {
        for (decimals in 0..6) {
            assertEquals("0", IconNumbers.fmt(0.0, decimals))
            assertEquals("0", IconNumbers.fmt(-0.0, decimals))
        }
    }

    @Test
    fun oneDecimalForGaps() {
        assertEquals("2.8", IconNumbers.fmt(2.84, 1))
        assertEquals("3", IconNumbers.fmt(2.97, 1))
        assertEquals("4.1", IconNumbers.fmt(4.1, 1))
        assertEquals("4", IconNumbers.fmt(4.0, 1))
        assertEquals("30.7", IconNumbers.fmt(30.7, 1))
        assertEquals("2.6", IconNumbers.fmt(2.6, 1))
    }

    @Test
    fun noNumberForWhatIsNotOne() {
        assertThrows(IllegalArgumentException::class.java) { IconNumbers.fmt(Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) {
            IconNumbers.fmt(Double.POSITIVE_INFINITY)
        }
        assertThrows(IllegalArgumentException::class.java) { IconNumbers.fmt(1.0, -1) }
    }

    @Test
    fun theMarksHaveTheirNames() {
        assertEquals(
            listOf("Triangle", "Bar", "Lap badge", "Check", "Target", "Arrow", "Number sign"),
            MarkKind.entries.map { IconNumbers.markName(it) },
        )
    }

    @Test
    fun averageSpeedReadsItsBarAndTheInsideOfItsShape() {
        assertEquals(
            listOf("Bar 2.8 · 3.5 px at 36, 2.6 at 33, 3 at 29", "Inside 3"),
            lines(IconIds.AC_AVG_TIPS_SPEED),
        )
        val bar = IconNumbers.gapLines(IconAnatomyGen.of(IconIds.AC_AVG_TIPS_SPEED)!!.gaps).first()
        assertEquals(GapLine("Bar", "2.8", " · 3.5 px at 36, 2.6 at 33, 3 at 29"), bar)
    }

    @Test
    fun aLapAverageReadsBothMarksInTheirOrder() {
        assertEquals(
            listOf(
                "Bar 2.8 · 3.5 px at 36, 2.6 at 33, 3 at 29",
                "Lap badge 3.8 · 4 px at 36, 4 at 33, 3 at 29",
                "Inside 3",
            ),
            lines(IconIds.LS_BADGE_AVG_SPEED),
        )
    }

    @Test
    fun severalGapsInsideGiveTheLeastOfThem() {
        assertEquals(
            listOf(GapLine("Inside", "2.5", " at least")),
            IconNumbers.gapLines(listOf(inside(3.2), inside(2.46), inside(4.0))),
        )
        assertEquals(listOf(GapLine("Inside", "4", "")), IconNumbers.gapLines(listOf(inside(4.0))))
    }

    @Test
    fun anIconWithoutGapsHasNoLines() {
        assertEquals(emptyList<GapLine>(), IconNumbers.gapLines(emptyList()))
        assertEquals(emptyList<String>(), lines(IconIds.BOLT))
    }

    @Test
    fun aMarkGapWithoutPixelsHasNoPixelPart() {
        val gap = PartGap(MarkKind.CHECK, 2.5, o, o, null, 2.0, null)
        assertEquals(
            listOf("Check 2.5 · 2 px at 33"),
            IconNumbers.gapLines(listOf(gap)).map { it.text },
        )
        val bare = PartGap(MarkKind.CHECK, 2.5, o, o, null, null, null)
        assertEquals(listOf("Check 2.5"), IconNumbers.gapLines(listOf(bare)).map { it.text })
    }
}

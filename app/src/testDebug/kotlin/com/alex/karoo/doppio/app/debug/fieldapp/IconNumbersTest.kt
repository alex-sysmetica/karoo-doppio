package com.alex.karoo.doppio.app.debug.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IconNumbersTest {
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
}

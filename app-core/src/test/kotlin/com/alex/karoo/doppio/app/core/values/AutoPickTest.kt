package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.AutoRule
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.AutoPick.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which side an auto-switch value shows (KE-184): the climb or the descent, the next sun event. */
class AutoPickTest {
    // The climb, until nearly all that is left is a descent.

    /** From a start, or from another route: the climb counts ten times a descent. */
    @Test
    fun atAStartTheClimbShowsUntilTheDescentIsTenTimesIt() {
        val expected = mapOf(
            (100 to 700) to Side.FIRST,
            (100 to 1500) to Side.SECOND,
            (1500 to 600) to Side.FIRST,
            (500 to 700) to Side.FIRST,
            (64 to 640) to Side.SECOND,
            (65 to 640) to Side.FIRST,
            (0 to 640) to Side.SECOND,
            (0 to 30) to Side.SECOND,
            (0 to 29) to Side.FIRST,
            (12 to 15) to Side.FIRST,
            (0 to 0) to Side.FIRST,
        )
        for ((left, side) in expected) {
            val (up, down) = left
            assertEquals("$up up, $down down", side, climb().side(up.toDouble(), down.toDouble()))
        }
    }

    /** A way with a climb, the descent behind it and a last rise: two changes, no flicker. */
    @Test
    fun theDescentStaysOverASmallRiseAndTheClimbComesBackForALastOne() {
        val pick = climb()
        val way = listOf(
            600.0 to 640.0, 64.0 to 640.0, 60.0 to 500.0, 45.0 to 320.0, 45.0 to 316.0,
            45.0 to 314.0, 28.0 to 60.0, 28.0 to 14.0, 28.0 to 13.0, 28.0 to 0.0, 5.0 to 0.0,
            0.0 to 0.0,
        )
        val shown = way.map { (up, down) -> pick.show(up, down) }
        assertEquals("FSSSSFFFFFFF", shown.joinToString("") { it.name.take(1) })
    }

    /** Between the two limits the side that shows decides. */
    @Test
    fun aRiseAfterTheTopDoesNotSwitchToAndFro() {
        val pick = climb()
        assertEquals(Side.SECOND, pick.show(40.0, 400.0))
        assertEquals(Side.SECOND, pick.show(40.0, 300.0))
        assertEquals(Side.SECOND, pick.show(25.0, 60.0))
        assertEquals(Side.SECOND, pick.show(25.0, 11.0))
        assertEquals(Side.FIRST, pick.show(25.0, 10.0))
        assertEquals("the climb had it", Side.FIRST, climb().also { it.show(60.0, 300.0) }
            .show(40.0, 300.0))
    }

    /** The numbers of one way only fall. One that grows is of another: the choice of a start. */
    @Test
    fun aNumberThatGrowsIsOfAnotherWay() {
        val pick = climb()
        pick.show(20.0, 400.0)
        assertEquals("a few metres are noise", Side.SECOND, pick.show(45.0, 400.0))
        assertEquals("another route", Side.FIRST, pick.show(90.0, 700.0))
        pick.show(0.0, 900.0)
        assertEquals("only the descent grows", Side.SECOND, pick.show(0.0, 1_000.0))
        assertEquals("the next stop, 20 up", Side.SECOND, pick.show(20.0, 1_100.0))
    }

    @Test
    fun aRideThatStartsForgetsTheSide() {
        val pick = climb()
        assertEquals(Side.SECOND, pick.show(40.0, 400.0))
        pick.forget()
        assertEquals(Side.FIRST, pick.show(40.0, 300.0))
    }

    /** Asking changes nothing: a side that was asked for and not kept is no side to come from. */
    @Test
    fun onlyAKeptSideIsRemembered() {
        val pick = climb()
        assertEquals(Side.SECOND, pick.side(40.0, 400.0))
        assertEquals(Side.FIRST, pick.side(40.0, 300.0))
        pick.keep(40.0, 400.0)
        assertEquals(Side.SECOND, pick.side(40.0, 300.0))
    }

    /** The caller waits for both numbers then: the first of them stands beside an old one. */
    @Test
    fun aStartAndAnotherWayAreChosenAnew() {
        val pick = climb()
        assertTrue("nothing is kept", pick.startsAnew(600.0, 640.0))
        assertFalse("one number alone", pick.startsAnew(null, 640.0))
        pick.keep(0.0, 3.0)
        assertFalse("the same way", pick.startsAnew(0.0, 2.0))
        assertFalse("a few metres are noise", pick.startsAnew(29.0, 3.0))
        assertTrue("the next stop", pick.startsAnew(0.0, 200.0))
        pick.forget()
        assertTrue("another ride", pick.startsAnew(0.0, 2.0))
        val sun = AutoPick(AutoRule.NEXT_EVENT)
        sun.keep(3_600.0, 40_000.0)
        assertFalse("the sun has one way", sun.startsAnew(90_000.0, 40_000.0))
    }

    // Numbers that are missing.

    @Test
    fun aSideWithoutANumberGivesWayToTheOther() {
        for (rule in AutoRule.entries - AutoRule.POI_FIRST) {
            val pick = AutoPick(rule)
            assertEquals("$rule, none yet", Side.FIRST, pick.show(null, null))
            assertEquals("$rule, the second alone", Side.SECOND, pick.show(null, 5.0))
            assertEquals("$rule, it is not remembered", Side.FIRST, pick.show(null, null))
            assertEquals("$rule, the first alone", Side.FIRST, pick.show(900.0, null))
        }
        val pick = climb()
        pick.show(0.0, 300.0)
        assertEquals("the last side stays", Side.SECOND, pick.show(null, null))
    }

    /** The way to a POI is not judged by its numbers: [NextStop] asks the route. */
    @Test
    fun theRuleOfThePoisIsNoneOfThese() {
        assertThrows(IllegalArgumentException::class.java) { AutoPick(AutoRule.POI_FIRST) }
    }

    // The next event of the sun.

    @Test
    fun theEventThatComesFirstShows() {
        val sun = AutoPick(AutoRule.NEXT_EVENT)
        assertEquals("by day", Side.FIRST, sun.show(3_600.0, 40_000.0))
        assertEquals("at night", Side.SECOND, sun.show(50_000.0, 7_200.0))
        assertEquals("the sunset is over", Side.SECOND, sun.show(-60.0, 40_000.0))
        assertEquals("the sunrise is over", Side.FIRST, sun.show(40_000.0, -60.0))
        assertEquals("at the very second", Side.SECOND, sun.show(0.0, 40_000.0))
    }

    /**
     * An event that is over comes again a day later: this morning's sunrise is the next one in
     * the evening, also beside tomorrow's sunset.
     */
    @Test
    fun anEventThatIsOverCountsAsTomorrows() {
        val sun = AutoPick(AutoRule.NEXT_EVENT)
        assertEquals("tomorrow's sunset", Side.SECOND, sun.show(70_000.0, -44_000.0))
        assertEquals("both are today's", Side.SECOND, sun.show(-5.0, -44_000.0))
        assertEquals("after the sunrise", Side.FIRST, sun.show(-44_000.0, -5.0))
        assertEquals("of the day before", Side.SECOND, sun.show(70_000.0, -130_400.0))
    }

    /** The number that shows is the one that was compared. What is still to come stays as it is. */
    @Test
    fun anEventThatIsOverIsReadAsTomorrows() {
        val row = ValueTableGen.rows.single { it.id == ValueIds.TIME_TO_SUNRISE }
        val over = Reading.Live(-44_000_000.0)
        val next = Reading.Live(42_400_000.0)
        assertEquals(next, AutoPick.coming(row, over, -44_000.0))
        val gone = Reading.NoData(Why.IDLE)
        val held = Reading.Held(over, gone, null)
        assertEquals(held.copy(last = next), AutoPick.coming(row, held, -44_000.0))
        assertEquals(next, AutoPick.coming(row, next, 42_400.0))
    }

    // The number of a reading.

    /** A clock counts from now, a length of time and a height as they are, in the base unit. */
    @Test
    fun aReadingGivesItsNumberInTheBaseUnit() {
        val now = 1_796_617_770_000L
        val at = Reading.Live(now + 90_000.0)
        assertEquals(90.0, number(ValueIds.SUNSET, at, now)!!, 0.001)
        val left = Reading.Live(2_400_000.0)
        assertEquals(2_400.0, number(ValueIds.TIME_TO_SUNSET, left, now)!!, 0.0)
        assertEquals(640.0, number(ValueIds.DESCENT_REMAINING, Reading.Live(640.0), now)!!, 0.0)
    }

    /** A kept number counts, for it is what the field shows. No number is none. */
    @Test
    fun aKeptReadingCountsWithItsLastNumber() {
        val last = Reading.Live(640.0)
        val gone = Reading.NoData(Why.IDLE)
        fun of(reading: Reading) = number(ValueIds.DESCENT_REMAINING, reading, 0)
        assertEquals(640.0, of(Reading.Held(last, gone, null))!!, 0.0)
        val none = listOf(
            gone, Reading.Stopped(gone), Reading.Searching, Reading.NoSensor,
            Reading.Live(Double.NaN),
        )
        for (reading in none) assertNull("$reading", of(reading))
    }

    private fun number(id: ValueId, reading: Reading, now: Long): Double? =
        AutoPick.number(ValueTableGen.rows.single { it.id == id }, reading, now)

    private fun climb() = AutoPick(AutoRule.CLIMB_FIRST)

    /** The side for two numbers, and it shows. */
    private fun AutoPick.show(first: Double?, second: Double?): Side =
        side(first, second).also { keep(first, second) }
}

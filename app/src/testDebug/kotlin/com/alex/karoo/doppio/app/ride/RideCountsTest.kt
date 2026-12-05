package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.model.Slot
import org.junit.Assert.assertEquals
import org.junit.Test

/** The counts of the ride log, through the part of `FileRideLog` that takes no `Context`. */
class RideCountsTest {
    @Test
    fun everyCounterIsCountedPerSlot() {
        val counts = RideCounts()
        Counter.entries.forEachIndexed { i, c -> repeat(i + 1) { counts.count(Slot(1), c) } }
        counts.count(Slot(2), Counter.FRAME)
        assertEquals(
            listOf(
                "counters slot=1 FRAME=1 SEND_FAILED=2 SAFE_PLAN=3 BLANK=4 RESUBSCRIBE=5 " +
                    "CELL_APPROX=6 TOO_SOON=7",
                "counters slot=2 FRAME=1",
            ),
            counts.lines(),
        )
    }

    @Test
    fun theCountsOfNoSlotAreKeptApartAndComeLast() {
        val counts = RideCounts()
        counts.count(null, Counter.RESUBSCRIBE)
        counts.count(null, Counter.RESUBSCRIBE)
        counts.count(Slot(10), Counter.FRAME)
        counts.count(Slot(3), Counter.RESUBSCRIBE)
        assertEquals(
            listOf(
                "counters slot=3 RESUBSCRIBE=1",
                "counters slot=10 FRAME=1",
                "counters slot=- RESUBSCRIBE=2",
            ),
            counts.lines(),
        )
    }

    @Test
    fun onlyTheNonZeroCountersInCounterOrder() {
        val counts = RideCounts()
        counts.count(Slot(4), Counter.TOO_SOON)
        counts.count(Slot(4), Counter.FRAME)
        counts.count(Slot(4), Counter.TOO_SOON)
        assertEquals(listOf("counters slot=4 FRAME=1 TOO_SOON=2"), counts.lines())
    }

    @Test
    fun aSlotThatDidNotChangeGetsNoLineAndTotalsAddUp() {
        val counts = RideCounts()
        counts.count(Slot(1), Counter.FRAME)
        counts.count(Slot(2), Counter.FRAME)
        counts.lines()
        assertEquals(emptyList<String>(), counts.lines())

        counts.count(Slot(2), Counter.FRAME)
        assertEquals(listOf("counters slot=2 FRAME=2"), counts.lines())
    }
}

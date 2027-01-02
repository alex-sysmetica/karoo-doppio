package com.alex.karoo.doppio.app.core.values

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * One stream sample after another: the gap of a live reading, the last number of a kept value,
 * and what stays of "had a number this ride".
 */
class HoldTest {
    private val hold = Hold()
    private val t = 1_000_000L
    private val live = Reading.Live(251.0)
    private val point = StreamSample.Streaming(mapOf(KEY to 251.0))
    private val noKey = StreamSample.Streaming(mapOf("another" to 1.0))

    /** Each sample without a number, with what the stream says by it. */
    private val gaps = mapOf(
        StreamSample.Searching to Reading.Searching,
        StreamSample.Idle to Reading.NoData(Why.IDLE),
        StreamSample.Lost to Reading.NoData(Why.IDLE),
        noKey to Reading.NoData(Why.NO_KEY),
        StreamSample.NotAvailable to Reading.NoSensor,
    )

    /** The samples a live reading is held over. */
    private val blips = gaps - StreamSample.NotAvailable

    @Test
    fun aPointWithTheKeyIsLiveAfterAnything() {
        val before = listOf(
            NOT_YET, Reading.Searching, Reading.NoSensor, Reading.NoData(Why.IDLE), live,
            Reading.Held(Reading.Live(1.0), Reading.Searching, t + 1),
            Reading.Held(Reading.Live(1.0), Reading.Searching, null),
            Reading.Stopped(Reading.NoSensor),
        )
        for (prev in before) {
            assertEquals("after $prev", live, hold.next(prev, point, KEY, t))
        }
    }

    /** A rider who coasts makes 0 W, and a descent is a number below zero. */
    @Test
    fun zeroAndANumberBelowZeroAreNumbers() {
        for (number in listOf(0.0, -6.5)) {
            val sample = StreamSample.Streaming(mapOf(KEY to number))
            assertEquals(Reading.Live(number), hold.next(NOT_YET, sample, KEY, t))
            assertEquals(Reading.Live(number), hold.next(live, sample, KEY, t))
        }
        val first = StreamSample.Streaming(mapOf(KEY to 0.0, EXTRA to 0.0))
        assertEquals(Reading.Live(0.0, extra = 0.0), hold.next(NOT_YET, first, KEY, t, EXTRA))
    }

    /** The Karoo ends a speed's points when the rider stands: that is 0, whatever came before. */
    @Test
    fun anIdleStreamOfAValueThatRestsAtZeroIsZero() {
        val before = listOf(
            NOT_YET, Reading.Searching, Reading.NoSensor, live, Reading.Live(0.0),
            Reading.Held(live, Reading.Searching, t + 1), Reading.Stopped(Reading.Searching),
        )
        for (prev in before) {
            val zero = hold.next(prev, StreamSample.Idle, KEY, t, restsAtZero = true)
            assertEquals("after $prev", Reading.Live(0.0), zero)
            assertNull(hold.deadline(zero))
        }
    }

    /** Only the Karoo's own word is 0: a stream that broke off says nothing about the speed. */
    @Test
    fun everyOtherGapOfAValueThatRestsAtZeroIsAGap() {
        for ((sample, now) in gaps - StreamSample.Idle) {
            val first = hold.next(NOT_YET, sample, KEY, t, restsAtZero = true)
            assertEquals("$sample first", now, first)
            assertEquals(
                "$sample after a number",
                hold.next(live, sample, KEY, t),
                hold.next(live, sample, KEY, t, restsAtZero = true),
            )
        }
        assertEquals(live, hold.next(Reading.Live(0.0), point, KEY, t, restsAtZero = true))
    }

    @Test
    fun aValueThatNeverHadANumberSaysWhatTheStreamSays() {
        for ((sample, now) in gaps) {
            assertEquals("$sample", now, hold.next(NOT_YET, sample, KEY, t))
            assertEquals("$sample", now, hold.next(Reading.NoSensor, sample, KEY, t))
            assertEquals("$sample", now, hold.next(NOT_YET, sample, KEY, t, keepsLast = true))
        }
    }

    @Test
    fun aGapOfALiveReadingIsHeldForSixtySeconds() {
        assertEquals(60 * SECOND, Hold.HOLD_MS)
        for ((sample, now) in blips) {
            val held = hold.next(live, sample, KEY, t)
            assertEquals("$sample", Reading.Held(live, now, t + 60 * SECOND), held)
            assertEquals("$sample at 59 s", held, hold.next(held, sample, KEY, t + 59 * SECOND))
            val stopped = Reading.Stopped(now)
            val end = t + 60 * SECOND
            assertEquals("$sample just before", held, hold.next(held, sample, KEY, end - 1))
            assertEquals("$sample at 60 s", stopped, hold.next(held, sample, KEY, end))
            assertEquals("$sample at 61 s", stopped, hold.next(held, sample, KEY, t + 61 * SECOND))
        }
    }

    @Test
    fun aLaterSampleInTheGapChangesWhatTheStreamSaysNotTheDeadline() {
        val held = hold.next(live, StreamSample.Searching, KEY, t)
        val later = hold.next(held, StreamSample.Idle, KEY, t + 30 * SECOND)
        assertEquals(Reading.Held(live, Reading.NoData(Why.IDLE), t + 60 * SECOND), later)
        assertEquals(
            Reading.Stopped(Reading.NoData(Why.IDLE)),
            hold.next(later, StreamSample.Idle, KEY, t + 60 * SECOND),
        )
    }

    /** The stream says the value is not there, so there is no blip to wait for. */
    @Test
    fun notAvailableAfterALiveValueStopsAtOnce() {
        val stopped = Reading.Stopped(Reading.NoSensor)
        assertEquals(stopped, hold.next(live, StreamSample.NotAvailable, KEY, t))
        val held = hold.next(live, StreamSample.Searching, KEY, t)
        assertEquals(stopped, hold.next(held, StreamSample.NotAvailable, KEY, t + 1))
        // What comes after it starts no new hold, though the old one would still run.
        for ((sample, now) in blips) {
            val after = hold.next(stopped, sample, KEY, t + 2)
            assertEquals("$sample", Reading.Stopped(now), after)
        }
    }

    @Test
    fun notAvailableBeforeAnyLiveValueIsNoSensor() {
        assertEquals(Reading.NoSensor, hold.next(NOT_YET, StreamSample.NotAvailable, KEY, t))
    }

    @Test
    fun aStoppedReadingStaysStoppedAndSaysWhatTheStreamSays() {
        val stopped = Reading.Stopped(Reading.Searching)
        for ((sample, now) in gaps) {
            assertEquals("$sample", Reading.Stopped(now), hold.next(stopped, sample, KEY, t))
        }
    }

    @Test
    fun aKeptValueIsHeldForTheRideWhateverEndsItsData() {
        val day = 24 * 3_600 * SECOND
        for ((sample, now) in gaps) {
            val held = hold.next(live, sample, KEY, t, keepsLast = true)
            assertEquals("$sample", Reading.Held(live, now, untilMs = null), held)
            val later = hold.next(held, sample, KEY, t + day, keepsLast = true)
            assertEquals("$sample a day later", held, later)
        }
    }

    @Test
    fun aLaterSampleInTheGapOfAKeptValueChangesOnlyWhatTheStreamSays() {
        for ((sample, now) in gaps) {
            val held = hold.next(live, StreamSample.Searching, KEY, t, keepsLast = true)
            val later = hold.next(held, sample, KEY, t + 1, keepsLast = true)
            assertEquals("$sample", Reading.Held(live, now, untilMs = null), later)
        }
    }

    @Test
    fun aNewGapOfAKeptValueHoldsTheNewNumber() {
        val held = hold.next(live, StreamSample.Searching, KEY, t, keepsLast = true)
        val again = StreamSample.Streaming(mapOf(KEY to 260.0))
        val next = hold.next(held, again, KEY, t + 1, keepsLast = true)
        assertEquals(
            Reading.Held(Reading.Live(260.0), Reading.Searching, untilMs = null),
            hold.next(next, StreamSample.Searching, KEY, t + 2, keepsLast = true),
        )
    }

    /** The caller starts again from `NoData(NOT_YET)` when the ride goes idle. */
    @Test
    fun hadANumberThisRideSurvivesTheGapAndEndsWithTheRide() {
        val held = hold.next(live, StreamSample.Searching, KEY, t)
        val stopped = hold.next(held, StreamSample.Searching, KEY, t + 60 * SECOND)
        val hours = hold.next(stopped, StreamSample.Searching, KEY, t + 9_000 * SECOND)
        assertEquals(Reading.Stopped(Reading.Searching), hours)
        for (keepsLast in listOf(false, true)) {
            assertEquals(
                "keepsLast $keepsLast",
                Reading.Searching,
                hold.next(NOT_YET, StreamSample.Searching, KEY, t, keepsLast = keepsLast),
            )
        }
    }

    @Test
    fun aPairNeedsBothKeysAndGivesTheTotal() {
        val both = StreamSample.Streaming(mapOf(KEY to 4.0, EXTRA to 8.0))
        assertEquals(Reading.Live(4.0, extra = 8.0), hold.next(NOT_YET, both, KEY, t, EXTRA))
        assertEquals("no extraKey", Reading.Live(4.0), hold.next(NOT_YET, both, KEY, t))
        for (one in listOf(mapOf(KEY to 4.0), mapOf(EXTRA to 8.0))) {
            assertEquals(
                "$one",
                Reading.NoData(Why.NO_KEY),
                hold.next(NOT_YET, StreamSample.Streaming(one), KEY, t, EXTRA),
            )
        }
    }

    /** The interval reads 4/8, so a last number without its total would be none. */
    @Test
    fun theLastNumberOfAPairKeepsItsTotal() {
        val pair = Reading.Live(4.0, extra = 8.0)
        val noTotal = StreamSample.Streaming(mapOf(KEY to 5.0))
        for (keepsLast in listOf(false, true)) {
            val until = if (keepsLast) null else t + 60 * SECOND
            val held = hold.next(pair, noTotal, KEY, t, EXTRA, keepsLast)
            assertEquals(Reading.Held(pair, Reading.NoData(Why.NO_KEY), until), held)
            val later = hold.next(held, StreamSample.Searching, KEY, t + 1, EXTRA, keepsLast)
            assertEquals(Reading.Held(pair, Reading.Searching, until), later)
        }
    }

    /** A total that comes and goes: with it and without it the number is live. */
    @Test
    fun aPairThatDoesNotNeedItsTotalIsANumberAloneWithoutIt() {
        fun next(prev: Reading, vararg values: Pair<String, Double>) = hold.next(
            prev, StreamSample.Streaming(mapOf(*values)), KEY, t, EXTRA, keepsLast = true,
            needsExtra = false,
        )
        val ofTotal = next(NOT_YET, KEY to 2.0, EXTRA to 9.0)
        assertEquals(Reading.Live(2.0, extra = 9.0), ofTotal)
        assertEquals(Reading.Live(2.0), next(ofTotal, KEY to 2.0))
        assertEquals(Reading.Live(3.0), next(ofTotal, KEY to 3.0, EXTRA to Double.NaN))
        val noNumber = Reading.NoData(Why.NO_KEY)
        assertEquals(noNumber, next(NOT_YET, EXTRA to 9.0))
        val held = Reading.Held(Reading.Live(2.0, extra = 9.0), noNumber, untilMs = null)
        assertEquals(held, next(ofTotal, EXTRA to 9.0))
    }

    @Test
    fun withoutAKeyToReadEveryPointIsOneWithoutTheKey() {
        assertEquals(Reading.NoData(Why.NO_KEY), hold.next(NOT_YET, point, null, t))
    }

    @Test
    fun aNumberThatIsNotFiniteIsNoNumber() {
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val alone = StreamSample.Streaming(mapOf(KEY to bad))
            assertEquals("$bad", Reading.NoData(Why.NO_KEY), hold.next(NOT_YET, alone, KEY, t))
            val total = StreamSample.Streaming(mapOf(KEY to 4.0, EXTRA to bad))
            assertEquals(
                "the total $bad",
                Reading.NoData(Why.NO_KEY),
                hold.next(NOT_YET, total, KEY, t, EXTRA),
            )
        }
    }

    /**
     * The Karoo's "none yet" of Normalized Power: no number, and the end of the last one, also of
     * a kept one, as on a new lap. A real 0 is a number.
     */
    @Test
    fun aPointThatSaysNoneYetHasNoNumberAndEndsTheLastOne() {
        val none = StreamSample.Streaming(mapOf(KEY to Double.MIN_VALUE))
        val noNumber = Reading.NoData(Why.NO_KEY)
        val held = Reading.Held(live, Reading.Searching, untilMs = null)
        for (before in listOf(NOT_YET, live, held, Reading.Stopped(Reading.Searching))) {
            for (keepsLast in listOf(false, true)) {
                val now = hold.next(before, none, KEY, t, keepsLast = keepsLast)
                assertEquals("$before keepsLast=$keepsLast", noNumber, now)
            }
        }
        val zero = StreamSample.Streaming(mapOf(KEY to 0.0))
        assertEquals(Reading.Live(0.0), hold.next(noNumber, zero, KEY, t))
        val number = StreamSample.Streaming(mapOf(KEY to 180.5))
        assertEquals(Reading.Live(180.5), hold.next(noNumber, number, KEY, t, keepsLast = true))
    }

    @Test
    fun onlyTheHoldOfALiveReadingHasADeadline() {
        val held = hold.next(live, StreamSample.Searching, KEY, t)
        assertEquals(t + 60 * SECOND, hold.deadline(held))
        val kept = hold.next(live, StreamSample.Searching, KEY, t, keepsLast = true)
        assertNull(hold.deadline(kept))
        val others = listOf(NOT_YET, live, Reading.NoSensor, Reading.Stopped(Reading.Searching))
        for (other in others) assertNull("$other", hold.deadline(other))
    }

    @Test
    fun theHoldCanBeShorter() {
        val short = Hold(holdMs = 5)
        val held = short.next(live, StreamSample.Idle, KEY, t)
        assertEquals(t + 5, short.deadline(held))
        val none = Hold(holdMs = 0).next(live, StreamSample.Idle, KEY, t)
        assertEquals(Reading.Stopped(Reading.NoData(Why.IDLE)), none)
    }

    private companion object {
        const val KEY = "value"
        const val EXTRA = "total"
        const val SECOND = 1_000L
        val NOT_YET = Reading.NoData(Why.NOT_YET)
    }
}

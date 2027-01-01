package com.alex.karoo.doppio.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PairRhythmTest {
    private val pair = PairRhythm(waitMs = 60, misses = 2, beatMs = 900)

    private fun main(at: Long) = pair.changed(at, main = true, second = false)

    private fun second(at: Long) = pair.changed(at, main = false, second = true)

    /** One beat at [at]: the main number, and the second one 20 ms after it. */
    private fun beat(at: Long) {
        main(at)
        pair.taken()
        second(at + 20)
        pair.taken()
    }

    @Test
    fun nothingWaitsBeforeTheTwoCameTogether() {
        assertEquals(0, pair.wait(0))
        main(0)
        assertEquals(0, pair.wait(0))
        pair.taken()
        second(5_000)
        assertEquals(0, pair.wait(5_000))
        assertFalse("no main number near it", pair.taken())
    }

    @Test
    fun aMainNumberWaitsForItsSecondAndNoLonger() {
        beat(0)
        main(1_000)
        assertEquals(60, pair.wait(1_000))
        assertEquals(1, pair.wait(1_059))
        second(1_030)
        assertEquals("both are there", 0, pair.wait(1_030))
        assertTrue(pair.taken())

        main(2_000)
        assertEquals("it did not come", 0, pair.wait(2_060))
    }

    /** The Karoo's two streams may overtake each other by a few ms. */
    @Test
    fun aSecondNumberThatIsEarlyWaitsForItsMainOne() {
        beat(0)
        second(1_000)
        assertEquals(60, pair.wait(1_000))
        main(1_005)
        assertEquals(0, pair.wait(1_005))
    }

    @Test
    fun aFurtherChangeDoesNotStartTheWaitAnew() {
        beat(0)
        main(1_000)
        main(1_040)
        assertEquals(20, pair.wait(1_040))
    }

    /** The main number stands for a while and its average goes on: that is its moment. */
    @Test
    fun aSecondNumberAloneIsInStepWhileTheMainOneStands() {
        beat(0)
        second(3_020)
        assertEquals(0, pair.wait(3_080))
        assertTrue(pair.taken())
    }

    /** As beside a maximum: it moves now and then, the main number each second. */
    @Test
    fun aSecondNumberThatStaysAwayIsNotWaitedFor() {
        beat(0)
        for (at in listOf(1_000L, 2_000L)) {
            main(at)
            assertEquals("$at", 60, pair.wait(at))
            pair.taken()
        }
        main(3_000)
        assertEquals(0, pair.wait(3_000))
        pair.taken()
        second(3_020)
        pair.taken()
        main(4_000)
        assertEquals("together again", 60, pair.wait(4_000))
    }

    /** As beside a running time: it comes in the middle of the other one's beat. */
    @Test
    fun aSecondNumberWithABeatOfItsOwnIsNoPair() {
        beat(0)
        main(1_000)
        pair.taken()
        second(1_400)
        assertEquals(0, pair.wait(1_400))
        assertFalse("a frame now would hold the next main number back", pair.taken())
        main(2_000)
        assertEquals(0, pair.wait(2_000))
    }

    /** A main number that changes nothing to see still tells where the beat is. */
    @Test
    fun aMainNumberIsAlwaysInStep() {
        main(0)
        assertTrue(pair.taken())
        assertFalse("nothing came since", pair.taken())
    }

    @Test
    fun nothingChangedIsNoNews() {
        beat(0)
        pair.changed(1_000, main = false, second = false)
        assertEquals(0, pair.wait(1_000))
        assertFalse(pair.taken())
    }
}

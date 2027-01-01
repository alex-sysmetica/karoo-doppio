package com.alex.karoo.doppio.kit

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SendRhythmTest {
    private val rhythm = SendRhythm(gapMs = 900, idleMs = 4_000, secondWaitMs = 1_500)

    @Test
    fun beforeTheFirstFrameItWaitsForAChange() {
        assertEquals(NextSend.OnChange, rhythm.next(0, Change.NOTHING))
        assertEquals(NextSend.OnChange, rhythm.next(60_000, Change.NOTHING))
    }

    @Test
    fun theFirstFrameGoesAtOnceWhateverChanged() {
        for (change in Change.entries - Change.NOTHING) {
            val fresh = SendRhythm(gapMs = 900, idleMs = 4_000, secondWaitMs = 1_500)
            assertEquals("$change", NextSend.Now, fresh.next(7, change))
        }
    }

    @Test
    fun aChangeWaitsOutTheGapAndNoLonger() {
        for (change in listOf(Change.MAIN_VALUE, Change.LOOK)) {
            rhythm.sent(10_000)
            assertEquals(NextSend.After(900), rhythm.next(10_000, change))
            assertEquals(NextSend.After(1), rhythm.next(10_899, change))
            assertEquals(NextSend.Now, rhythm.next(10_900, change))
            assertEquals(NextSend.Now, rhythm.next(13_000, change))
        }
    }

    @Test
    fun aFrameThatStandsIsSentAgainAtTheIdleTime() {
        rhythm.sent(10_000)
        assertEquals(NextSend.After(4_000), rhythm.next(10_000, Change.NOTHING))
        assertEquals(NextSend.After(1), rhythm.next(13_999, Change.NOTHING))
        assertEquals(NextSend.Now, rhythm.next(14_000, Change.NOTHING))
        rhythm.sent(14_000)
        assertEquals(NextSend.After(4_000), rhythm.next(14_000, Change.NOTHING))
    }

    @Test
    fun aSecondValueAloneWaitsFromTheMomentItChanged() {
        rhythm.sent(10_000)
        assertEquals(NextSend.After(1_500), rhythm.next(12_000, Change.SECOND_VALUE))
        // Asked again, as after each further change: the wait goes on, it does not start anew.
        assertEquals(NextSend.After(500), rhythm.next(13_000, Change.SECOND_VALUE))
        assertEquals(NextSend.Now, rhythm.next(13_500, Change.SECOND_VALUE))
    }

    @Test
    fun aSecondValueInStepGoesAtOnceWhereTheGapLetsIt() {
        rhythm.sent(10_000)
        assertEquals(NextSend.Now, rhythm.next(10_900, Change.SECOND_IN_STEP))
    }

    /** After the gap its frame would hold back the next main value, which takes it along. */
    @Test
    fun aSecondValueInStepInsideTheGapGoesWithTheNextMainValue() {
        rhythm.sent(10_000)
        assertEquals(NextSend.After(2_370), rhythm.next(10_030, Change.SECOND_IN_STEP))
        assertEquals(NextSend.Now, rhythm.next(11_040, Change.MAIN_VALUE))
        // None comes: it does not wait for ever.
        rhythm.sent(11_040)
        assertEquals(NextSend.After(2_370), rhythm.next(11_070, Change.SECOND_IN_STEP))
        assertEquals(NextSend.Now, rhythm.next(13_440, Change.SECOND_IN_STEP))
    }

    @Test
    fun aMainValueTakesAWaitingSecondAlong() {
        rhythm.sent(10_000)
        assertEquals(NextSend.After(1_500), rhythm.next(12_000, Change.SECOND_VALUE))
        assertEquals(NextSend.Now, rhythm.next(12_100, Change.MAIN_VALUE))
    }

    @Test
    fun theWaitStartsAnewAfterASendAndAfterTheChangeWentAway() {
        rhythm.sent(10_000)
        rhythm.next(11_000, Change.SECOND_VALUE)
        rhythm.next(11_500, Change.NOTHING)
        assertEquals(NextSend.After(1_500), rhythm.next(12_000, Change.SECOND_VALUE))
        rhythm.sent(12_100)
        assertEquals(NextSend.After(1_500), rhythm.next(12_200, Change.SECOND_VALUE))
    }

    @Test
    fun aShortSecondWaitStillKeepsTheGap() {
        val quick = SendRhythm(gapMs = 900, idleMs = 4_000, secondWaitMs = 0)
        quick.sent(10_000)
        assertEquals(NextSend.After(700), quick.next(10_200, Change.SECOND_VALUE))
        assertEquals(NextSend.Now, quick.next(10_900, Change.SECOND_VALUE))
    }

    /** Whatever changes and whenever it is asked, two sends keep the gap and none is forgotten. */
    @Test
    fun aLongRunKeepsTheGapAndTheIdleTime() {
        val random = Random(152)
        var now = 0L
        var last = 0L
        rhythm.sent(now)
        repeat(5_000) {
            now += random.nextLong(0, 400)
            when (val next = rhythm.next(now, Change.entries.random(random))) {
                NextSend.Now -> {
                    assertTrue("${now - last} ms apart", now - last >= 900)
                    rhythm.sent(now)
                    last = now
                }
                is NextSend.After -> assertTrue("waits ${next.ms}", next.ms in 1..4_000)
                NextSend.OnChange -> throw AssertionError("a frame stands: it is sent again")
            }
        }
        assertTrue(last > 0)
    }
}

package com.alex.karoo.doppio.app.ride

import android.os.RemoteException
import com.alex.karoo.doppio.app.core.model.BellVolume
import io.hammerhead.karooext.models.KarooEffect
import io.hammerhead.karooext.models.PlayBeepPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bell of On tap (KE-167): one tap is one ring, and a ring that cannot go out is lost. */
class BellTest {
    private val log = RecordingLog()

    @Test
    fun oneTapSendsOneBell() {
        val sent = mutableListOf<KarooEffect>()
        Bell.ring(3, { sent.add(it) }, log)
        assertEquals(listOf<KarooEffect>(Bell.pattern(3)), sent)
        assertTrue(log.lines.isEmpty())
    }

    @Test
    fun withoutAConnectionTheRingIsLostAndLogged() {
        var asked = 0
        Bell.ring(3, { asked++; false }, log)
        assertEquals(1, asked)
        assertEquals(listOf("W bell.lost: no connection"), log.lines)
    }

    /** The Karoo's system process died before the link noticed: the tap must not end Doppio. */
    @Test
    fun aDeadKarooProcessIsLoggedNotThrown() {
        Bell.ring(3, { throw RemoteException() }, log)
        assertEquals(listOf("W bell.lost: RemoteException"), log.lines)
    }

    /** Short enough to be over before a second tap, and it ends with a sound, not a rest. */
    @Test
    fun everyBellIsShortAndStartsAndEndsWithASound() {
        for (volume in BellVolume.STEPS) {
            val tones = Bell.pattern(volume).tones
            assertTrue("$volume", tones.sumOf { it.durationMs } <= 900)
            assertTrue("$volume", tones.first().frequency != null && tones.last().frequency != null)
        }
    }

    /** The beeper has no volume: a louder step is one that rings longer and no lower (KE-196). */
    @Test
    fun eachStepRingsLongerAndNoLowerThanTheOneBefore() {
        val bells = BellVolume.STEPS.map { step ->
            Bell.pattern(step).tones.filter { it.frequency != null }
        }
        bells.zipWithNext { quiet, loud ->
            assertTrue(loud.sumOf { it.durationMs } > quiet.sumOf { it.durationMs })
            assertTrue(loud.maxOf { it.frequency!! } >= quiet.maxOf { it.frequency!! })
        }
        assertEquals(8, bells.toSet().size)
    }

    /** One ring at every step, the loudest too: a major chord going up, its last note long. */
    @Test
    fun everyBellIsOneChime() {
        for (volume in BellVolume.STEPS) {
            val tones = Bell.pattern(volume).tones
            assertEquals("$volume", 3, tones.size)
            val (low, middle, high) = tones
            assertEquals("$volume", low.frequency!! * 5, middle.frequency!! * 4)
            assertEquals("$volume", low.frequency!! * 6, high.frequency!! * 4)
            assertTrue("$volume", high.durationMs > low.durationMs + middle.durationMs)
        }
    }

    /** Steps 7 and 8 are step 6 with a longer last note: no slower start and no higher pitch. */
    @Test
    fun theLoudestStepsHoldOnlyTheLastNoteLonger() {
        val six = Bell.pattern(6).tones
        for (volume in 7..8) {
            val tones = Bell.pattern(volume).tones
            assertEquals("$volume", six.dropLast(1), tones.dropLast(1))
            assertEquals("$volume", six.last().frequency, tones.last().frequency)
        }
    }

    /** The bell of 1.0.0 ended on 2800 Hz for 280 ms: the default ends higher and longer. */
    @Test
    fun theDefaultIsLouderThanTheFirstBell() {
        val last = Bell.pattern(BellVolume.DEFAULT).tones.last()
        assertTrue(last.frequency!! > 2_800)
        assertTrue(last.durationMs > 280)
    }

    /** A volume no build offers, from an old or a damaged intent, still rings. */
    @Test
    fun aVolumeOutOfRangeRingsTheNearestStep() {
        assertEquals(Bell.pattern(1), Bell.pattern(0))
        assertEquals(Bell.pattern(8), Bell.pattern(99))
    }
}

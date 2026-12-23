package com.alex.karoo.doppio.app.ride

import android.os.RemoteException
import io.hammerhead.karooext.models.KarooEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bell of On tap (KE-167): one tap is one ring, and a ring that cannot go out is lost. */
class BellTest {
    private val log = RecordingLog()

    @Test
    fun oneTapSendsOneBell() {
        val sent = mutableListOf<KarooEffect>()
        Bell.ring({ sent.add(it) }, log)
        assertEquals(listOf<KarooEffect>(Bell.PATTERN), sent)
        assertTrue(log.lines.isEmpty())
    }

    @Test
    fun withoutAConnectionTheRingIsLostAndLogged() {
        var asked = 0
        Bell.ring({ asked++; false }, log)
        assertEquals(1, asked)
        assertEquals(listOf("W bell.lost: no connection"), log.lines)
    }

    /** The Karoo's system process died before the link noticed: the tap must not end Doppio. */
    @Test
    fun aDeadKarooProcessIsLoggedNotThrown() {
        Bell.ring({ throw RemoteException() }, log)
        assertEquals(listOf("W bell.lost: RemoteException"), log.lines)
    }

    /** Short enough to be over before a second tap, and it ends with a sound, not a rest. */
    @Test
    fun theBellIsShortAndStartsAndEndsWithASound() {
        val tones = Bell.PATTERN.tones
        assertTrue(tones.sumOf { it.durationMs } <= 600)
        assertTrue(tones.first().frequency != null && tones.last().frequency != null)
    }
}

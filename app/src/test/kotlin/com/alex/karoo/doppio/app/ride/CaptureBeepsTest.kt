package com.alex.karoo.doppio.app.ride

import android.os.RemoteException
import com.alex.karoo.doppio.app.capture.CaptureSound
import io.hammerhead.karooext.models.KarooEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The beeps of a capture (KE-216): short, unlike each other, and lost rather than late. */
class CaptureBeepsTest {
    private val log = RecordingLog()

    @Test
    fun eachSoundIsOneShortBeepOfItsOwn() {
        val sent = mutableListOf<KarooEffect>()
        for (sound in CaptureSound.entries) CaptureBeeps.play(sound, { sent.add(it) }, log)
        assertEquals(CaptureSound.entries.map(CaptureBeeps::pattern), sent)
        assertNotEquals(sent[0], sent[1])
        for (sound in CaptureSound.entries) {
            val ms = CaptureBeeps.pattern(sound).tones.sumOf { it.durationMs }
            assertTrue("$sound $ms", ms <= 200)
        }
        assertTrue(log.lines.isEmpty())
    }

    @Test
    fun aBeepThatCannotGoOutIsLoggedNotThrown() {
        CaptureBeeps.play(CaptureSound.SAVED, { false }, log)
        CaptureBeeps.play(CaptureSound.SAVED, { throw RemoteException() }, log)
        assertEquals(
            listOf("W beep.lost: no connection", "W beep.lost: RemoteException"), log.lines,
        )
    }
}

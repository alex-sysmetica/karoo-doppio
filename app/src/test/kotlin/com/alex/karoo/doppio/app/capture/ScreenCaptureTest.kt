package com.alex.karoo.doppio.app.capture

import com.alex.karoo.doppio.app.core.field.TapSign
import com.alex.karoo.doppio.app.core.model.VideoLength
import com.alex.karoo.doppio.app.ride.RecordingLog
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One screenshot and one video at a time, and what the fields show and the Karoo beeps (KE-216). */
@OptIn(ExperimentalCoroutinesApi::class)
class ScreenCaptureTest {
    /** Takes [TAKES_MS] for a picture, and for a video as long as it is asked to. */
    private class FakeGrabber(private val scope: TestScope) : ScreenGrabber {
        override val direct = MutableStateFlow(true)
        override var asksEachTime = false
        var result = Grab.SAVED
        var prepared = 0
        var pictures = 0
        val videos = mutableListOf<Long>()
        val settled = mutableListOf<Long>()

        override suspend fun prepare() {
            prepared++
        }

        override suspend fun picture(settleMs: Long): Grab {
            pictures++
            settled += settleMs
            delay(settleMs + TAKES_MS)
            return result
        }

        override suspend fun video(
            settleMs: Long,
            started: () -> Unit,
            untilStop: suspend () -> Unit,
        ): Grab {
            settled += settleMs
            if (result == Grab.NOT_ALLOWED) return result
            delay(settleMs)
            val from = scope.currentTime
            started()
            untilStop()
            videos += scope.currentTime - from
            return result
        }
    }

    private class Rig(scope: TestScope) {
        val grabber = FakeGrabber(scope)
        val sounds = mutableListOf<CaptureSound>()
        val declined = MutableStateFlow(false)
        val capture = ScreenCapture(
            grabber,
            CoroutineScope(UnconfinedTestDispatcher(scope.testScheduler)),
            declined,
            sound = { sounds += it },
            log = RecordingLog(),
        )
        val camera get() = capture.state.value.signs.camera
        val video get() = capture.state.value.signs.video
    }

    private fun TestScope.advance(ms: Long) {
        testScheduler.advanceTimeBy(ms)
        testScheduler.runCurrent()
    }

    /** The tap that opened Android's question captures nothing: the next one does (KE-232). */
    @Test
    fun theTapThatAskedTheRiderCapturesNothing() = runTest {
        for (request in listOf(SHOT, CaptureRequest.video(5, beep = true))) {
            val rig = Rig(this)
            rig.capture.allowed(request, settleMs = 700)
            advance(60_000)
            assertEquals(1, rig.grabber.prepared)
            assertEquals(0, rig.grabber.pictures + rig.grabber.videos.size)
            assertEquals(emptyList<CaptureSound>(), rig.sounds)
            assertEquals(TapSign.NONE to TapSign.NONE, rig.camera to rig.video)
            rig.capture.tap(request)
            advance(60_000)
            assertEquals(1, rig.grabber.pictures + rig.grabber.videos.size)
        }
    }

    /** Else each capture would take two taps. */
    @Test
    fun aYesForOneCaptureIsUsedAtOnce() = runTest {
        val rig = Rig(this)
        rig.grabber.asksEachTime = true
        rig.capture.allowed(SHOT, settleMs = 700)
        advance(60_000)
        assertEquals(listOf(700L), rig.grabber.settled)
        assertEquals(0, rig.grabber.prepared)
    }

    /** The app's own way to the question, from its warning. */
    @Test
    fun aYesInTheAppStartsNothing() = runTest {
        val rig = Rig(this)
        rig.capture.allowed(request = null, settleMs = 700)
        advance(60_000)
        assertEquals(0, rig.grabber.prepared + rig.grabber.pictures)
    }

    @Test
    fun aScreenshotEndsWithABeepAndATickForTwoSeconds() = runTest {
        val rig = Rig(this)
        rig.capture.tap(SHOT)
        assertEquals("nothing before it is saved", TapSign.NONE, rig.camera)
        advance(TAKES_MS)
        assertEquals(TapSign.DONE, rig.camera)
        assertEquals("the camcorder of another field stays", TapSign.NONE, rig.video)
        assertEquals(listOf(CaptureSound.SAVED), rig.sounds)
        advance(1_999)
        assertEquals(TapSign.DONE, rig.camera)
        advance(1)
        assertEquals(TapSign.NONE, rig.camera)
    }

    @Test
    fun aSecondTapWhileAPictureIsTakenDoesNothingAndOneAfterItTakesTheNext() = runTest {
        val rig = Rig(this)
        rig.capture.tap(SHOT)
        rig.capture.tap(SHOT)
        advance(TAKES_MS)
        assertEquals(1, rig.grabber.pictures)
        rig.capture.tap(SHOT)
        advance(TAKES_MS)
        assertEquals("the tick is no reason to wait", 2, rig.grabber.pictures)
        advance(1_999)
        assertEquals("the tick is the second one's", TapSign.DONE, rig.camera)
    }

    @Test
    fun aVideoIsAsLongAsItWasAskedFor() = runTest {
        for (seconds in VideoLength.SECONDS) {
            val rig = Rig(this)
            rig.capture.tap(CaptureRequest.video(seconds, beep = true))
            assertEquals(listOf(CaptureSound.START), rig.sounds)
            advance(seconds * 1_000L)
            assertEquals(listOf(seconds * 1_000L), rig.grabber.videos)
            assertEquals(listOf(CaptureSound.START, CaptureSound.SAVED), rig.sounds)
            assertEquals(TapSign.DONE, rig.video)
        }
    }

    @Test
    fun theDotIsASecondOnAndASecondOff() = runTest {
        val rig = Rig(this)
        rig.capture.tap(CaptureRequest.video(5, beep = false))
        val seen = (0 until 5).map { rig.video.also { advance(1_000) } }
        val on = TapSign.DOT
        val off = TapSign.NONE
        assertEquals(listOf(on, off, on, off, on), seen)
        assertEquals(TapSign.DONE, rig.video)
        advance(2_000)
        assertEquals(TapSign.NONE, rig.video)
        advance(5_000)
        assertEquals("it blinks no more", TapSign.NONE, rig.video)
        assertEquals(emptyList<CaptureSound>(), rig.sounds)
    }

    /** Whichever field and length the second tap is of. */
    @Test
    fun aSecondTapStopsAndSavesTheVideo() = runTest {
        val rig = Rig(this)
        rig.capture.tap(CaptureRequest.video(60, beep = true))
        advance(7_300)
        rig.capture.tap(CaptureRequest.video(5, beep = true))
        assertEquals(listOf(7_300L), rig.grabber.videos)
        assertEquals(TapSign.DONE, rig.video)
        rig.capture.tap(CaptureRequest.video(5, beep = true))
        advance(5_000)
        assertEquals("the third starts the next", listOf(7_300L, 5_000L), rig.grabber.videos)
    }

    @Test
    fun aVideoStoppedAtOnceIsASecondLong() = runTest {
        val rig = Rig(this)
        rig.capture.tap(CaptureRequest.video(30, beep = false))
        advance(100)
        rig.capture.tap(CaptureRequest.video(30, beep = false))
        rig.capture.tap(CaptureRequest.video(30, beep = false))
        advance(900)
        assertEquals(listOf(1_000L), rig.grabber.videos)
    }

    @Test
    fun aScreenshotMayBeTakenWhileAVideoIsRecorded() = runTest {
        val rig = Rig(this)
        rig.capture.tap(CaptureRequest.video(5, beep = false))
        advance(2_000)
        rig.capture.tap(SHOT)
        advance(TAKES_MS)
        assertEquals(TapSign.DONE, rig.camera)
        advance(3_000 - TAKES_MS)
        assertEquals(listOf(5_000L), rig.grabber.videos)
    }

    @Test
    fun aCaptureThatFailedMakesNoSoundAndNoTick() = runTest {
        for (result in listOf(Grab.NOT_ALLOWED, Grab.FAILED)) {
            val rig = Rig(this)
            rig.grabber.result = result
            rig.capture.tap(SHOT)
            advance(TAKES_MS)
            assertEquals(TapSign.NONE, rig.camera)
            assertTrue(rig.sounds.isEmpty())
            rig.capture.tap(CaptureRequest.video(5, beep = true))
            advance(5_000)
            assertEquals(TapSign.NONE, rig.video)
            assertFalse(CaptureSound.SAVED in rig.sounds)
            rig.grabber.result = Grab.SAVED
            rig.capture.tap(CaptureRequest.video(5, beep = true))
            advance(5_000)
            assertEquals("the next one works", TapSign.DONE, rig.video)
        }
    }

    @Test
    fun theStateTellsWhetherATapMayCaptureAtOnce() = runTest {
        val rig = Rig(this)
        assertTrue(rig.capture.state.value.direct)
        rig.grabber.direct.value = false
        assertFalse(rig.capture.state.value.direct)
        rig.capture.tap(SHOT, settleMs = 700)
        assertEquals(listOf(700L), rig.grabber.settled)
    }

    /** After a no both icons warn, and after a yes they are as before. */
    @Test
    fun theFieldsWarnUntilTheRiderAllowsACapture() = runTest {
        val rig = Rig(this)
        rig.declined.value = true
        assertEquals(TapSign.WARNING to TapSign.WARNING, rig.camera to rig.video)
        rig.declined.value = false
        assertEquals(TapSign.NONE to TapSign.NONE, rig.camera to rig.video)
        rig.capture.tap(SHOT)
        advance(TAKES_MS)
        assertEquals(TapSign.DONE, rig.camera)
    }

    /** Extras do not tell two pending intents apart: the code has to. */
    @Test
    fun noTwoRequestsShareACode() {
        val all = listOf(true, false).flatMap { beep ->
            VideoLength.SECONDS.map { CaptureRequest.video(it, beep) } +
                CaptureRequest.screenshot(beep)
        }
        assertEquals(all.size, all.map { it.requestCode }.toSet().size)
    }

    @Test
    fun aFileIsNamedByItsSecond() {
        val at = LocalDateTime.of(2026, 12, 20, 9, 4, 7)
        assertEquals(
            "Doppio_2026-12-20_09-04-07.png", CaptureFiles.nameOf(CaptureKind.SCREENSHOT, at),
        )
        assertEquals("Doppio_2026-12-20_09-04-07.mp4", CaptureFiles.nameOf(CaptureKind.VIDEO, at))
    }

    /** The list of captures (KE-238) reads the moment back from the name. */
    @Test
    fun aNameTellsItsMoment() {
        val at = LocalDateTime.of(2026, 12, 20, 9, 4, 7)
        for (kind in CaptureKind.entries) {
            assertEquals(at, CaptureFiles.timeOf(CaptureFiles.nameOf(kind, at)))
        }
        assertEquals("a second one", at, CaptureFiles.timeOf("Doppio_2026-12-20_09-04-07 (1).png"))
        for (other in listOf("", "Doppio_", "holiday.png", "Doppio_2026-13-40_09-04-07.png")) {
            assertNull(other, CaptureFiles.timeOf(other))
        }
    }

    private companion object {
        const val TAKES_MS = 300L
        val SHOT = CaptureRequest.screenshot(beep = true)
    }
}

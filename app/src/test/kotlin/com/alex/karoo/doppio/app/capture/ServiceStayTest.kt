package com.alex.karoo.doppio.app.capture

import com.alex.karoo.doppio.app.capture.ServiceStay.Companion.AFTER_MS
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** When the service of the captures ends (KE-232): with the ride, never in the way of a capture. */
@OptIn(ExperimentalCoroutinesApi::class)
class ServiceStayTest {
    /** When the service was ended. */
    private val ends = mutableListOf<Long>()

    private fun TestScope.stay() = ServiceStay(backgroundScope) { ends += testScheduler.currentTime }

    private fun TestScope.advance(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private fun TestScope.capture(stay: ServiceStay, ms: Long = 500) {
        stay.began()
        advance(ms)
        stay.ended()
    }

    @Test
    fun inARideItStaysToTheRidesEnd() = runTest {
        val stay = stay()
        stay.ride(on = true)
        capture(stay)
        advance(3 * 3_600_000)
        assertEquals(emptyList<Long>(), ends)
        stay.ride(on = false)
        assertEquals(listOf(testScheduler.currentTime), ends)
    }

    /** A picture of the ride page before the start, or after the end. */
    @Test
    fun withoutARideItEndsSoonAfterTheLastCapture() = runTest {
        val stay = stay()
        capture(stay)
        advance(AFTER_MS - 1)
        capture(stay)
        advance(AFTER_MS - 1)
        assertEquals(emptyList<Long>(), ends)
        advance(1)
        assertEquals(1, ends.size)
    }

    @Test
    fun aVideoOverTheRidesEndIsNotCutShort() = runTest {
        val stay = stay()
        stay.ride(on = true)
        stay.began()
        advance(10_000)
        stay.ride(on = false)
        advance(50_000)
        assertEquals(emptyList<Long>(), ends)
        stay.ended()
        advance(AFTER_MS)
        assertEquals(1, ends.size)
    }

    /** The one that ends first leaves the service to the other. */
    @Test
    fun ofAPictureInAVideoTheLastOneCounts() = runTest {
        val stay = stay()
        stay.began()
        capture(stay)
        advance(2 * AFTER_MS)
        assertEquals(emptyList<Long>(), ends)
        stay.ended()
        advance(AFTER_MS)
        assertEquals(1, ends.size)
    }

    @Test
    fun aRideThatStartsSoonAfterACaptureKeepsIt() = runTest {
        val stay = stay()
        capture(stay)
        advance(AFTER_MS / 2)
        stay.ride(on = true)
        advance(3_600_000)
        assertEquals(emptyList<Long>(), ends)
    }

    /** Android's question was open when the ride ended, and the yes came after it. */
    @Test
    fun aCaptureAfterTheRideDoesNotKeepIt() = runTest {
        val stay = stay()
        stay.ride(on = true)
        stay.ride(on = false)
        ends.clear()
        capture(stay)
        advance(AFTER_MS)
        assertEquals(1, ends.size)
    }
}

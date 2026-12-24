package com.alex.karoo.doppio.app.ride

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The display's state, with a word of Android that comes, comes late or never comes. */
@OptIn(ExperimentalCoroutinesApi::class)
class DisplayStateTest {
    private var lit = true
    private var asked = 0

    @Test
    fun aWordOfAndroidIsTakenAtOnce() = runTest {
        val display = display()
        val told = listen(display)
        lit = false
        display.read()
        runCurrent()
        lit = true
        display.read()
        runCurrent()
        assertEquals(listOf(true, false, true), told)
    }

    @Test
    fun aMissedWordThatTheDisplayIsOnHealsWithinASecond() = runTest {
        val display = display()
        val told = listen(display)
        lit = false
        display.read()
        advanceTimeBy(60_000)
        lit = true
        advanceTimeBy(1_001)
        assertEquals(listOf(true, false, true), told)
    }

    /** The service can start with the display off: the first answer is false then. */
    @Test
    fun aStartInTheDarkHealsToo() = runTest {
        lit = false
        val display = display()
        val told = listen(display)
        lit = true
        advanceTimeBy(1_001)
        assertEquals(listOf(false, true), told)
    }

    /** Two reads at once, on two threads: the older answer must not be the one that stays. */
    @Test
    fun anOldAnswerDoesNotOutliveANewerOne() = runTest {
        var during: (() -> Unit)? = null
        lateinit var display: DisplayState
        display = DisplayState(backgroundScope) {
            val answer = lit
            during?.also { during = null }?.invoke()
            answer
        }
        lit = false
        // The display comes on while the first read holds its answer, and is read again.
        during = {
            lit = true
            Thread { display.read() }.start()
            Thread.sleep(50)
        }
        display.read()
        val until = System.nanoTime() + 2_000_000_000
        while (!display.on.value && System.nanoTime() < until) Thread.sleep(5)
        assertTrue(display.on.value)
    }

    @Test
    fun nobodyAsksWhileTheDisplayIsOnOrNoFieldListens() = runTest {
        val display = display()
        val job = launch { display.on.collect {} }
        runCurrent()
        val lightAsks = asked
        advanceTimeBy(60_000)
        assertEquals(lightAsks, asked)

        job.cancel()
        lit = false
        display.read()
        runCurrent()
        val darkAsks = asked
        advanceTimeBy(60_000)
        assertEquals(darkAsks, asked)
    }

    private fun TestScope.display() = DisplayState(backgroundScope) {
        asked++
        lit
    }.also { it.read() }

    private fun TestScope.listen(display: DisplayState): List<Boolean> {
        val told = mutableListOf<Boolean>()
        backgroundScope.launch { display.on.collect { told += it } }
        runCurrent()
        return told
    }
}

package com.alex.karoo.doppio.ui.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a touch is and what it moves (KE-163), on a page of [LENGTH] px of scroll. */
class FingerTest {
    /** A page that goes along from 0 to [LENGTH], as the engine's does, and a clock by hand. */
    private class Page : Finger.Port {
        override var shown = 100
        override var goal = 100
        val log = mutableListOf<String>()
        var asked = false

        /** Where the fling is at each frame to come; empty: none runs. */
        val fling = ArrayDeque<Int>()

        /** What the app does while it handles an event: another page, say. */
        var onEvent: () -> Unit = {}

        override fun press(x: Int, y: Int) = event("press $x,$y")
        override fun dragStrip(start: Int, by: Int) = event("strip $start by $by")

        override fun dragPage(dy: Int): Boolean {
            event("page by $dy")
            val before = goal
            goal = (goal - dy).coerceIn(0, LENGTH)
            shown = goal
            return goal != before
        }

        /** Whether the page has something under a finger that rests, and a hold was asked for. */
        var holds = false
        var waits = false

        override fun hold(x: Int, y: Int): Boolean {
            if (holds) event("hold $x,$y")
            return holds
        }

        /** Whether there is something to lift under a finger that rests. */
        var lifts = false

        override fun lift(x: Int, y: Int): Boolean {
            if (lifts) event("lift $x,$y")
            return lifts
        }

        override fun carry(dx: Int) = event("carry $dx")
        override fun put(keep: Boolean) = event(if (keep) "put" else "put back")

        override fun askHold() {
            waits = true
        }

        override fun dropHold() {
            waits = false
        }

        override var swipes = false
        override fun swipe(dx: Int) = event("swipe $dx")
        override fun swiped(dx: Int, velocity: Int) = event("swiped $dx at $velocity")

        override fun askFrame() {
            asked = true
        }

        override fun dropFrame() {
            asked = false
        }

        override fun fling(from: Int, velocity: Int) = event("fling from $from at $velocity")
        override fun flung(): Int? = fling.removeFirstOrNull()
        override fun stopFling() = fling.clear()

        private fun event(what: String) {
            log += what
            onEvent()
        }
    }

    private val page = Page()
    private val finger = Finger(page, SLOP, SLOWEST)

    /** Runs the frame that was asked for. */
    private fun frame() {
        assertTrue("no frame was asked for", page.asked)
        page.asked = false
        finger.onFrame()
    }

    private fun down(y: Float = 400f, strip: Int? = null) = finger.down(200f, y, strip)
    private fun up(y: Float, x: Float = 200f, velocity: Int = 0) = finger.up(x, y) { velocity }

    /** A drag of 40 px up let go at 2,000 px a second, whose fling goes on to [frames]. */
    private fun flung(vararg frames: Int) {
        down()
        finger.move(200f, 360f)
        frame()
        up(360f, velocity = -2000)
        frames.forEach(page.fling::addLast)
        page.asked = true
        page.log.clear()
    }

    @Test
    fun aFingerThatRestsHoldsWhereThatMeansSomething() {
        page.holds = true
        down()
        assertTrue(page.waits)
        finger.onHold()
        up(400f)
        assertEquals("no tap after it", listOf("hold 200,400"), page.log)
    }

    @Test
    fun aRestingFingerIsATapWhereAHoldMeansNothing() {
        down()
        finger.onHold()
        up(400f)
        assertEquals(listOf("press 200,400"), page.log)
        down()
        finger.move(200f, 340f)
        assertFalse("a drag is no hold", page.waits)
    }

    @Test
    fun aFingerThatRestsLiftsAndCarries() {
        page.lifts = true
        page.holds = true
        page.swipes = true
        down()
        finger.onHold()
        finger.move(205f, 330f)
        finger.move(90f, 300f)
        up(300f, x = 80f, velocity = -2000)
        val done = listOf("lift 200,400", "carry 5", "carry -110", "carry -120", "put")
        assertEquals("no hold, no swipe, no tap", done, page.log)
        assertFalse("the page stays", page.asked)
    }

    @Test
    fun aFingerThatMovesFirstLiftsNothing() {
        page.lifts = true
        down()
        finger.move(200f, 340f)
        assertFalse(page.waits)
        finger.onHold()
        frame()
        up(340f)
        assertTrue("${page.log}", page.log.all { "page by" in it })
    }

    @Test
    fun whatIsInTheAirGoesBackWhenTheTouchEnds() {
        page.lifts = true
        down()
        finger.onHold()
        finger.move(260f, 400f)
        finger.letGo()
        finger.move(300f, 400f)
        up(400f, x = 300f)
        assertEquals(listOf("lift 200,400", "carry 60", "put back"), page.log)
    }

    /** What is put down may show another page, and the page lets go of its finger then. */
    @Test
    fun itIsPutDownOnce() {
        page.lifts = true
        down()
        finger.onHold()
        page.onEvent = { if (page.log.last() == "put") finger.letGo() }
        up(400f, x = 260f)
        assertEquals(listOf("lift 200,400", "carry 60", "put"), page.log)
    }

    @Test
    fun aFingerThatGoesSidewaysMovesThePagesThing() {
        page.swipes = true
        down()
        finger.move(200f - SLOP - 30, 405f)
        finger.move(200f - SLOP - 80, 460f)
        finger.up(200f - SLOP - 80, 460f, { -900 }) { 0 }
        assertEquals(listOf("swipe -30", "swipe -80", "swipe -80", "swiped -80 at -900"), page.log)
        assertFalse("the page stays", page.asked)
    }

    @Test
    fun aSecondFingerPutsItBack() {
        page.swipes = true
        down()
        finger.move(200f + SLOP + 50, 400f)
        finger.letGo()
        assertEquals(listOf("swipe 50", "swiped 0 at 0"), page.log)
    }

    @Test
    fun aPageDragStaysOneOnAPageWithAThingToSwipe() {
        page.swipes = true
        down()
        finger.move(200f, 360f)
        finger.move(300f, 350f)
        assertTrue(page.asked && page.log.none { "swipe" in it })
    }

    @Test
    fun aFingerThatStaysWithinTheSlopIsATap() {
        down()
        finger.move(200f + SLOP, 400f - SLOP)
        up(400f)
        assertEquals(listOf("press 200,400"), page.log)
    }

    /** Back at its start, it is still no tap. */
    @Test
    fun aFingerThatLeftTheSlopIsNoTap() {
        down()
        finger.move(200f + SLOP + 1, 400f)
        up(400f)
        assertEquals(emptyList<String>(), page.log)
    }

    @Test
    fun aDragStartsWithoutTheSlopAndSendsOneEventAFrame() {
        down()
        finger.move(200f, 400f - SLOP - 1)
        finger.move(200f, 400f - SLOP - 7)
        assertEquals(emptyList<String>(), page.log)
        frame()
        finger.move(200f, 400f - SLOP - 10)
        frame()
        assertEquals(listOf("page by -7", "page by -3"), page.log)
        assertEquals(110, page.goal)
    }

    /** The page is at 130 on its way from 100 to 200: the drag starts from what the rider sees. */
    @Test
    fun aDragCatchesAPageThatStillEases() {
        page.goal = 200
        page.shown = 130
        down()
        finger.move(200f, 400f - SLOP - 10)
        frame()
        assertEquals(listOf("page by 60"), page.log)
        assertEquals(140, page.goal)
    }

    @Test
    fun aPageLetGoFastFliesAndASlowOneStays() {
        down()
        finger.move(200f, 360f)
        frame()
        up(360f, velocity = SLOWEST - 1)
        assertEquals(listOf("page by ${SLOP - 40}"), page.log)
        down()
        finger.move(200f, 360f)
        frame()
        page.log.clear()
        up(360f, velocity = -SLOWEST)
        assertEquals(listOf("fling from ${SLOP - 40} at ${-SLOWEST}"), page.log)
    }

    @Test
    fun aFlingMovesThePageUntilItIsOver() {
        flung(-50, -60)
        frame()
        frame()
        frame()
        assertEquals(listOf("page by ${-50 + 40 - SLOP}", "page by -10"), page.log)
        assertFalse(page.asked)
    }

    @Test
    fun aFlingEndsAtTheEndOfThePage() {
        flung(-900, -950)
        frame()
        assertEquals(LENGTH, page.goal)
        frame()
        assertFalse("it flies on past the end", page.asked)
    }

    @Test
    fun aFingerThatStopsAFlingPressesNothing() {
        flung(-50, -60)
        down()
        up(400f)
        assertEquals(emptyList<String>(), page.log)
        assertFalse(page.asked)
        // The next touch is a tap again.
        down()
        up(400f)
        assertEquals(listOf("press 200,400"), page.log)
    }

    /** In the chip band six px sideways drag the strip, and nothing there moves the page. */
    @Test
    fun aFingerInTheChipBandDragsTheStripOnly() {
        down(y = 80f, strip = 30)
        finger.move(205f, 80f)
        assertFalse(page.asked)
        finger.move(194f, 80f)
        frame()
        finger.move(150f, 300f)
        frame()
        up(300f, x = 140f, velocity = 2000)
        assertEquals(listOf("strip 30 by -6", "strip 30 by -50", "strip 30 by -60"), page.log)
        assertFalse(page.asked)
    }

    @Test
    fun aTapOnAChipIsATap() {
        down(y = 80f, strip = 30)
        up(83f, x = 205f)
        assertEquals(listOf("press 200,80"), page.log)
    }

    /** A second finger, or a cancelled touch: the host lets go, and the rest does nothing. */
    @Test
    fun afterLettingGoTheRestOfTheTouchDoesNothing() {
        down()
        finger.letGo()
        finger.move(200f, 300f)
        up(300f, velocity = 2000)
        assertEquals(emptyList<String>(), page.log)
        assertFalse(page.asked)
    }

    /** A drag's event brings another page, and the host lets go before it returns. */
    @Test
    fun aPageThatChangesDuringADragEndsIt() {
        page.onEvent = finger::letGo
        down()
        finger.move(200f, 350f)
        frame()
        finger.move(200f, 300f)
        up(300f, velocity = -2000)
        assertEquals(1, page.log.size)
        assertFalse(page.asked)
    }

    private companion object {
        const val LENGTH = 300
        const val SLOP = 16
        const val SLOWEST = 100
    }
}

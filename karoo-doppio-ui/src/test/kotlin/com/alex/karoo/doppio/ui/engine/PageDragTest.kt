package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Key.SELECT
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A page drag, sent once per animation frame, scrolls the page without building the screen
 * again when the app gives the screen on display, and builds it once when it does not (KE-115).
 * The frame that follows is the one a full build gives, the screen instance apart.
 */
class PageDragTest {
    private fun rig() = Rig(
        "long" to {
            stop("a", 100.0)
            stop("b", 700.0)
            stop("c", 1300.0)
            box("tail", 1900.0)
        },
        "other" to { stop("x", 100.0) },
    )

    @Test
    fun aDragWithoutTheShownScreenBuildsItOnce() {
        val rig = rig().open("long")
        rig.send(ShellEvent.PageDrag(-150))
        assertEquals(listOf("long"), rig.builds)
        assertEquals(1, rig.built.size)
        assertEquals(150, rig.last.frame.scroll)
    }

    @Test
    fun aDragOverTheShownScreenBuildsNothingAndGivesTheSameFrame() {
        val built = rig().open("long", ring = true).top { it.copy(moved = true) }
        val reused = rig().open("long", ring = true).top { it.copy(moved = true) }
        // The tabs and the pill's word show, so that the frames compare them too.
        for (rig in listOf(built, reused)) {
            rig.store.arrows = true
            rig.store.words = true
        }
        built.send(ShellEvent.Refresh)
        val shown = reused.send(ShellEvent.Refresh).frame.screen
        for (dy in listOf(-150, -400, -5000, 300, 9000)) {
            val full = built.send(ShellEvent.PageDrag(dy)).frame
            val fast = reused.send(ShellEvent.PageDrag(dy), shown).frame
            assertTrue("no build", reused.builds.isEmpty())
            assertEquals("one context, for the pill and the tabs", 1, reused.built.size)
            assertSame(shown, fast.screen)
            assertEquals(full.screen.elements, fast.screen.elements)
            assertEquals(withoutPress(full.screen.stops), withoutPress(fast.screen.stops))
            assertTrue("the tabs show", full.tabs != null)
            assertEquals(withoutScreen(full), withoutScreen(fast))
            assertEquals(built.state, reused.state)
        }
    }

    @Test
    fun theTabsAndThePillFollowTheFreshContext() {
        val rig = rig().open("long", ring = true).top { it.copy(moved = true) }
        val shown = rig.send(ShellEvent.Refresh).frame.screen
        rig.store.arrows = true
        val frame = rig.send(ShellEvent.PageDrag(-100), shown).frame
        assertTrue(rig.builds.isEmpty())
        assertTrue("the arrows switch is read from the new context", frame.tabs != null)
    }

    @Test
    fun theShownScreenOfAnotherPageIsNotUsed() {
        val rig = rig().open("other")
        val stale = rig.send(ShellEvent.Refresh).frame.screen
        rig.open("long")
        val frame = rig.send(ShellEvent.PageDrag(-150), stale).frame
        assertEquals(listOf("long"), rig.builds)
        assertEquals("long", frame.screen.id)
        assertEquals(150, frame.scroll)
    }

    /**
     * ●, a tap and a Refresh ignore the screen on display. A strip drag and ▲ ▼ read it too:
     * see [ArrowStripBuildsTest].
     */
    @Test
    fun selectATapAndARefreshBuildAsBefore() {
        val rig = rig().open("long", ring = true)
        val shown = rig.send(ShellEvent.Refresh).frame.screen
        val frame = rig.send(ShellEvent.Press(SELECT), shown).frame
        assertEquals("● presses: the page after it is built again", listOf("a"), rig.store.pressed)
        assertEquals(listOf("long", "long"), rig.builds)
        assertNotSame(shown, frame.screen)
        rig.send(ShellEvent.Tap(StopId("b")), shown)
        assertEquals(listOf("long", "long"), rig.builds)
        rig.send(ShellEvent.Refresh, shown)
        assertEquals(listOf("long"), rig.builds)
    }

    /** [frame] with the lambdas of its screen left out: two builds never share them. */
    private fun withoutScreen(frame: ShellFrame<TestCtx>) = frame.copy(
        screen = frame.screen.copy(stops = emptyList(), onBack = null, touch = emptyList()),
    )

    private fun withoutPress(stops: List<Stop<TestCtx>>) = stops.map { it.copy(press = NO_PRESS) }

    private companion object {
        val NO_PRESS: (TestCtx) -> Outcome? = { null }
    }
}

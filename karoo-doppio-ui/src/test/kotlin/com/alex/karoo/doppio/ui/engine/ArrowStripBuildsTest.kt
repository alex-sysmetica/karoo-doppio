package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.Key.BACK
import com.alex.karoo.doppio.ui.Key.DOWN
import com.alex.karoo.doppio.ui.Key.SELECT
import com.alex.karoo.doppio.ui.Key.UP
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.ViewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A strip drag and ▲ ▼ build the screen once at most (KE-115). Given the screen on display, they
 * build nothing unless they move the chip strip, which the chips are built at: then they build
 * the page once, for the frame that follows. Without it, they build the page they read, and again
 * only when the strip moved. Every frame is the one a full build gives, the screen instance apart.
 */
class ArrowStripBuildsTest {
    /**
     * Two long lists, a picker with eight chips, a page without the ring, one without stops, one
     * with a switch, and a page apart.
     */
    private fun rig() = Rig(
        "long" to {
            stop("a", 100.0)
            stop("b", 700.0)
            stop("c", 1300.0)
            box("tail", 1900.0)
        },
        "rows" to { repeat(20) { stop("a$it", 100.0 + 100 * it) } },
        "picker" to {
            topInset = 150
            contentHeight = 1500
            (0..7).forEach { chip("c$it", 30 + 85 * it) }
            stop("l0", 200.0, up = "c0")
            stop("l1", 900.0)
        },
        "info" to {
            showsRing = false
            stop("ok", 1200.0)
            box("tail", 1800.0)
        },
        "text" to { box("words", 100.0, h = 1500.0) },
        "switch" to {
            stop("top", 100.0)
            segmented("seg", 300.0, n = 3, start = 0)
            stop("low", 500.0)
        },
        "other" to { stop("x", 100.0) },
    )

    /**
     * Sends [events] one by one to two rigs in the same state: one without the screen on display,
     * one with it, as the app gives it for the events that read it. After each event both are in
     * the same state, and both frames are the one a full build gives for that state: that of a
     * `Refresh` sent in that state. The tabs and the pill's word show, so that they are compared.
     * Returns the screens each event built over the screen on display, and without it.
     */
    private fun lockstep(
        start: Rig.() -> Unit,
        events: List<ShellEvent>,
    ): Pair<List<List<String>>, List<List<String>>> {
        val (plain, fast, full) = List(3) {
            rig().apply {
                store.arrows = true
                store.words = true
            }
        }
        plain.start()
        fast.start()
        plain.send(ShellEvent.Refresh)
        var shown = fast.send(ShellEvent.Refresh).frame.screen
        val fastBuilds = mutableListOf<List<String>>()
        val plainBuilds = mutableListOf<List<String>>()
        events.forEachIndexed { i, event ->
            val step = "event ${i + 1}, $event"
            val slow = plain.send(event).frame
            val quick = fast.send(event, shown.takeIf { ShellEngine.readsShown(event) }).frame
            plainBuilds += plain.builds.toList()
            fastBuilds += fast.builds.toList()
            assertEquals(step, plain.state, fast.state)
            full.state = fast.state
            val fresh = full.send(ShellEvent.Refresh).frame
            assertEquals("$step: the state is the one it builds", fast.state, full.state)
            assertEquals(step, comparable(fresh), comparable(slow))
            assertEquals(step, comparable(fresh), comparable(quick))
            assertEquals(step, plain.last.effects, fast.last.effects)
            shown = quick.screen
        }
        return fastBuilds to plainBuilds
    }

    @Test
    fun theArrowsOverTheShownScreenBuildNothing() {
        val events = listOf(DOWN, DOWN, DOWN, DOWN, DOWN, DOWN, UP, UP, UP, UP, UP).map(::press)
        val (fast, plain) = lockstep({ open("long") }, events)
        // ▼ shows the ring, goes to b, to c, then scrolls on to the end; ▲ goes back to b, to a,
        // then scrolls to the top.
        assertEquals(List(events.size) { none }, fast)
        assertEquals("one build each: the page read", List(events.size) { listOf("long") }, plain)
    }

    @Test
    fun anArrowOverTheShownScreenShowsItAsItIs() {
        val rig = rig().open("long", ring = true)
        val shown = rig.send(ShellEvent.Refresh).frame.screen
        val frame = rig.send(press(DOWN), shown).frame
        assertSame(shown, frame.screen)
        assertEquals("b", rig.focus)
        assertEquals("b kept whole over the pills", 96, frame.scroll)
        assertEquals("one context, for the pill and the tabs", 1, rig.built.size)
    }

    @Test
    fun anArrowWithoutTheShownScreenBuildsOnce() {
        val rig = rig().open("long", ring = true)
        rig.send(press(DOWN))
        assertEquals(listOf("long"), rig.builds)
        assertEquals("one context: the frame shows the page the key read", 1, rig.built.size)
        assertEquals("b", rig.focus)
    }

    @Test
    fun anArrowThatMovesTheStripBuildsThePageOnce() {
        val events = (listOf(DOWN, UP, DOWN, DOWN, DOWN) + List(8) { UP }).map(::press)
        val (fast, plain) = lockstep(
            { open("picker", ring = true).top { it.copy(focus = StopId("c4")) } },
            events,
        )
        val strip = listOf("picker")
        // c5, the strip to 71; c4 and c5 whole already; c6 to 156, c7 to 241; c6, c5, c4 and c3
        // whole; c2 to 170, c1 to 85, c0 to 0; ▲ on c0 scrolls a page already at its top.
        assertEquals(
            listOf(strip, none, none, strip, strip, none, none, none, none, strip, strip, strip) +
                listOf(none),
            fast,
        )
        assertEquals(
            "without the shown screen, the page it read and the one after a strip move",
            fast.map { if (it.isEmpty()) strip else strip + strip },
            plain,
        )
    }

    @Test
    fun theChipsOfAnArrowsFrameSitAtTheNewStripScroll() {
        val rig = rig().open("picker", ring = true).top { it.copy(focus = StopId("c4")) }
        val shown = rig.send(ShellEvent.Refresh).frame.screen
        val frame = rig.send(press(DOWN), shown).frame
        assertNotSame(shown, frame.screen)
        assertEquals("c5", rig.focus)
        assertEquals(71, frame.stripScroll)
        assertEquals(384.0, rig.element("c5").rect.x, 0.0)
    }

    @Test
    fun theArrowsOnPagesWithoutTheRingOrStopsAndInsideASwitchBuildNothing() {
        val info = listOf(DOWN, DOWN, UP).map(::press)
        assertEquals(List(3) { none }, lockstep({ open("info") }, info).first)
        val text = listOf(DOWN, DOWN, DOWN, UP).map(::press)
        assertEquals(List(4) { none }, lockstep({ open("text") }, text).first)
        // ▼ to the switch; ● goes inside, a press with an outcome: the page it is on, the page
        // the focus is kept whole on, the frame; ▼ ▼ ▼ along its options, ▲; ◀ comes out.
        val switch = listOf(DOWN, SELECT, DOWN, DOWN, DOWN, UP, BACK).map(::press)
        val (fast, _) = lockstep({ open("switch", ring = true) }, switch)
        assertEquals(
            listOf(none, List(3) { "switch" }, none, none, none, none, List(2) { "switch" }),
            fast,
        )
    }

    @Test
    fun theArrowsAfterAFingerDragLandAndBuildNothing() {
        // At scroll 1010 the focus a0 is out of sight: ▼ lands on a10, ▲ goes on to a9 (rule 27).
        val events = listOf(ShellEvent.PageDrag(-1010), press(DOWN), press(UP), press(UP))
        val (fast, _) = lockstep({ open("rows", ring = true) }, events)
        assertEquals(List(4) { none }, fast)
    }

    @Test
    fun aStripDragOverTheShownScreenBuildsOnceWhileTheStripMoves() {
        val events = listOf(
            ShellEvent.StripDrag(0, -200),
            ShellEvent.StripDrag(0, -900),
            ShellEvent.StripDrag(0, -1000),
            ShellEvent.StripDrag(241, 300),
            ShellEvent.StripDrag(241, 400),
            ShellEvent.StripDrag(0, -50),
        )
        val (fast, plain) = lockstep({ open("picker", ring = true) }, events)
        val strip = listOf("picker")
        // 200; 241, the end; still 241; 0; still 0; 50.
        assertEquals(listOf(strip, strip, none, strip, none, strip), fast)
        assertEquals(
            "without the shown screen, the page it read and the one after a strip move",
            fast.map { if (it.isEmpty()) strip else strip + strip },
            plain,
        )
    }

    @Test
    fun aStripDragThatLeavesTheStripShowsTheScreenAsItIs() {
        val rig = rig().open("picker", ring = true)
            .top { it.copy(view = ViewState(stripScroll = 241)) }
        val shown = rig.send(ShellEvent.Refresh).frame.screen
        val frame = rig.send(ShellEvent.StripDrag(241, -100), shown).frame
        assertSame(shown, frame.screen)
        assertEquals(241, frame.stripScroll)
        assertTrue(rig.builds.isEmpty())
        assertTrue("it presses nothing", rig.store.pressed.isEmpty())
    }

    @Test
    fun aStripDragOnAPageWithoutAStripBuildsOnceAtMost() {
        val drag = ShellEvent.StripDrag(0, -200)
        val (fast, plain) = lockstep({ open("long", ring = true) }, listOf(drag))
        assertEquals(listOf(none), fast)
        assertEquals(listOf(listOf("long")), plain)
    }

    @Test
    fun theTabsAndThePillOfAnArrowFollowTheFreshContext() {
        val rig = rig().open("long", ring = true)
        val shown = rig.send(ShellEvent.Refresh).frame.screen
        rig.store.arrows = true
        rig.store.words = true
        val frame = rig.send(press(DOWN), shown).frame
        assertTrue(rig.builds.isEmpty())
        assertTrue("the arrows switch is read from the new context", frame.tabs != null)
        assertTrue("the words switch too", frame.pill?.showWord == true)
    }

    @Test
    fun theShownScreenOfAnotherPageIsNotUsedByTheArrowsOrAStripDrag() {
        val rig = rig().open("other")
        val stale = rig.send(ShellEvent.Refresh).frame.screen
        rig.open("long", ring = true)
        val frame = rig.send(press(DOWN), stale).frame
        assertEquals(listOf("long"), rig.builds)
        assertEquals("long", frame.screen.id)
        assertEquals("b", rig.focus)
        rig.open("picker", ring = true)
        rig.send(ShellEvent.StripDrag(0, -200), stale)
        assertEquals(listOf("picker", "picker"), rig.builds)
        assertEquals(200, rig.last.frame.stripScroll)
    }

    @Test
    fun theDragsAndTheArrowsReadTheShownScreenAndNoOtherEvent() {
        val reads = listOf(
            ShellEvent.PageDrag(-10), ShellEvent.StripDrag(0, -10), press(UP), press(DOWN),
        )
        val builds = listOf(
            press(SELECT), press(BACK), ShellEvent.Tap(StopId("a")), ShellEvent.TapPill,
            ShellEvent.TapBack, ShellEvent.TapTarget(ElementId("t")), ShellEvent.Refresh,
        )
        reads.forEach { assertTrue("$it", ShellEngine.readsShown(it)) }
        builds.forEach { assertFalse("$it", ShellEngine.readsShown(it)) }
    }

    private fun press(key: Key): ShellEvent = ShellEvent.Press(key)

    /** [frame] with the lambdas of its screen made one: two builds never share them. */
    private fun comparable(frame: ShellFrame<TestCtx>) = frame.copy(
        screen = frame.screen.copy(
            stops = frame.screen.stops.map { it.copy(press = NO_PRESS) },
            onBack = frame.screen.onBack?.let { NO_BACK },
            touch = frame.screen.touch.map { it.copy(press = NO_PRESS) },
        ),
    )

    private companion object {
        val none = emptyList<String>()
        val NO_PRESS: (TestCtx) -> Outcome? = { null }
        val NO_BACK: (TestCtx) -> Outcome = { Outcome() }
    }
}

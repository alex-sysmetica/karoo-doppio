package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Key.BACK
import com.alex.karoo.doppio.ui.Key.SELECT
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.ViewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What ●, a tap and ◀ build (KE-163): the page they are on, for its presses, and after the press
 * the page that shows, once. The page an outcome opens, or is placed on, is the one the frame
 * shows, unless the outcome then leaves it or the chip strip moves. Every frame is the one a full
 * build gives, that of a `Refresh` in the same state.
 */
class PressBuildsTest {
    /** One page, `on`, whose stop `go` and target `t` give [outcome]; and the pages it leads to. */
    private fun rig(outcome: (TestCtx) -> Outcome) = Rig(
        "on" to {
            topInset = 150
            contentHeight = 1500
            // What is built from the view and the root, so that a page kept for others would show.
            box("folded-${ctx.view.folded.size}", 1000.0)
            box("root-${ctx.root}", 1100.0)
            (0..7).forEach { chip("c$it", 30 + 85 * it) }
            stop("go", 200.0, press = outcome)
            stop("low", 900.0)
            target("t", 600.0, outcome)
        },
        "centred" to {
            centreStart = true
            repeat(20) { stop("a$it", 100.0 + 100 * it) }
            start = "a10"
        },
        "other" to { stop("x", 100.0) },
        "switch" to { segmented("seg", 300.0, n = 3, start = 0) },
    ).apply {
        store.arrows = true
        store.words = true
    }

    /** `on` over `other`, the ring on `go`. */
    private fun onGo(outcome: (TestCtx) -> Outcome) = rig(outcome).open("other", "on", ring = true)
        .top { it.copy(focus = StopId("go")) }

    /** The screens [event] built, its frame compared with a full build of the state it left. */
    private fun Rig.built(event: ShellEvent): List<String> {
        val got = send(event).frame
        val after = state
        val screens = builds.toList()
        val fresh = send(ShellEvent.Refresh).frame
        assertEquals("the state is the one it builds", after, state)
        assertEquals(comparable(fresh), comparable(got))
        return screens
    }

    private val select = ShellEvent.Press(SELECT)
    private val back = ShellEvent.Press(BACK)
    private val folded = ViewState(folded = setOf("k"))

    @Test
    fun aPressThatOpensAPageBuildsItOnce() {
        val go = { _: TestCtx -> Outcome(go = Place("centred")) }
        listOf(select, ShellEvent.Tap(StopId("go")), ShellEvent.TapTarget(ElementId("t"))).forEach {
            val rig = onGo(go)
            assertEquals("$it", listOf("on", "centred"), rig.built(it))
            assertEquals("a10 centred", 798, rig.top.scroll)
            assertEquals(3, rig.state.stack.size)
        }
    }

    @Test
    fun aPressThatSetsTheFocusTheScrollOrTheViewBuildsThePageOnce() {
        val outcomes = listOf(
            Outcome(focus = StopId("low")), Outcome(scroll = 400), Outcome(view = folded),
        )
        outcomes.forEach { outcome ->
            val rig = onGo { outcome }
            assertEquals("$outcome", listOf("on", "on"), rig.built(select))
            assertEquals("$outcome", listOf("on", "on"), rig.built(ShellEvent.Tap(StopId("go"))))
        }
    }

    @Test
    fun theBackKeyAndTheBackPillOutOfASwitchBuildThePageTheyRead() {
        listOf(back, ShellEvent.TapBack).forEach {
            val rig = rig { Outcome() }.open("switch", ring = true)
                .top { top -> top.copy(focus = StopId("seg-1")) }
            assertEquals("$it", listOf("switch"), rig.built(it))
            assertEquals("seg", rig.top.focus?.id)
        }
    }

    @Test
    fun anEditThePressMadeIsInThePageItOpens() {
        val rig = onGo {
            it.store.arrows = false
            Outcome(go = Place("other"))
        }
        val frame = rig.send(select).frame
        assertNull("the arrows switch, off since the press", frame.tabs)
        assertEquals(listOf("on", "other"), rig.builds)
    }

    @Test
    fun aPressThatMovesTheStripBuildsTheChipsAtTheirNewPlace() {
        val chip = onGo { Outcome(focus = StopId("c7")) }
        assertEquals("c7 is brought in", List(3) { "on" }, chip.built(select))
        assertEquals(241, chip.top.view.stripScroll)
        assertEquals(384.0, chip.element("c7").rect.x, 0.0)
        val far = onGo { Outcome(view = it.view.copy(stripScroll = 999)) }
        assertEquals("the scroll is clamped", List(3) { "on" }, far.built(select))
        assertEquals(241, far.top.view.stripScroll)
        assertEquals(384.0, far.element("c7").rect.x, 0.0)
    }

    @Test
    fun anOutcomeThatLeavesThePageItPlacedShowsTheOneUnderIt() {
        val pop = onGo { Outcome(view = folded, pop = 1) }
        assertEquals(listOf("on", "on", "other"), pop.built(select))
        assertEquals("other", pop.screen)
        val reset = onGo { Outcome(view = folded, reset = Place("on")) }
        reset.built(select)
        assertEquals("a fresh entry", ViewState(), reset.top.view)
        assertEquals("folded-0", reset.element("folded-0").id.id)
        val goAndPop = onGo { Outcome(go = Place("centred"), pop = 1) }
        goAndPop.built(select)
        assertEquals("on", goAndPop.screen)
        val dropped = onGo { Outcome(focus = StopId("low"), drop = { it == Place("on") }) }
        dropped.built(select)
        assertEquals("other", dropped.screen)
    }

    @Test
    fun aPageThatBecomesTheRootIsBuiltAsTheRoot() {
        val rig = onGo { Outcome(focus = StopId("low"), drop = { it == Place("other") }) }
        rig.built(select)
        assertEquals(1, rig.state.stack.size)
        assertEquals("root-true", rig.element("root-true").id.id)
    }

    @Test
    fun anOutcomeThatLeavesTheAppShowsThePageAsItWas() {
        val rig = onGo { Outcome(focus = StopId("low"), view = folded, leave = true) }
        rig.built(select)
        assertEquals("go", rig.top.focus?.id)
        assertEquals("folded-0", rig.element("folded-0").id.id)
        val going = onGo { Outcome(go = Place("centred"), leave = true) }
        going.built(select)
        assertEquals("on", going.screen)
    }

    @Test
    fun aBackThatPopsBuildsBothPages() {
        val rig = onGo { Outcome() }
        assertEquals(listOf("on", "other"), rig.built(back))
        assertTrue(rig.state.ring)
    }
}

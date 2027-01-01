package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.Effect
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Reduced
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.engine.PillSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every walk can be replayed over [FixtureWalk]: it has a page for every step, the recorded presses
 * lead where the walk goes, and the records say the same as the pages. The navigation here is only
 * what an outcome says; focus, scroll, ring, tabs and the pill are the engine's and come from the
 * walk.
 */
class FixtureWalkTest {
    /**
     * Played up to the first step whose page no recorded line holds (a press changed a setting
     * that no state sets alone): the pages are the lines' own.
     */
    @Test
    fun everyStepOfEveryWalkHasItsPage() {
        var steps = 0
        ScreenFixtures.walks.forEach { walk ->
            steps += Player(FixtureWalk(walk)).play()
        }
        assertTrue(steps > ScreenFixtures.walks.sumOf { it.steps.size } / 2)
        println("${ScreenFixtures.walks.size} walks played, $steps steps")
    }

    private class Player(private val walk: FixtureWalk) {
        private var stack = walk.start.stack
        private var focus: StopId? = null
        private var ring = walk.start.ring

        /** Plays the walk; returns how many of its steps had their pages. */
        fun play(): Int {
            walk.walk.steps.forEachIndexed { i, step ->
                val at = "${walk.walk.where}, step ${i + 1}"
                walk.step = i
                assertTrue("$at follows the one that left the app", stack.isNotEmpty())
                if (step.frame != null && step.line == null) return i
                val entry = stack.last()
                val ctx = walk.ctx(entry, stack.size == 1)
                val page = walk.screen(entry.route).build(ctx)
                val said = navigate(step.event, page, ctx)
                val frame = step.frame
                if (frame == null) {
                    assertTrue("$at leaves the app", stack.isEmpty())
                    return i + 1
                }
                assertEquals("$at, said", frame.said, said)
                check(at, frame)
            }
            return walk.walk.steps.size
        }

        /** The page after the event: the one the walk names, and it holds the walk's focus. */
        private fun check(at: String, frame: WalkFrame) {
            val top = stack.last()
            val shown = Route(frame.screen, frame.slot, frame.role, frame.special, frame.card)
            assertEquals(at, shown, top.route)
            val now = top.copy(view = top.view.copy(stripScroll = frame.stripScroll))
            stack = stack.dropLast(1) + now
            val ctx = walk.ctx(now, stack.size == 1)
            val page = walk.screen(now.route).build(ctx)
            val line = walk.walk.steps[walk.step].line
            if (line != null) assertEquals(at, line, walk.lineOf(ctx.route, ctx.view).id)
            assertEquals(at, frame.screen.id, page.id)
            focus = frame.focus
            ring = frame.ring
            val stop = page.stops.firstOrNull { it.id == focus }
            assertEquals("$at, the focus $focus is a stop", page.stops.isEmpty(), stop == null)
            frame.pill?.let { assertEquals("$at, pill", it, stop?.pill) }
            assertEquals("$at, tabs", ctx.topButtonArrows, frame.tabs != null)
        }

        private fun navigate(
            event: ShellEvent,
            page: ScreenFrame<BuildCtx>,
            ctx: BuildCtx,
        ): Said? {
            fun pressed(id: StopId?): Outcome? {
                val stop = page.stops.firstOrNull { it.id == id } ?: return null
                return stop.press(ctx)
            }
            val here = focus ?: page.start
            val outcome = when (event) {
                is ShellEvent.Press -> when (event.key) {
                    Key.UP, Key.DOWN -> null
                    // With the ring hidden ● presses the static Next, if the page has one.
                    Key.SELECT ->
                        pressed(if (ring) here else page.stops.firstOrNull { it.isNext }?.id)
                    Key.BACK -> if (stays(page, here)) null else back(page, ctx)
                }
                ShellEvent.TapBack -> back(page, ctx)
                ShellEvent.TapPill -> pressed(here)
                is ShellEvent.Tap -> pressed(event.stop)
                is ShellEvent.TapTarget ->
                    page.touch.single { it.element == event.element }.press(ctx)
                else -> null
            } ?: return null
            apply(outcome)
            return outcome.say as Said?
        }

        /**
         * ◀ with the ring inside a switch comes out to the whole of it (rule 28), and on the whole
         * beside a static Next it lets go of the ring (rule 30): the page stays.
         */
        private fun stays(page: ScreenFrame<BuildCtx>, here: StopId?): Boolean {
            if (!ring) return false
            val inside = page.stops.any { it.id == here && it.within != null }
            val whole = page.stops.any { it.within == here }
            return inside || whole && page.stops.any { it.isNext }
        }

        private fun back(page: ScreenFrame<BuildCtx>, ctx: BuildCtx): Outcome =
            page.onBack?.invoke(ctx)
                ?: if (stack.size == 1) Outcome(leave = true) else Outcome(pop = 1)

        private fun apply(outcome: Outcome) {
            outcome.view?.let { view ->
                stack = stack.dropLast(1) + stack.last().copy(view = view)
            }
            outcome.drop?.let { drops -> stack = stack.filterNot { drops(it.route) } }
            outcome.go?.let { stack = stack + Entry(it) }
            stack = stack.dropLast(outcome.pop)
            outcome.reset?.let { stack = listOf(Entry(it)) }
            if (outcome.leave) stack = emptyList()
        }
    }

    @Test
    fun aPageTheWalkDoesNotPassThrows() {
        val walk = FixtureWalk(walkOf("first_run"))
        walk.step = 1
        assertEquals("intro2__fresh", walk.lineOf(Route(ScreenId.INTRO2), ViewState()).id)
        val miss = assertThrows(FixtureMiss::class.java) {
            walk.lineOf(Route(ScreenId.STYLE), ViewState())
        }
        assertTrue(miss.message, miss.message!!.startsWith("first_run (en), step 2: no line shows"))
    }

    /** `welcome` has a back pill above another page only, so a real screen needs to know. */
    @Test
    fun theContextOfAWalkKnowsTheBottomOfTheStack() {
        val walk = FixtureWalk(walkOf("first_run"))
        val entry = walk.start.stack.single()
        assertTrue(walk.ctx(entry, root = true).root)
        assertFalse(walk.ctx(entry, root = false).root)
    }

    /** Two lines of one route: the one whose records are the editor's. */
    @Test
    fun theRecordsDecideBetweenTwoPagesOfOneRoute() {
        val walk = FixtureWalk(walkOf("switches"))
        val page = Route(ScreenId.ACCESSIBILITY)
        walk.step = walk.walk.steps.indexOfFirst { it.line == "accessibility__arrows_on" }
        assertEquals("accessibility__fresh", walk.lineOf(page, ViewState()).id)
        walk.editor.app { it.copy(topButtonArrows = true) }
        assertEquals("accessibility__arrows_on", walk.lineOf(page, ViewState()).id)
    }

    @Test
    fun aChipMovesWithTheStripAndItsPressIsKnownFromTheStartOnly() {
        val line = ScreenFixtures.line(Lang("en"), "blends-1__fresh")
        fun at(scroll: Int) = line.ctx(view = ViewState(stripScroll = scroll))
        fun x(scroll: Int) = FixtureScreen(line).build(at(scroll))
            .elements.single { it.id == ElementId("c3") }.rect.x
        assertEquals(x(0) - 100, x(100), 0.0)
        val stops = FixtureScreen(line).build(at(100)).stops
        val fold = stops.single { it.id == StopId("h0") }.press(at(100))
        assertEquals(ViewState(folded = setOf("speed"), stripScroll = 100), fold?.view)
        assertThrows(FixtureMiss::class.java) {
            stops.single { it.id == StopId("c3") }.press(at(100))
        }
    }

    /**
     * Else `welcome` opened from Settings would leave the app where the engine pops. Two pages have
     * a ◀ that does something else: it ends the marking, or turns to another step of the link.
     */
    @Test
    fun aPageWhoseBackOnlyLeavesTheAppHasNoOnBackOfItsOwn() {
        val own = ScreenFixtures.lines()
            .filter { FixtureScreen(it).build(it.ctx()).onBack != null }
            .map { it.route.screen }
            .toSet()
        assertEquals(setOf(ScreenId.SHOTS, ScreenId.PHONE), own)
    }

    @Test
    fun theResultOfTheEngineReadsAsAStepOfAWalk() {
        val line = ScreenFixtures.line(Lang("en"), "field-1__filled")
        val page = FixtureScreen(line).build(line.ctx())
        val walk = FixtureWalk(walkOf("values"))
        val said = Said(StringId("said_cleared"))
        val pill = PillSpec(PillWord.OPEN, MarkIds.CHEVRON, "Open", showWord = false)
        val reduced = Reduced(
            ShellState(listOf(Entry(Route(ScreenId.HOME)), Entry(line.route)), ring = true),
            ShellFrame(page, StopId("rMain"), true, scroll = 12, stripScroll = 0, null, pill),
            listOf(Effect.Say(said)),
        )
        assertEquals(
            WalkFrame(
                ScreenId.FIELD, Slot(1), role = null, special = null, card = null,
                StopId("rMain"), ring = true, scroll = 12, stripScroll = 0, PillWord.OPEN,
                tabs = null, said,
            ),
            walk.frameOf(reduced),
        )
        assertNull(walk.frameOf(reduced.copy(effects = listOf(Effect.Leave))))
    }

    private fun walkOf(name: String): Walk =
        ScreenFixtures.walks.single { it.name == name && it.lang == Lang("en") }
}

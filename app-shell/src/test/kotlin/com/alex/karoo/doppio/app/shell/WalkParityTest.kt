package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.Walk
import com.alex.karoo.doppio.app.shell.harness.WalkFrame
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.app.shell.screens.Screens
import com.alex.karoo.doppio.ui.Destination
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.engine.ShellEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The recorded walks, replayed through the engine over the app's own screens: after every event
 * the screen, focus, ring, page scroll, strip scroll, pill, tabs and what was said are the
 * recorded ones. Once as the walks were recorded, once with the screen on display given to the
 * events that read it, as the app gives it (KE-115). Skips without the fixtures.
 */
class WalkParityTest {
    @Test
    fun everyStepOfEveryWalkIsTheRecordedOne() {
        val differences = ScreenFixtures.walks.flatMap(::replay)
        val steps = ScreenFixtures.walks.sumOf { it.steps.size }
        println("${ScreenFixtures.walks.size} walks replayed, $steps steps")
        assertTrue(
            "${differences.size} step(s) differ from the walks:\n" +
                differences.take(MAX_SHOWN).joinToString("\n"),
            differences.isEmpty(),
        )
    }

    /**
     * With the screen on display, a drag and ▲ ▼ build no screen, but one when they move the
     * chip strip, and every step is still the recorded one. The frame of each, its screen's
     * elements and stops too, is the one a fresh build gives in the same state (KE-115).
     */
    @Test
    fun everyStepOverTheShownScreenIsTheRecordedOneAndBuildsOnceAtMost() {
        val counts = IntArray(2)
        val differences = ScreenFixtures.walks.flatMap { replay(it, counts) }
        println("${counts[0]} drags and arrows over the shown screen, ${counts[1]} built once")
        assertTrue(
            "${differences.size} step(s) differ:\n" +
                differences.take(MAX_SHOWN).joinToString("\n"),
            differences.isEmpty(),
        )
        assertTrue("some move the strip", counts[1] > 0)
        assertTrue("some build nothing", counts[1] < counts[0])
    }

    /** Every walk of the record plan, each in every language, each event a step. */
    @Test
    fun theWalksAreThePlansInEveryLanguage() {
        val walks = ScreenFixtures.walks
        val plan = RecordPlan.WALKS
        assertEquals(plan.size * ScreenFixtures.langs.size, walks.size)
        assertEquals(ScreenFixtures.langs.toSet(), walks.map { it.lang }.toSet())
        walks.groupBy { it.lang }.values.forEach { inOne ->
            assertEquals(plan.map { it.id }, inOne.map { it.name })
            inOne.zip(plan).forEach { (walk, planned) ->
                assertEquals(walk.where, planned.eventsIn(walk.lang), walk.steps.map { it.event })
            }
        }
    }

    /** The steps of [walk] whose frame is not the recorded one, each with the difference. */
    private fun replay(walk: Walk): List<String> {
        val fixture = FixtureWalk(walk)
        val engine = ShellEngine(Screens)
        var state = fixture.start
        walk.steps.forEachIndexed { i, step ->
            fixture.step = i
            val reduced = try {
                engine.reduce(state, step.event, fixture::ctx)
            } catch (e: AssertionError) {
                return listOf("${walk.where}, step ${i + 1} (${step.event}): ${e.message}")
            } catch (e: IllegalStateException) {
                return listOf("${walk.where}, step ${i + 1} (${step.event}): threw ${e.message}")
            }
            val got = fixture.frameOf(reduced)
            if (got != step.frame) {
                return listOf("${walk.where}, step ${i + 1} (${step.event}): " +
                    diff(step.frame, got))
            }
            state = reduced.state
        }
        return emptyList()
    }

    /**
     * The steps of [walk] whose frame is not the recorded one, or which built more than they
     * should, or whose frame is not the one a `Refresh` builds in the state they left, with the
     * screen on display given to the events that read it. [counts]: those events, and those of
     * them that built once, added to.
     */
    private fun replay(walk: Walk, counts: IntArray): List<String> {
        val fixture = FixtureWalk(walk)
        val screens = Counting(Screens)
        val engine = ShellEngine(screens)
        var state = fixture.start
        // The app shows its first frame through a Refresh before any event.
        var shown = try {
            engine.reduce(state, ShellEvent.Refresh, fixture::ctx).frame.screen
        } catch (e: AssertionError) {
            return listOf("${walk.where}, before step 1: ${e.message}")
        }
        walk.steps.forEachIndexed { i, step ->
            fixture.step = i
            val reads = ShellEngine.readsShown(step.event)
            screens.builds = 0
            val where = "${walk.where}, step ${i + 1} (${step.event})"
            val reduced = try {
                engine.reduce(state, step.event, fixture::ctx, shown.takeIf { reads })
            } catch (e: AssertionError) {
                return listOf("$where: ${e.message}")
            } catch (e: IllegalStateException) {
                return listOf("$where: threw ${e.message}")
            }
            val got = fixture.frameOf(reduced)
            if (got != step.frame) return listOf("$where: " + diff(step.frame, got))
            if (reads) {
                val strip = state.stack.last().view != reduced.state.stack.last().view
                val expected = if (strip) 1 else 0
                if (screens.builds != expected) {
                    return listOf("$where: built ${screens.builds} times, not $expected")
                }
                counts[0]++
                counts[1] += expected
            }
            // A press shows the page it opened or placed as it is, too (KE-163).
            val fresh = engine.reduce(reduced.state, ShellEvent.Refresh, fixture::ctx).frame
            val parts = differing(comparable(fresh), comparable(reduced.frame))
            if (parts.isNotEmpty()) return listOf("$where: not a fresh build's $parts")
            shown = reduced.frame.screen
            state = reduced.state
        }
        return emptyList()
    }

    /** [screens], counting the screens they build. */
    private class Counting(private val screens: ScreenRegistry<BuildCtx>) :
        ScreenRegistry<BuildCtx> {
        var builds = 0

        override fun screen(route: Destination): Screen<BuildCtx> {
            val screen = screens.screen(route)
            return Screen { ctx ->
                builds++
                screen.build(ctx)
            }
        }
    }

    /** [frame] with the lambdas of its screen made one: two builds never share them. */
    private fun comparable(frame: ShellFrame<BuildCtx>) = frame.copy(
        screen = frame.screen.copy(
            stops = frame.screen.stops.map { it.copy(press = NO_PRESS) },
            onBack = frame.screen.onBack?.let { NO_BACK },
            touch = frame.screen.touch.map { it.copy(press = NO_PRESS) },
            arrange = frame.screen.arrange?.copy(press = NO_MOVE),
        ),
    )

    /** The parts in which [got] is not [fresh], two frames made [comparable]. */
    private fun differing(fresh: ShellFrame<BuildCtx>, got: ShellFrame<BuildCtx>): String {
        val parts = listOf<Pair<String, (ShellFrame<BuildCtx>) -> Any?>>(
            "elements" to { it.screen.elements },
            "stops" to { it.screen.stops },
            "screen" to { it.screen.copy(elements = emptyList(), stops = emptyList()) },
            "frame" to { it.copy(screen = fresh.screen) },
        )
        return parts.filter { (_, of) -> of(fresh) != of(got) }.joinToString { it.first }
    }

    /** The fields in which two frames differ, `expected → got`. */
    private fun diff(expected: WalkFrame?, got: WalkFrame?): String {
        if (expected == null || got == null) return "expected $expected, got $got"
        val fields = listOf<Pair<String, (WalkFrame) -> Any?>>(
            "screen" to { it.screen },
            "slot" to { it.slot },
            "role" to { it.role },
            "focus" to { it.focus?.id },
            "ring" to { it.ring },
            "scroll" to { it.scroll },
            "stripScroll" to { it.stripScroll },
            "pill" to { it.pill },
            "tabs" to { it.tabs },
            "said" to { it.said },
        )
        return fields.filter { (_, of) -> of(expected) != of(got) }
            .joinToString("; ") { (name, of) -> "$name ${of(expected)} → ${of(got)}" }
    }

    private companion object {
        const val MAX_SHOWN = 80
        val NO_PRESS: (BuildCtx) -> Outcome? = { null }
        val NO_BACK: (BuildCtx) -> Outcome = { Outcome() }
        val NO_MOVE: (BuildCtx, Int, Int) -> Outcome? = { _, _, _ -> null }
    }
}

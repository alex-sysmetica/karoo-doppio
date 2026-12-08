package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.Walk
import com.alex.karoo.doppio.app.shell.harness.WalkFrame
import com.alex.karoo.doppio.app.shell.harness.WalkStep
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.motion.PillBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The key walks of the design, replayed through the engine over the pages of the screen fixture:
 * after every event the screen, focus, ring, page scroll, strip scroll, pill, tabs and what was
 * said are the recorded ones. Skips without the fixtures.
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

    /** Fifteen walks, each in the five languages, every step of each with its event. */
    @Test
    fun theWalksAreFifteenInEveryLanguage() {
        val walks = ScreenFixtures.walks
        assertEquals(75, walks.size)
        assertEquals(ScreenFixtures.langs.toSet(), walks.map { it.lang }.toSet())
        walks.groupBy { it.lang }.values.forEach { inOne ->
            assertEquals(15, inOne.map { it.name }.toSet().size)
        }
        assertEquals(745, walks.sumOf { it.steps.size })
    }

    /** The steps of [walk] whose frame is not the recorded one, each with the difference. */
    private fun replay(walk: Walk): List<String> {
        val fixture = FixtureWalk(walk)
        val engine = ShellEngine(fixture)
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
            var got = fixture.frameOf(reduced)
            var next = reduced.state
            if (got != step.frame && pillLeftTheRingOff(engine, fixture, state, step, got)) {
                got = got?.copy(ring = true)
                next = next.copy(ring = true)
            }
            if (got != step.frame) {
                return listOf("${walk.where}, step ${i + 1} (${step.event}): " +
                    diff(step.frame, got))
            }
            state = next
        }
        return emptyList()
    }

    /**
     * Rule 26 came after the walks were recorded (owner, 2026-12-08, KE-107): ● on a pill, the
     * static Next or Skip, now leaves the ring off on the page it opens, where the walks still
     * show it. Such a step counts when the ring is all that differs, and the replay goes on from
     * the recorded ring, so every later step is still compared. Goes once G5 exports the walks
     * again.
     */
    private fun pillLeftTheRingOff(
        engine: ShellEngine<BuildCtx>,
        fixture: FixtureWalk,
        before: ShellState,
        step: WalkStep,
        got: WalkFrame?,
    ): Boolean {
        if (step.event != ShellEvent.Press(Key.SELECT) && step.event != ShellEvent.TapPill) {
            return false
        }
        val expected = step.frame ?: return false
        if (got == null || !expected.ring || got.ring || got.copy(ring = true) != expected) {
            return false
        }
        val shown = engine.reduce(before, ShellEvent.Refresh, fixture::ctx).frame
        val stop = shown.screen.stops.firstOrNull { it.id == shown.focus } ?: return false
        val element = shown.screen.elements.first { it.id == stop.element }
        return stop.isNext || PillBar.isPill(element)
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
    }
}

package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.Walk
import com.alex.karoo.doppio.app.shell.harness.WalkFrame
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.app.shell.screens.Screens
import com.alex.karoo.doppio.ui.engine.ShellEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The recorded walks, replayed through the engine over the app's own screens: after every event
 * the screen, focus, ring, page scroll, strip scroll, pill, tabs and what was said are the
 * recorded ones. Skips without the fixtures.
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

    /** Every walk of the record plan, each in the five languages, each event a step. */
    @Test
    fun theWalksAreThePlansInEveryLanguage() {
        val walks = ScreenFixtures.walks
        val plan = RecordPlan.WALKS
        assertEquals(plan.size * ScreenFixtures.langs.size, walks.size)
        assertEquals(ScreenFixtures.langs.toSet(), walks.map { it.lang }.toSet())
        walks.groupBy { it.lang }.values.forEach { inOne ->
            assertEquals(plan.map { it.id }, inOne.map { it.name })
            inOne.zip(plan).forEach { (walk, planned) ->
                assertEquals(walk.where, planned.events, walk.steps.map { it.event })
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

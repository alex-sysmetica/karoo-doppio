package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureMiss
import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.Walk
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.engine.ShellEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `blends` against its fixture lines in every exported state and five languages, the walks that
 * show it, and what no line holds. Skips without the fixtures.
 */
class BlendsScreenTest {
    private val en = Lang("en")

    @Test
    fun everyLineOfBlendsEqualsThePage() {
        val lines = ScreenParity.check(ScreenId.BLENDS)
        println("blends: $lines fixture lines equal the page")
    }

    /** `tabs` stays on `blends`; `blends` starts on `field`, which shows its fixture lines. */
    @Test
    fun theWalksThroughBlendsPass() {
        val walks = ScreenFixtures.walks.filter { it.name in setOf("tabs", "blends") }
        assertEquals(ScreenFixtures.langs.size * 2, walks.size)
        val differences = walks.mapNotNull { replayOn(it, mapOf(ScreenId.BLENDS to BlendsScreen)) }
        println("blends: ${walks.size} walks replayed over the real screen")
        assertTrue(differences.joinToString("\n"), differences.isEmpty())
    }

    @Test
    fun thePageOpensCentredUnderTheChips() {
        val line = ScreenFixtures.line(en, "blends-1__filled")
        val frame = BlendsScreen.build(line.ctx())
        assertTrue(frame.centreStart)
        assertEquals(150, frame.topInset)
        assertEquals("b0", frame.start?.id)
    }

    /** The preview's width and the chevron are no fact of a line. */
    @Test
    fun everyCardShowsItsBlendInAPreviewOf150WithAChevron() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val cards = BlendsScreen.build(line.ctx()).elements.filterIsInstance<FieldCard>()
        assertEquals(44, cards.size)
        assertTrue(cards.all { it.previewW == 150 && it.chevron })
        assertEquals((0..43).map { "b$it" }, cards.map { it.id.id })
    }

    /** A card keeps its place in the whole list while a filter shows one category. */
    @Test
    fun aFilteredCategoryKeepsTheIdsOfTheWholeList() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val view = ViewState(filter = GroupIds.TRIP.value)
        val frame = BlendsScreen.build(line.ctx(view = view))
        val cards = frame.elements.filterIsInstance<FieldCard>().map { it.id.id }
        assertEquals(listOf("b24", "b25", "b26"), cards)
        assertEquals("cx", frame.start?.id)
    }

    /** Pouring changes the two values only: what ● on the Blend does and its own style stay. */
    @Test
    fun pouringABlendKeepsTheTapAndTheStyleOfTheBlend() {
        val line = ScreenFixtures.line(en, "blends-1__filled")
        val tap = TapId("lap")
        val patch = StylePatch(layout = Layout.HEADER)
        val start = line.ui.copy(
            fields = line.ui.fields.mapIndexed { i, field ->
                if (i == 0) field.copy(tap = tap, style = patch) else field
            },
        )
        val editor = FakeEditor(start)
        val stop = BlendsScreen.build(line.ctx(editor)).stops.single { it.id.id == "b1" }
        assertEquals(1, stop.press(line.ctx(editor))?.pop)
        assertEquals(
            FieldConfig(ValueIds.AVERAGE_SPEED_LAP, ValueIds.AVERAGE_SPEED, tap, patch),
            editor.ui.fields[0],
        )
        assertEquals(start.fields.drop(1), editor.ui.fields.drop(1))
    }

    /** The page reads and writes the Blend of its route. */
    @Test
    fun thePageFillsTheBlendOfItsRoute() {
        val line = ScreenFixtures.line(en, "blends-1__fresh")
        val editor = FakeEditor(line.ui)
        val route = Route(ScreenId.BLENDS, Slot(4))
        val stop = BlendsScreen.build(line.ctx(editor, route)).stops.single { it.id.id == "b0" }
        val outcome: Outcome? = stop.press(line.ctx(editor, route))
        assertEquals(FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED), editor.ui.fields[3])
        assertEquals(line.ui.fields.take(3), editor.ui.fields.take(3))
        assertEquals(1, outcome?.pop)
    }
}

/**
 * Replays [walk] through the engine with the [real] screens; every other page shows its fixture
 * lines. Returns the first step whose frame is not the recorded one, `null` when none differs.
 */
internal fun replayOn(walk: Walk, real: Map<ScreenId, Screen<BuildCtx>>): String? {
    val fixture = FixtureWalk(walk)
    val engine = ShellEngine(
        ScreenRegistry<BuildCtx> { route ->
            real[(route as Route).screen] ?: fixture.screen(route)
        },
    )
    var state = fixture.start
    walk.steps.forEachIndexed { i, step ->
        fixture.step = i
        val at = "${walk.where}, step ${i + 1} (${step.event})"
        val reduced = try {
            engine.reduce(state, step.event, fixture::ctx)
        } catch (e: FixtureMiss) {
            return "$at: ${e.message}"
        } catch (e: IllegalStateException) {
            return "$at: threw ${e.message}"
        }
        val got = fixture.frameOf(reduced)
        if (got != step.frame) return "$at: expected ${step.frame}, got $got"
        state = reduced.state
    }
    return null
}

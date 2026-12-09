package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.StopId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `setup1` and `presets` against every fixture line of theirs, and what no line holds: the scale
 * of a card, the Next pill of `setup1`, and `setup1` with a style that no preset matches. Where
 * the cards stand and where Next goes: [SetupFlowTest].
 */
class PresetsScreenTest {
    @Test
    fun bothPagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(ScreenId.SETUP1, ScreenId.PRESETS)
        println("setup1, presets: $lines fixture lines equal")
    }

    /** One field a card, all at one scale: as large as the page lets them be, 80 % at most. */
    @Test
    fun theCardsDrawTheirFieldAtEightyPercentAtMost() =
        eachLine(ScreenId.SETUP1, ScreenId.PRESETS) { _, frame ->
            val cards = frame.elements.filterIsInstance<FieldOptionCard>()
            assertEquals(6, cards.size)
            assertTrue(cards.all { it.scale in 0.5..0.8 && it.fields.size == 1 })
            assertEquals(1, cards.map { it.scale }.toSet().size)
        }

    @Test
    fun setup1GoesOnWithAnArrow() = eachLine(ScreenId.SETUP1) { _, frame ->
        frame.assertNext(MarkIds.NEXT)
    }

    /** No card is selected, the page starts on the first, and every card's pill is Select. */
    @Test
    fun setup1WithAStyleNoPresetMatches() {
        val line = ScreenFixtures.line(Lang("en"), "setup1__fresh")
        val style = line.ui.style.copy(
            layout = Layout.HEADER,
            secondarySide = Side.RIGHT,
            secondaryLine = Line.ABOVE,
        )
        assertNull(Presets.match(style))
        // Widths by length: the fixtures' widths predate the cards' short names.
        val ctx = line.ctx(FakeEditor(line.ui.copy(style = style)))
        val frame = PresetsScreen.build(HomeFieldChecks.measuredByLength(ctx))
        assertTrue(frame.elements.filterIsInstance<FieldOptionCard>().none { it.selected })
        assertEquals(StopId("p0"), frame.start)
        val cards = frame.stops.filter { it.id.id.startsWith("p") }
        assertEquals(6, cards.size)
        assertTrue(cards.all { it.pill == PillWord.SELECT })
    }
}

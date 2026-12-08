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
 * of a card, the Next pill of `setup1`, and `setup1` with a style that no preset matches.
 */
class PresetsScreenTest {
    @Test
    fun bothPagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(ScreenId.SETUP1, ScreenId.PRESETS)
        println("setup1, presets: $lines fixture lines equal")
    }

    @Test
    fun theCardsDrawTheirFieldAtSeventyPercent() =
        eachLine(ScreenId.SETUP1, ScreenId.PRESETS) { _, frame ->
            val cards = frame.elements.filterIsInstance<FieldOptionCard>()
            assertEquals(6, cards.size)
            assertTrue(cards.all { it.scale == 0.7 && it.fields.size == 1 })
        }

    @Test
    fun setup1GoesOnWithAnArrow() = eachLine(ScreenId.SETUP1) { _, frame ->
        frame.assertNext(MarkIds.NEXT)
    }

    /**
     * A caption on two lines makes its row of cards 165 high, both cards of it, and a row of
     * one-line captions stays 150; each row is 11 px under the one before. At 8 px a character
     * the caption's 184 px hold 23: only "Baseline, second in colour" breaks. The line under the
     * heading takes two lines of small text there, 64 px where its box is 50, so the cards start
     * at 184.
     */
    @Test
    fun aCaptionOnTwoLinesMakesItsRowTaller() {
        val line = ScreenFixtures.line(Lang("en"), "setup1__fresh")
        val frame = PresetsScreen.build(HomeFieldChecks.measuredByLength(line.ctx(), 8.0))
        val cards = frame.elements.filterIsInstance<FieldOptionCard>()
        // Row 2, Baseline and Header second in colour, breaks its captions (KE-99's order).
        assertEquals(listOf(1, 1, 2, 2, 1, 1), cards.map { it.caption.size })
        assertEquals(listOf(150.0, 150.0, 165.0, 165.0, 150.0, 150.0), cards.map { it.rect.h })
        assertEquals(listOf(184.0, 184.0, 345.0, 345.0, 521.0, 521.0), cards.map { it.rect.y })
        assertEquals(165.0, FieldOptionCard.cornerHeight(2, 150.0), 0.0)
        assertEquals(150.0, FieldOptionCard.cornerHeight(1, 150.0), 0.0)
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
        val frame = PresetsScreen.build(line.ctx(FakeEditor(line.ui.copy(style = style))))
        assertTrue(frame.elements.filterIsInstance<FieldOptionCard>().none { it.selected })
        assertEquals(StopId("p0"), frame.start)
        val cards = frame.stops.filter { it.id.id.startsWith("p") }
        assertEquals(6, cards.size)
        assertTrue(cards.all { it.pill == PillWord.SELECT })
    }
}

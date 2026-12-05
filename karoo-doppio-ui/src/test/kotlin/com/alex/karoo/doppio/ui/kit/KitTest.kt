package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The kit's helpers on hand-made inputs: the column, the title bar and back pill, the builders. */
class KitTest {
    private val ui = TestUi()

    private fun text(id: String, h: Double, x: Double = 24.0, w: Double = 432.0) =
        Text(ElementId(id), RectPx(x, 0.0, w, h), style = TextStyle.BODY, lines = listOf(id))

    private fun stop(id: String, isNext: Boolean = false) =
        Stop<Unit>(
            StopId(id), ElementId(id), isNext = isNext, pill = null, spoken = Speak.button(id),
            press = { null },
        )

    @Test
    fun theColumnAddsDownwardsWithTheGapGiven() {
        val col = Column<Unit>(ui, 100)
        col.add(text("a", 40.0), 10)
        col.add(text("b", 20.0))
        col.add(text("c", 30.0), 16)
        assertEquals(listOf(100.0, 150.0, 170.0), col.elements.map { it.rect.y })
        assertEquals(216.0, col.y, 0.0)
    }

    /** An element keeps its own x and width: a row across the screen. */
    @Test
    fun theColumnKeepsAnElementsOwnXAndWidth() {
        val col = Column<Unit>(ui, 76)
        col.add(text("row", 103.0, x = 0.0, w = 480.0))
        col.add(Text(ElementId("t"), Column.rect(30.0), style = TextStyle.SMALL, lines = listOf()))
        assertEquals(RectPx(0.0, 76.0, 480.0, 103.0), col.elements[0].rect)
        assertEquals(RectPx(24.0, 179.0, 432.0, 30.0), col.elements[1].rect)
    }

    @Test
    fun theFrameSumsTheHeightAndPutsNextLast() {
        val col = Column<Unit>(ui, 600)
        col.put(bar("TITLE"))
        col.add(text("low", 200.0))
        col.stop(stop("next", isNext = true))
        col.stop(stop("a"))
        val frame = col.frame()
        assertEquals("test", frame.id)
        assertEquals(600 + 200 + 137, frame.contentHeight)
        assertEquals(listOf("a", "next"), frame.stops.map { it.id.id })
        assertEquals(StopId("a"), frame.start)
        assertTrue(frame.hasBar)
    }

    @Test
    fun aShortPageIsTheScreensHeightAndFixedElementsDoNotCount() {
        val col = Column<Unit>(ui, 72)
        col.put(back(ui))
        col.add(text("t", 40.0))
        val frame = col.frame(start = null)
        assertEquals(800, frame.contentHeight)
        assertFalse(frame.hasBar)
        assertNull(frame.start)
    }

    @Test
    fun theTitleBarIsFixedAcrossTheTopAndSpokenAsAHeading() {
        val bar = bar("HOUSE BLENDS")
        assertEquals(TitleBar(ElementId("bar"), RectPx(0.0, 0.0, 480.0, 56.0), true, "HOUSE BLENDS",
            Spoken("House blends", null, SpokenRole.HEADING)), bar)
        assertEquals("Mine", bar("MINE", "Mine").spoken?.label)
    }

    /** The back pill carries its word and label always; it draws the word with Text on buttons. */
    @Test
    fun theBackPillTakesItsWordsFromTheTexts() {
        listOf(false, true).forEach { words ->
            val pill = back(TestUi(buttonText = words))
            assertEquals(ElementId("back"), pill.id)
            assertEquals(RectPx(0.0, 683.0, 100.0, 100.0), pill.rect)
            assertTrue(pill.fixed)
            assertEquals(PillSide.BACK, pill.side)
            assertEquals(MarkIds.BACK, pill.icon)
            assertEquals("Back", pill.word)
            assertEquals(words, pill.showWord)
            assertFalse(pill.isStatic)
            assertEquals(Spoken("Go back", null, SpokenRole.BUTTON), pill.spoken)
        }
    }

    @Test
    fun sentenceCaseKeepsTheFirstCharacter() {
        assertEquals("What’s new", sentenceCase("WHAT’S NEW"))
        assertEquals("Ліцензії", sentenceCase("ЛІЦЕНЗІЇ"))
        assertEquals("", sentenceCase(""))
    }

    /** Label, state, role, then position; each kind from its words. */
    @Test
    fun theBuildersGiveLabelStateRoleThenPosition() {
        assertEquals(Spoken("Next", null, SpokenRole.BUTTON), Speak.button("Next"))
        assertEquals(Spoken("Main", "selected", SpokenRole.OPTION, "option 1 of 2"),
            Speak.option(ui, "Main", true, ui.texts.positionOption(1, 2)))
        val group = ui.texts.positionOptionGroup(4, 6, "Power")
        assertEquals(
            Spoken("Avg power", "used", SpokenRole.OPTION, "option 4 of 6, Power"),
            Speak.option(ui, "Avg power", true, group, state = "used"),
        )
        val sw = SpokenRole.SWITCH
        assertEquals(Spoken("Updates", "on", sw), Speak.switch(ui, "Updates", on = true))
        assertEquals(Spoken("Updates", "off", sw), Speak.switch(ui, "Updates", on = false))
        assertEquals(Spoken("Tint", "greyed", sw), Speak.switch(ui, "Tint", true, "greyed"))
        assertEquals(
            Spoken("Speed, 4 blends", "collapsed", SpokenRole.BUTTON),
            Speak.section(ui, "Speed", "4 blends", false),
        )
        val heading = SpokenRole.HEADING
        assertEquals(Spoken("Lap, 7 values", null, heading), Speak.band(ui, "Lap", "7 values"))
        assertEquals(Spoken("About", null, heading), Speak.band(ui, "About", null))
        val position = "category 2 of 9"
        val button = SpokenRole.BUTTON
        val picked = Speak.chip(ui, "Power", 2, 9, true)
        assertEquals(Spoken("Power", "alone", button, position), picked)
        assertEquals(Spoken("Power", null, button, position), Speak.chip(ui, "Power", 2, 9, false))
        assertEquals(SpokenRole.IMAGE, Speak.image("x").role)
        assertEquals(SpokenRole.TEXT, Speak.text("x").role)
    }

    /** Equal shares while every word fits; a long word takes its own width plus 20 at each side. */
    @Test
    fun segmentedOptionsShareTheRoomByTheirWords() {
        val m = object : TextMeasure {
            override fun width(text: String, style: TextStyle) = text.length * 10.0
        }
        val room = 432.0 - 10 - 16
        assertEquals(List(3) { room / 3 }, segWidths(listOf("A", "B", "C"), room, m))
        val wide = segWidths(listOf("A", "W".repeat(12), "C"), room, m)
        assertEquals(120.0 + 40, wide[1], 1e-9)
        assertEquals((room - 160) / 2, wide[0], 1e-9)
        assertEquals(room, wide.sum(), 1e-9)
        // Too long for 20 px each: the padding is what is left, the same at every side.
        val tight = segWidths(listOf("W".repeat(15), "W".repeat(15), "W".repeat(5)), room, m)
        assertEquals(room, tight.sum(), 1e-9)
        val pad = (room - 350) / 6
        listOf(150 + 2 * pad, 150 + 2 * pad, 50 + 2 * pad).zip(tight).forEach { (want, got) ->
            assertEquals(want, got, 1e-9)
        }
    }
}

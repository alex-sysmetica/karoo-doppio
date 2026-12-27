package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/** The height rules of the boxes that hold titles and second lines. */
class HeightsTest {
    @Test
    fun thePitchesAreTheTextStyles() {
        assertEquals(36.0, TextStyle.TITLE.pitchPx, 0.0)
        assertEquals(30.0, TextStyle.SUB.pitchPx, 0.0)
    }

    /** 103 while title and second line take one line each; +36 a title line, +30 a sub line. */
    @Test
    fun aRowIs103UntilItsLinesNeedMore() {
        assertEquals(103.0, Heights.row(1, 1), 0.0)
        assertEquals(103.0, Heights.row(1, 0), 0.0)
        assertEquals(107.0, Heights.row(2, 0), 0.0)
        assertEquals(133.0, Heights.row(1, 2), 0.0)
        assertEquals(139.0, Heights.row(2, 1), 0.0)
        assertEquals(163.0, Heights.row(1, 3), 0.0)
        assertEquals(169.0, Heights.row(2, 2), 0.0)
        assertEquals(143.0, Heights.row(3, 0), 0.0)
    }

    /** The rule itself: max(103, ceil(35 + 36t + (s > 0 ? 2 + 30s : 0))). */
    @Test
    fun theRowRuleForEveryCount() {
        for (t in 1..4) {
            for (s in 0..4) {
                val sub = if (s > 0) 2 + 30 * s else 0
                val rule = maxOf(103, 35 + 36 * t + sub).toDouble()
                assertEquals("$t + $s", rule, Heights.row(t, s), 0.0)
            }
        }
    }

    @Test
    fun aCardIs124UntilItsLinesNeedMore() {
        assertEquals(124.0, Heights.card(1, 1), 0.0)
        assertEquals(124.0, Heights.card(2, 1), 0.0)
        assertEquals(124.0, Heights.card(1, 2), 0.0)
        assertEquals(153.0, Heights.card(2, 2), 0.0)
        assertEquals(225.0, Heights.card(4, 2), 0.0)
    }

    /** Border 2 and padding 8 over and under the lines. */
    @Test
    fun anOptionHasItsListsHeightOrItsLines() {
        assertEquals(88.0, Heights.option(1, 1, min = 84), 0.0)
        assertEquals(88.0, Heights.option(1, 0, min = 88), 0.0)
        assertEquals(124.0, Heights.option(2, 1, min = 84), 0.0)
        assertEquals(118.0, Heights.option(1, 2, min = 108), 0.0)
        assertEquals(108.0, Heights.option(1, 1, min = 108), 0.0)
    }

    /** An option of a list on grey: 12 over and 10 under the lines, and no least height. */
    @Test
    fun anOptionOnGreyIsAsHighAsItsLines() {
        assertEquals(90.0, Heights.listOption(1, 1), 0.0)
        assertEquals(126.0, Heights.listOption(2, 1), 0.0)
        assertEquals(156.0, Heights.listOption(2, 2), 0.0)
    }

    /** A tag after a title or a second line takes no room of its own, one under them a line. */
    @Test
    fun aTagTakesALineOnlyUnderTheOthers() {
        fun tag(at: TagAt) = Tag(MarkIds.AUTO_SWITCH, "Auto-switch", at)
        for (at in listOf(TagAt.TITLE, TagAt.SUB)) {
            assertEquals(Heights.row(1, 1), Heights.row(1, 1, tag(at)), 0.0)
            assertEquals(Heights.listOption(1, 1), Heights.listOption(1, 1, tag(at)), 0.0)
        }
        val below = tag(TagAt.BELOW)
        assertEquals(40.0, Heights.TAG_LINE, 0.0)
        assertEquals(143.0, Heights.row(1, 1, below), 0.0)
        // On a card a tag is always under the lines, and each one more takes 34.
        assertEquals("one line of each leaves room", 127.0, Heights.card(1, 1, tags = 1), 0.0)
        assertEquals(193.0, Heights.card(2, 2, tags = 1), 0.0)
        assertEquals(227.0, Heights.card(2, 2, tags = 2), 0.0)
        assertEquals(161.0, Heights.card(1, 1, tags = 2), 0.0)
        assertEquals(130.0, Heights.listOption(1, 1, below), 0.0)
    }

    @Test
    fun theHintCardAndTheSwitchBox() {
        assertEquals(104.0, Heights.hint(1, 1), 0.0)
        assertEquals(134.0, Heights.hint(1, 2), 0.0)
        assertEquals(64.0, Heights.switchBox(1), 0.0)
        assertEquals(88.0, Heights.switchBox(2), 0.0)
    }

    /** Body text at 24 × 1.38 = 33.12 a line, a step's at 24 × 1.3 = 31.2, each rounded up. */
    @Test
    fun bodyTextAndStepsTakeTheirLinesRoundedUp() {
        assertEquals(34.0, Heights.bodyText(1), 0.0)
        assertEquals(67.0, Heights.bodyText(2), 0.0)
        assertEquals(100.0, Heights.bodyText(3), 0.0)
        assertEquals(63.0, Heights.stepText(2), 0.0)
        assertEquals(94.0, Heights.stepText(3), 0.0)
    }

    /** A setting's name: 34 × 1.2 = 40.8 a line, rounded up, as its boxes are sized. */
    @Test
    fun aTextTakesItsStylesPitchALineRoundedUp() {
        assertEquals(41.0, Heights.text(TextStyle.LABEL, 1), 0.0)
        assertEquals(82.0, Heights.text(TextStyle.LABEL, 2), 0.0)
        assertEquals(Heights.bodyText(3), Heights.text(TextStyle.BODY, 3), 0.0)
    }

    /** A callout: its title's line of 26 × 1.2 and its small lines, never under 80. */
    @Test
    fun aCalloutIs80UntilItsLinesNeedMore() {
        assertEquals(80.0, Heights.callout(1), 0.0)
        assertEquals(95.0, Heights.callout(2), 0.0)
        assertEquals(127.0, Heights.callout(3), 0.0)
    }

    /** An intro tile: 14 px over and under its lines, never under 128. */
    @Test
    fun anIntroTileIs128UntilItsLinesNeedMore() {
        assertEquals(128.0, Heights.tile(1, 2), 0.0)
        assertEquals(156.0, Heights.tile(1, 3), 0.0)
        assertEquals(162.0, Heights.tile(2, 2), 0.0)
    }
}

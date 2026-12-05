package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one line breaker on hand-made widths: 10 px a character. */
class LinesTest {
    private fun split(text: String, width: Double, measure: TenPx = TenPx()) =
        Lines.split(text, TextStyle.BODY, width, measure)

    @Test
    fun greedyByWord() {
        assertEquals(listOf("one two", "three"), split("one two three", 80.0))
        assertEquals(listOf("one two three"), split("one two three", 130.0))
    }

    @Test
    fun aWordWiderThanTheLineStaysWholeOnItsOwnLine() {
        assertEquals(listOf("a", "unbreakable", "b"), split("a unbreakable b", 50.0))
    }

    @Test
    fun aNewLineIsAForcedBreakAndEachPartBreaksAlone() {
        assertEquals(listOf("one", "two three", "four"), split("one\ntwo three four", 90.0))
    }

    /** It never measures the first word of a line alone, as the design's breaker does not. */
    @Test
    fun itAsksOnlyALineWithTheNextWord() {
        val m = TenPx()
        split("one two three", 80.0, m)
        assertEquals(listOf("one two", "one two three"), m.asked)
    }

    @Test
    fun kanaAndCjkBreakByCharacter() {
        assertEquals(listOf("あいう", "えお"), split("あいうえお", 30.0))
    }

    /** The break that would open a line with 、 moves back: the character before goes down. */
    @Test
    fun noLineStartsWithAClosingMarkOrASmallKana() {
        assertEquals(listOf("あいう", "え、お"), split("あいうえ、お", 40.0))
        listOf('、', '。', '，', '．', 'ー', '）', '」', 'ゃ', 'ッ', 'ヶ').forEach { mark ->
            val lines = split("あいう${mark}えお", 30.0)
            assertTrue("$mark: $lines", lines.drop(1).none { it.first() == mark })
            assertEquals("あいう${mark}えお", lines.joinToString(""))
        }
    }

    @Test
    fun theBreakMovesBackOverSeveralMarks() {
        assertEquals(listOf("あい", "う」。え"), split("あいう」。え", 40.0))
    }

    /** A run of Latin letters inside Japanese is one word: never cut, also at a line's end. */
    @Test
    fun aLatinRunInJapaneseStaysWhole() {
        assertEquals(listOf("コードは", "GitHubにあ", "ります"), split("コードはGitHubにあります", 80.0))
        // A run wider than the line stays whole on its own line.
        assertEquals(listOf("あ", "GitHub", "い"), split("あGitHubい", 30.0))
    }

    @Test
    fun aTextWithoutKanaOrCjkHasNoMarkRule() {
        assertEquals(listOf("a", "),", "b"), split("a ), b", 30.0))
    }

    @Test
    fun theMarksAreTheContractsSet() {
        "、。，．ー）」』】〕〉》・：；？！ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ".codePoints().forEach {
            assertTrue(String(Character.toChars(it)), it in Lines.NO_LINE_START)
        }
        assertFalse('あ'.code in Lines.NO_LINE_START)
        assertFalse('（'.code in Lines.NO_LINE_START)
    }
}

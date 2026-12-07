package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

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

    /**
     * It never measures the first word of a line alone, as the design's breaker does not. The
     * balance pass asks the same kind of line: "one two" no longer fits under 70, so "two" starts
     * a line and "two three" is asked.
     */
    @Test
    fun itAsksOnlyALineWithTheNextWord() {
        val m = TenPx()
        split("one two three", 80.0, m)
        assertEquals(listOf("one two", "one two three", "one two", "two three"), m.asked)
        assertTrue(m.asked.all { ' ' in it })
    }

    /** A word alone on the last line moves up a word from the line above. */
    @Test
    fun aWrappedTextIsBalanced() {
        assertEquals(listOf("one two three", "four five"), split("one two three four five", 190.0))
        assertEquals(listOf("aaa bbb", "ccc ddd"), split("aaa bbb ccc ddd", 110.0))
    }

    /** The count of lines is the greedy count: balance never adds a line. */
    @Test
    fun balanceKeepsTheLineCount() {
        // Greedy at 90: "two three" / "four"; under 90 it takes three lines, so it stays.
        assertEquals(listOf("one", "two three", "four"), split("one\ntwo three four", 90.0))
        assertEquals(listOf("one two", "three"), split("one two three", 80.0))
    }

    /** Up to six lines a part is balanced; on seven it breaks greedily. */
    @Test
    fun aPartOnMoreThanSixLinesBreaksGreedily() {
        // One-letter words: eight to a line of 150 px, seven to a line of 130 px.
        val six = split(List(41) { "a" }.joinToString(" "), 150.0)
        assertEquals(listOf(7, 7, 7, 7, 7, 6), six.map { it.split(' ').size })
        val seven = split(List(49) { "a" }.joinToString(" "), 150.0)
        assertEquals(listOf(8, 8, 8, 8, 8, 8, 1), seven.map { it.split(' ').size })
    }

    /** Each part between forced breaks is balanced on its own. */
    @Test
    fun eachPartIsBalancedAlone() {
        assertEquals(
            listOf("one two three", "four five", "six"),
            split("one two three four five\nsix", 190.0),
        )
    }

    /** Japanese keeps its greedy break: only the word breaker is balanced. */
    @Test
    fun kanaIsNotBalanced() {
        assertEquals(listOf("あいうえ", "お"), split("あいうえお", 40.0))
    }

    /**
     * The balanced lines are the greedy lines at the narrowest width that keeps the greedy count,
     * found here by trying every width: on texts of random words and widths.
     */
    @Test
    fun balancedIsGreedyAtTheNarrowestWidthThatKeepsTheCount() {
        val random = Random(89)
        repeat(500) {
            val words = List(random.nextInt(1, 30)) { "x".repeat(random.nextInt(1, 9)) }
            val text = words.joinToString(" ")
            val width = random.nextInt(3, 40) * 10.0
            val greedy = greedy(words, width)
            val expected = if (greedy.size in 2..Lines.BALANCE_MAX) {
                generateSequence(0.0) { it + 10.0 }
                    .map { greedy(words, it) }
                    .first { it.size == greedy.size }
            } else {
                greedy
            }
            assertEquals("\"$text\" at $width", expected, split(text, width))
        }
    }

    /** The plain greedy breaker at 10 px a character, as the reference. */
    private fun greedy(words: List<String>, width: Double): List<String> {
        val out = mutableListOf<String>()
        var line = ""
        words.forEach { word ->
            line = when {
                line.isEmpty() -> word
                (line.length + 1 + word.length) * 10.0 <= width -> "$line $word"
                else -> {
                    out += line
                    word
                }
            }
        }
        return out + line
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

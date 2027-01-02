package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * The one line breaker on hand-made widths: 10 px a character. In a title, which is balanced, but
 * where a test says body text, which fills its lines.
 */
class LinesTest {
    private fun split(text: String, width: Double, measure: TenPx = TenPx()) =
        Lines.split(text, TextStyle.TITLE, width, measure)

    private fun body(text: String, width: Double) =
        Lines.split(text, TextStyle.BODY, width, TenPx())

    /** Body text fills each line, a last word alone included, where a title balances (KE-105). */
    @Test
    fun bodyTextFillsItsLines() {
        assertEquals(listOf("one two three four", "five"), body("one two three four five", 190.0))
        assertEquals(listOf("aaa bbb ccc", "ddd"), body("aaa bbb ccc ddd", 110.0))
        assertEquals(listOf("one two three", "four five"), split("one two three four five", 190.0))
        for (style in listOf(TextStyle.BODY, TextStyle.LEAD, TextStyle.SMALL)) {
            assertTrue(style.name, style in Lines.FILLED)
        }
    }

    /** A part that goes over a break is on both lines; of two the same it is the one meant. */
    @Test
    fun theLinesThatHoldAPartOfTheText() {
        fun on(text: String, width: Double, part: IntRange): List<String> {
            val lines = split(text, width)
            return lines.zip(Lines.partOn(lines, text, part)) { line, at -> line.substring(at) }
        }
        val text = "speed heart rate speed"
        assertEquals(listOf("speed heart", "rate speed"), split(text, 120.0))
        assertEquals(listOf("heart", "rate"), on(text, 120.0, 6..15))
        assertEquals(listOf("speed", ""), on(text, 120.0, 0..4))
        assertEquals(listOf("", "speed"), on(text, 120.0, 17..21))
        assertEquals(listOf("heart rate"), on(text, 300.0, 6..15))
        assertEquals("a long word that breaks", listOf("defg", "hi"), on("abcdefghi", 70.0, 3..8))
        assertEquals("by character", listOf("度", "と"), on("速度と心拍", 20.0, 1..2).take(2))
    }

    @Test
    fun greedyByWord() {
        assertEquals(listOf("one two", "three"), split("one two three", 80.0))
        assertEquals(listOf("one two three"), split("one two three", 130.0))
    }

    /** What is left of the word starts the next line, and the next word joins it. */
    @Test
    fun aWordWiderThanTheLineBreaksAtTheLastCharacterThatFits() {
        assertEquals(listOf("a", "unbre", "akabl", "e b"), split("a unbreakable b", 50.0))
    }

    /** No web address runs off the screen: it breaks after its last `/` that fits. */
    @Test
    fun aLongAddressBreaksAfterItsLastSlashThatFits() {
        assertEquals(
            listOf("https://github.com/", "org/repo"),
            split("https://github.com/org/repo", 200.0),
        )
        assertEquals(
            listOf("https://github.com/", "org/repo is here"),
            split("https://github.com/org/repo is here", 200.0),
        )
    }

    @Test
    fun aLongWordBreaksAfterAColonToo() {
        assertEquals(listOf("key:value:", "more"), split("key:value:more", 100.0))
    }

    /** A part between two breaks that is wider than the line breaks by character. */
    @Test
    fun aLongPartBetweenSlashesBreaksByCharacter() {
        assertEquals(listOf("a/", "bcdef", "ghij/", "k"), split("a/bcdefghij/k", 50.0))
    }

    /** A word as wide as the line fits: only a wider one breaks. */
    @Test
    fun aWordAsWideAsTheLineStaysWhole() {
        assertEquals(listOf("abcde", "fg"), split("abcde fg", 50.0))
    }

    @Test
    fun aNewLineIsAForcedBreakAndEachPartBreaksAlone() {
        assertEquals(listOf("one", "two three", "four"), split("one\ntwo three four", 90.0))
    }

    /**
     * It asks a line with its next word, and in the first pass a line of one word alone, to find
     * a word wider than the line: "three". The balance pass asks the same kind of line: "one two"
     * no longer fits under 70, so "two" starts a line and "two three" is asked, and no word alone.
     */
    @Test
    fun itAsksALineWithTheNextWordAndOnceALineOfOneWord() {
        val m = TenPx()
        split("one two three", 80.0, m)
        assertEquals(
            listOf("one two", "one two three", "three", "one two", "two three"),
            m.asked,
        )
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
            // At least the widest word: no word breaks.
            val width = random.nextInt(8, 40) * 10.0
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

    /**
     * Balance with words wider than the line: such a word is cut into pieces at the line's
     * width, every piece but its last a line of its own, and the passes after keep those pieces;
     * the rest are the greedy lines at the narrowest width that keeps the count. On random words
     * and widths, many of them with a word wider than the line.
     */
    @Test
    fun aLongWordKeepsItsPiecesWhileTheRestIsBalanced() {
        val random = Random(97)
        var withLongWords = 0
        repeat(500) {
            val words = List(random.nextInt(1, 20)) { "x".repeat(random.nextInt(1, 15)) }
            val text = words.joinToString(" ")
            val width = random.nextInt(3, 12) * 10.0
            if (words.any { it.length * 10.0 > width }) withLongWords++
            val greedy = withPieces(words, width, width)
            val expected = if (greedy.size in 2..Lines.BALANCE_MAX) {
                generateSequence(0.0) { it + 10.0 }
                    .map { withPieces(words, width, it) }
                    .first { it.size == greedy.size }
            } else {
                greedy
            }
            assertEquals("\"$text\" at $width", expected, split(text, width))
        }
        assertTrue("only $withLongWords of 500 with a long word", withLongWords > 250)
    }

    /**
     * The greedy breaker at [limit], 10 px a character, as the reference, where a word wider than
     * [w] is first cut into pieces of [w]: it closes the line before it, and its last piece is the
     * line the next word may join.
     */
    private fun withPieces(words: List<String>, w: Double, limit: Double): List<String> {
        val out = mutableListOf<String>()
        var line = ""
        words.forEach { word ->
            if (word.length * 10.0 > w) {
                if (line.isNotEmpty()) out += line
                val pieces = word.chunked((w / 10).toInt())
                out += pieces.dropLast(1)
                line = pieces.last()
                return@forEach
            }
            line = when {
                line.isEmpty() -> word
                (line.length + 1 + word.length) * 10.0 <= limit -> "$line $word"
                else -> {
                    out += line
                    word
                }
            }
        }
        return out + line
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

    /**
     * A space at a break is dropped, as between two words (KE-163): the space that does not fit,
     * and the one that is the last to fit. A space inside a line stays, and so does one that opens
     * the text.
     */
    @Test
    fun aSpaceAtABreakInJapaneseIsDropped() {
        assertEquals(listOf("あいう", "+ え", "お"), split("あいう + えお", 30.0))
        assertEquals(listOf("あいう", "+ えお"), split("あいう + えお", 40.0))
        assertEquals(listOf("あいう +", "えお"), split("あいう + えお", 50.0))
        assertEquals(listOf("あいう + えお"), split("あいう + えお", 80.0))
        assertEquals(listOf(" あい", "う"), split(" あいう", 30.0))
        // A space before the character that goes down with a mark.
        assertEquals(listOf("あい", "う、え"), split("あい う、え", 40.0))
        // The space is all that is left over: no empty line for it.
        assertEquals(listOf("あいう"), split("あいう ", 30.0))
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

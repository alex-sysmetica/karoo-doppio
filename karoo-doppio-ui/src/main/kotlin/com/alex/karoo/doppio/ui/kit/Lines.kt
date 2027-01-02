package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle

/**
 * The one line breaker: a text split into the lines that fit a width. No view and no other
 * helper breaks a line.
 *
 * - A `\n` is a forced break; each part is broken on its own.
 * - By word, words split at a space. Body text ([FILLED]: page intros and lines under headings,
 *   help, bodies) fills each line before it breaks, a last word alone included, as a balanced
 *   line under a heading left half the screen free (KE-105). Every other style is balanced: a
 *   part that takes two to [BALANCE_MAX] lines keeps that many lines at the narrowest width that
 *   still holds them, as CSS `text-wrap: balance` does, so no word sits alone on a last line. A
 *   part on more lines breaks greedily. See [byWord] for how the narrowest width is found.
 * - A part with kana or CJK characters breaks by character, greedily, as Chrome breaks it with
 *   `line-break: strict`: no line starts with a mark of [NO_LINE_START] (the break moves back
 *   until the next line starts with none of them, the character before the mark going down with
 *   it), and a run of Latin letters stays whole. A space at a break is dropped, as the break by
 *   word drops it (KE-163): no line starts or ends with one there. It is not balanced.
 * - A word wider than the line breaks: after its last `/` or `:` that still fits, else at the
 *   last character that fits, with no hyphen, so a web address never runs off the screen. What
 *   is left of the word starts the next line, and the words after it may join that line.
 *
 * It measures a line with the next word or character added, and a line of one word alone, to
 * find a word wider than the line. A recording of the screens holds exactly these widths: no
 * other breaker decides how the app's text breaks.
 */
object Lines {
    /**
     * The marks that never open a line in a text with kana or CJK characters: closing
     * punctuation, the long vowel mark, the middle dot and the small kana.
     */
    val NO_LINE_START: Set<Int> = (
        "、。，．ー）」』】〕〉》・：；？！" +
            "ぁぃぅぇぉっゃゅょゎ" +
            "ァィゥェォッャュョヮヵヶ"
        ).codePoints().toArray().toSet()

    /** The most lines a part may take and still be balanced. A longer part breaks greedily. */
    const val BALANCE_MAX = 6

    /** The styles of body text, which fill their lines instead of balancing them. */
    val FILLED: Set<TextStyle> = setOf(TextStyle.BODY, TextStyle.LEAD, TextStyle.SMALL)

    /** The lines of [text] in [style] that fit [widthPx]. */
    fun split(text: String, style: TextStyle, widthPx: Double, measure: TextMeasure): List<String> =
        text.split('\n').flatMap { part ->
            if (CJK.containsMatchIn(part)) {
                byCharacter(part, style, widthPx, measure)
            } else {
                byWord(part, style, widthPx, measure)
            }
        }

    /**
     * The part of each of [lines], those [text] was broken into, that holds the characters [part]
     * of the text; an empty range on a line without one. For words that are drawn in a colour of
     * their own (KE-242).
     */
    fun partOn(lines: List<String>, text: String, part: IntRange): List<IntRange> {
        var at = 0
        return lines.map { line ->
            // A line is a piece of the text: only the space at a break is left out.
            val start = text.indexOf(line, at)
            at = start + line.length
            val from = maxOf(part.first - start, 0)
            val to = minOf(part.last - start, line.lastIndex)
            if (from <= to) from..to else IntRange.EMPTY
        }
    }

    /**
     * The words of [part] on balanced lines. First greedily at [w]; while that gives two to
     * [BALANCE_MAX] lines, again greedily on a line that must be narrower than the widest line of
     * two or more words so far, for as long as the count of lines stays the same. The last count
     * that held is the answer: the narrowest width that keeps the greedy count. A line of one word
     * never narrows the width, as nothing can move off it.
     *
     * Each pass is the greedy breaker on a narrower limit, so each asks a line with its next
     * word, and the widths it compares are those it asked. The first pass also asks each line of
     * one word alone, to find a word wider than [w]; the passes after it ask no word alone.
     */
    private fun byWord(
        part: String,
        style: TextStyle,
        w: Double,
        measure: TextMeasure,
    ): List<String> {
        val words = part.split(' ')
        val long = LongWords(style, w, measure)
        var best = greedy(words, style, measure, long) { it <= w }
        long.learnt = true
        if (style in FILLED || best.lines.size !in 2..BALANCE_MAX) return best.lines
        while (true) {
            val limit = best.widest ?: break
            val narrower = greedy(words, style, measure, long) { it < limit }
            if (narrower.lines.size != best.lines.size) break
            best = narrower
        }
        return best.lines
    }

    /** Lines broken greedily, and the width of the widest line of two or more words. */
    private class Broken(val lines: List<String>, val widest: Double?)

    /**
     * Greedy by word: a word joins its line while the line with it [fits]. A line of one word
     * wider than the line breaks ([LongWords]); what is left of it is the line the next word may
     * join.
     */
    private fun greedy(
        words: List<String>,
        style: TextStyle,
        measure: TextMeasure,
        long: LongWords,
        fits: (Double) -> Boolean,
    ): Broken {
        val out = mutableListOf<String>()
        var widest: Double? = null
        var line = ""
        // The width of [line] while it holds two or more words; `null` for one word.
        var lineWidth: Double? = null
        fun close() {
            out += line
            lineWidth?.let { widest = maxOf(widest ?: it, it) }
        }
        // A line of one word: all pieces of a long word but the last are lines. True if it broke.
        fun breakLong(): Boolean {
            val pieces = long.piecesOf(line) ?: return false
            out += pieces.dropLast(1)
            line = pieces.last()
            return true
        }
        words.forEach { word ->
            if (line.isEmpty()) {
                line = word
                return@forEach
            }
            val next = "$line $word"
            val width = measure.width(next, style)
            if (fits(width)) {
                line = next
                lineWidth = width
                return@forEach
            }
            if (lineWidth == null && breakLong()) {
                val rest = "$line $word"
                val restWidth = measure.width(rest, style)
                if (fits(restWidth)) {
                    line = rest
                    lineWidth = restWidth
                    return@forEach
                }
            }
            close()
            line = word
            lineWidth = null
        }
        if (lineWidth == null) breakLong()
        close()
        return Broken(out, widest)
    }

    /**
     * The words of a part that are wider than the line [w], and their pieces. The first greedy
     * pass measures each line of one word alone and learns them; every word it put on a line of
     * two or more fits. The balance passes after it only look them up, and ask nothing more.
     */
    private class LongWords(
        private val style: TextStyle,
        private val w: Double,
        private val measure: TextMeasure,
    ) {
        private val pieces = mutableMapOf<String, List<String>>()

        /** Set after the first pass: no word is measured alone any more. */
        var learnt = false

        /** The pieces of [word] when it is wider than the line, else `null`. */
        fun piecesOf(word: String): List<String>? {
            if (learnt || word in pieces) return pieces[word]
            if (measure.width(word, style) <= w) return null
            return longWord(word, style, w, measure).also { pieces[word] = it }
        }
    }

    /**
     * The pieces of a [word] wider than [w]: greedily by its parts, each ending after a `/` or a
     * `:`, so a piece ends after the last of them that still fits; a part wider than the line
     * breaks greedily by character. The last piece is what is left of the word.
     */
    private fun longWord(
        word: String,
        style: TextStyle,
        w: Double,
        measure: TextMeasure,
    ): List<String> {
        val out = mutableListOf<String>()
        var piece = ""
        fun add(token: String) {
            if (piece.isNotEmpty() && measure.width(piece + token, style) <= w) {
                piece += token
                return
            }
            if (piece.isNotEmpty()) out += piece
            piece = token
        }
        LONG_WORD_BREAK.split(word).filter { it.isNotEmpty() }.forEach { part ->
            add(part)
            // Only a piece of one part can be wider than the line: it breaks by character.
            if (piece == part && measure.width(part, style) > w) {
                piece = ""
                part.codePoints().forEach { add(String(Character.toChars(it))) }
            }
        }
        return out + piece
    }

    private fun byCharacter(
        part: String,
        style: TextStyle,
        w: Double,
        measure: TextMeasure,
    ): List<String> {
        val out = mutableListOf<String>()
        var line = mutableListOf<String>()
        tokens(part).forEach { token ->
            val joined = line.joinToString("")
            if (line.isNotEmpty() && measure.width(joined + token, style) > w) {
                val carried = mutableListOf(token)
                // Back until the next line starts with no closing mark; never empty a line.
                while (carried.first().opensNoLine() && line.size > 1) {
                    carried.add(0, line.removeAt(line.lastIndex))
                }
                out += line.joinToString("").trimEnd(' ')
                line = carried.dropWhile { it == SPACE }.toMutableList()
            } else if (line.isNotEmpty() || token != SPACE || out.isEmpty()) {
                line += token
            }
        }
        if (line.isNotEmpty() || out.isEmpty()) out += line.joinToString("")
        return out
    }

    /** The characters of [part], each a token, but a run of Latin letters one token. */
    private fun tokens(part: String): List<String> {
        val out = mutableListOf<String>()
        val run = StringBuilder()
        part.codePoints().forEach { c ->
            if (c.isLatinLetter()) {
                run.appendCodePoint(c)
            } else {
                if (run.isNotEmpty()) out += run.toString().also { run.setLength(0) }
                out += String(Character.toChars(c))
            }
        }
        if (run.isNotEmpty()) out += run.toString()
        return out
    }

    /** A space among the characters of a part. */
    private const val SPACE = " "

    private fun String.opensNoLine(): Boolean = codePointAt(0) in NO_LINE_START

    /** A letter of the Latin alphabet, with or without accents. */
    private fun Int.isLatinLetter(): Boolean = Character.isLetter(this) &&
        Character.UnicodeScript.of(this) == Character.UnicodeScript.LATIN

    /** The places a word wider than the line may break: after a `/` or a `:`. */
    private val LONG_WORD_BREAK = Regex("(?<=[/:])")

    /** Kana, and the CJK ideographs of the extension A and the unified block. */
    private val CJK = Regex("[぀-ヿ㐀-鿿]")
}

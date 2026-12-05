package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle

/**
 * The one line breaker: a text split into the lines that fit a width. No view and no other
 * helper breaks a line.
 *
 * - A `\n` is a forced break; each part is broken on its own.
 * - Greedy by word, words split at a space.
 * - A part with kana or CJK characters breaks by character, as Chrome breaks it with
 *   `line-break: strict`: no line starts with a mark of [NO_LINE_START] (the break moves back
 *   until the next line starts with none of them, the character before the mark going down with
 *   it), and a run of Latin letters stays whole.
 * - A word wider than the line stays whole on its own line.
 *
 * It measures only a line with the next word or character added, never the first word of a line
 * alone, so it asks exactly the widths the design's own line breaker asks.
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

    /** The lines of [text] in [style] that fit [widthPx]. */
    fun split(text: String, style: TextStyle, widthPx: Double, measure: TextMeasure): List<String> =
        text.split('\n').flatMap { part ->
            if (CJK.containsMatchIn(part)) {
                byCharacter(part, style, widthPx, measure)
            } else {
                byWord(part, style, widthPx, measure)
            }
        }

    private fun byWord(
        part: String,
        style: TextStyle,
        w: Double,
        measure: TextMeasure,
    ): List<String> {
        val out = mutableListOf<String>()
        var line = ""
        part.split(' ').forEach { word ->
            val next = if (line.isNotEmpty()) "$line $word" else word
            if (line.isNotEmpty() && measure.width(next, style) > w) {
                out += line
                line = word
            } else {
                line = next
            }
        }
        out += line
        return out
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
                out += line.joinToString("")
                line = carried
            } else {
                line += token
            }
        }
        out += line.joinToString("")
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

    private fun String.opensNoLine(): Boolean = codePointAt(0) in NO_LINE_START

    /** A letter of the Latin alphabet, with or without accents. */
    private fun Int.isLatinLetter(): Boolean = Character.isLetter(this) &&
        Character.UnicodeScript.of(this) == Character.UnicodeScript.LATIN

    /** Kana, and the CJK ideographs of the extension A and the unified block. */
    private val CJK = Regex("[぀-ヿ㐀-鿿]")
}

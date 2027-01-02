package com.alex.karoo.doppio.app.field.view

import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The outline of a row of cards of which some are empty, as the app shows it (KE-221): solid round
 * the cards with values, dashed as the empty cup's ([CupEdge]) round the empty ones. An empty card
 * has dashes over it and under it, and at a side where the field ends or the next card is empty
 * too. Beside a card with values it has that card's solid line. Plain Kotlin, so a JVM test
 * reaches it.
 */
object EmptyCards {
    /**
     * A run of neighbours that are all empty, or that all have values: from [from] to [until] px of
     * the field. [starts], [ends]: it reaches the field's left or right edge. [between]: the left
     * edges of the lines between two of its cards.
     */
    data class Run(
        val empty: Boolean,
        val from: Int,
        val until: Int,
        val starts: Boolean,
        val ends: Boolean,
        val between: List<Int>,
    )

    /**
     * The runs of [cards], which stand side by side, the left one first. Two neighbours share the
     * line between them, so each one's edge follows from the widths of those before it: the outline
     * stands still while cards are on their way to other places (KE-242).
     */
    fun runs(cards: List<PlacedCard>): List<Run> {
        val line = FieldTokensGen.page.borderWidth
        val runs = ArrayList<Run>()
        var x = 0
        for ((i, card) in cards.withIndex()) {
            val empty = card.plan.ops.isEmpty()
            val end = x + (card.plan.w * card.scale).roundToInt()
            val last = runs.lastOrNull()
            if (last != null && last.empty == empty) {
                runs[runs.lastIndex] = last.copy(
                    until = end, ends = i == cards.lastIndex, between = last.between + x,
                )
            } else {
                // The line between a card with values and an empty one is that of the first.
                val from = if (empty && i > 0) x + line else x
                if (last?.empty == true) {
                    runs[runs.lastIndex] = last.copy(until = last.until - line)
                }
                runs += Run(empty, from, end, i == 0, i == cards.lastIndex, emptyList())
            }
            x = end - line
        }
        return runs
    }

    /**
     * The length of the dashed line of an empty [run] in a field [h] px high that goes round the
     * field's one end, or of each of the two that go over and under a run in the middle. [r]: the
     * radius of the line's corners.
     */
    fun lengthOf(run: Run, h: Int, r: Float = CupEdge.radius): Float {
        val wide = (run.until - run.from).toFloat()
        if (!run.starts && !run.ends) return wide
        val inset = CupEdge.INSET
        return 2 * (wide - inset - r) + (h - 2 * inset - 2 * r) + PI.toFloat() * r
    }

    /**
     * The words of an empty card on one line, or on two where they are wider than [room] px and a
     * break makes the widest line narrower. [width]: that of a text at its own size.
     */
    fun lines(words: String, room: Float, width: (String) -> Float): List<String> {
        if (width(words) <= room) return listOf(words)
        val two = words.indices.filter { words[it] == ' ' }
            .map { listOf(words.substring(0, it), words.substring(it + 1)) }
        return two.minByOrNull { lines -> lines.maxOf(width) } ?: listOf(words)
    }

    /** The dash and the gap for a line of [length] that starts and ends with a whole dash. */
    fun intervals(length: Float): FloatArray {
        val period = CupEdge.DASH + CupEdge.GAP
        val n = max(1, ((length + CupEdge.GAP) / period).roundToInt())
        val stretch = length / (n * period - CupEdge.GAP)
        return floatArrayOf(CupEdge.DASH * stretch, CupEdge.GAP * stretch)
    }
}

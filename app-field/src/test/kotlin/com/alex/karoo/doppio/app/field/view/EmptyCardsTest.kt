package com.alex.karoo.doppio.app.field.view

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.field.view.EmptyCards.Run
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The outline of a Trio with empty cards (KE-221): 478 px, the lines of its cards at 159, 318. */
class EmptyCardsTest {
    /** `x`: a card with values, `-`: an empty one. */
    private fun cards(which: String) = which.mapIndexed { i, c ->
        val ops = listOf(DrawOp.Poly(listOf(0.0, 0.0), ColourRole.Text)).filter { c == 'x' }
        PlacedCard(159 * i, FieldPlan(160, H, ops, FitInfo.NONE, 0))
    }

    private fun runs(which: String) = EmptyCards.runs(cards(which))

    @Test
    fun aSideIsDashedAtTheFieldsEndAndBesideAnotherEmptyCard() {
        assertEquals(listOf(Run(true, 0, 478, true, true, listOf(159, 318))), runs("---"))
        assertEquals(listOf(Run(false, 0, 478, true, true, listOf(159, 318))), runs("xxx"))
        assertEquals(
            listOf(
                Run(false, 0, 160, true, false, emptyList()),
                Run(true, 160, 478, false, true, listOf(318)),
            ),
            runs("x--"),
        )
    }

    /** The line between a card with values and an empty one is solid: the dashes keep off it. */
    @Test
    fun besideACardWithValuesTheLineIsThatCards() {
        assertEquals(
            listOf(
                Run(false, 0, 160, true, false, emptyList()),
                Run(true, 160, 318, false, false, emptyList()),
                Run(false, 318, 478, false, true, emptyList()),
            ),
            runs("x-x"),
        )
        assertEquals(
            listOf(
                Run(true, 0, 159, true, false, emptyList()),
                Run(false, 159, 319, false, false, emptyList()),
                Run(true, 319, 478, false, true, emptyList()),
            ),
            runs("-x-"),
        )
    }

    /** While cards slide to other places the outline is that of the order they go to (KE-242). */
    @Test
    fun theOutlineStandsStillWhileCardsAreOnTheirWay() {
        for (which in listOf("xx-", "-xx", "x--", "--x", "x-x")) {
            val sliding = cards(which).mapIndexed { i, card -> card.copy(x = card.x + 70 - 40 * i) }
            assertEquals(which, runs(which), EmptyCards.runs(sliding))
        }
    }

    @Test
    fun everyLineStartsAndEndsWithAWholeDash() {
        val lengths = listOf("x-x", "--x", "x--", "-x-").flatMap(::runs).filter { it.empty }
            .map { EmptyCards.lengthOf(it, H) } + H.toFloat()
        for (length in lengths) {
            val (dash, gap) = EmptyCards.intervals(length).toList()
            val dashes = (length + gap) / (dash + gap)
            assertEquals("$length", Math.round(dashes).toFloat(), dashes, 1e-3f)
            assertEquals("$length", CupEdge.DASH / CupEdge.GAP, dash / gap, 1e-4f)
            assertTrue("$length: $dash", dash in 14.5f..17.5f)
        }
    }

    /** A row in small has its cards in small: 79 px from one line to the next (KE-221). */
    @Test
    fun aRowInSmallHasTheSameRunsInSmall() {
        val scale = 238 / 478.0
        val small = cards("x--").map { it.copy(x = Math.round(it.x * scale).toInt(), scale = scale) }
        assertEquals(
            listOf(
                Run(false, 0, 80, true, false, emptyList()),
                Run(true, 80, 238, false, true, listOf(158)),
            ),
            EmptyCards.runs(small),
        )
    }

    /** Two lines only where one is too long, broken where the wider of the two is narrowest. */
    @Test
    fun theWordsBreakOnlyWhereTheyMust() {
        fun lines(words: String, room: Int) = EmptyCards.lines(words, room.toFloat()) { it.length * 10f }
        assertEquals(listOf("Empty cup"), lines("Empty cup", 90))
        assertEquals(listOf("Empty", "cup"), lines("Empty cup", 89))
        assertEquals(listOf("a long", "word it is"), lines("a long word it is", 100))
        assertEquals(listOf("Empty"), lines("Empty", 20))
    }

    /** Both ends of a field have the same dashes. */
    @Test
    fun theTwoEndsAreMirrored() {
        val (left, right) = listOf(runs("--x").first(), runs("x--").last())
        assertEquals(EmptyCards.lengthOf(left, H), EmptyCards.lengthOf(right, H), 1e-3f)
    }

    private companion object {
        const val H = 148
    }
}

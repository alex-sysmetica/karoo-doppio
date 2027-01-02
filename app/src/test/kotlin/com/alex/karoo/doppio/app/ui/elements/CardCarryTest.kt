package com.alex.karoo.doppio.app.ui.elements

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.ui.elements.CardCarry.Companion.GHOST
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A card of a Trio that a finger carries to another place in its row (KE-242). */
class CardCarryTest {
    private fun plan(w: Int, ops: List<DrawOp>, cards: List<PlacedCard> = emptyList()) =
        FieldPlan(w, H, ops, FitInfo.NONE, headerBandPx = 0, cards)

    private fun card(x: Int, name: String, alpha: Double = 1.0) = PlacedCard(
        x,
        plan(W, listOf(DrawOp.Line(name, 0.0, 0.0, 20.0, FACE, ColourRole.Name))),
        alpha,
    )

    private val row = plan(478, emptyList(), listOf(card(0, "a"), card(159, "b"), card(318, "c")))

    private fun FieldPlan.names() = cards.joinToString("") { card ->
        card.plan.ops.joinToString("") { (it as DrawOp.Line).text }
    }

    private fun FieldPlan.xs() = cards.map { it.x }

    /** From each card the finger reaches each place, and the others close up. */
    @Test
    fun theCardGoesToThePlaceItsMiddleIsNearestTo() {
        val orders = listOf(
            listOf("abc", "bac", "bca"), listOf("bac", "abc", "acb"), listOf("cab", "acb", "abc"),
        )
        for (from in 0..2) for (to in 0..2) {
            val carry = CardCarry(row, from)
            val goes = carry.carry((to - from) * 159f, share = 1f)
            assertEquals("$from to $to", from != to, goes)
            assertEquals(to, carry.to)
            for (shown in listOf(carry.row(1f), carry.put())) {
                assertEquals("$from to $to", orders[from][to], shown.names())
                assertEquals(listOf(0, 159, 318), shown.xs())
                assertEquals("the lines stay", row.ops, shown.ops)
            }
            val faint = carry.row(1f).cards.map { it.alpha }
            assertEquals(List(3) { if (it == to) GHOST else 1.0 }, faint)
            assertEquals(listOf(1.0, 1.0, 1.0), carry.put().cards.map { it.alpha })
        }
    }

    /** Between two places the card stays with the one it goes to, so a resting finger shows one. */
    @Test
    fun aFingerBetweenTwoPlacesDoesNotFlicker() {
        val carry = CardCarry(row, 0)
        assertFalse(carry.carry(80f, 1f))
        assertTrue(carry.carry(85f, 1f))
        assertFalse(carry.carry(78f, 1f))
        assertTrue(carry.carry(74f, 1f))
        assertEquals(0, carry.to)
    }

    @Test
    fun itNeverLeavesTheRowByMuch() {
        val carry = CardCarry(row, 1)
        carry.carry(-900f, 1f)
        assertEquals(-159f - CardCarry.OVER, carry.dx)
        assertEquals(0, carry.to)
        carry.carry(900f, 1f)
        assertEquals(159f + CardCarry.OVER, carry.dx)
        assertEquals(2, carry.to)
    }

    /** The others start from where they are, also when the finger turns round on their way. */
    @Test
    fun theOthersGoOnFromWhereTheyAre() {
        val carry = CardCarry(row, 0)
        carry.carry(159f, 1f)
        assertEquals("b has not left yet", listOf(159, 159, 318), carry.row(0f).xs())
        assertEquals(listOf(80, 159, 318), carry.row(.5f).xs())
        carry.carry(0f, share = .5f)
        assertEquals("abc", carry.row(0f).names())
        assertEquals("and turns where it is", listOf(0, 80, 318), carry.row(0f).xs())
        assertEquals(listOf(0, 159, 318), carry.row(1f).xs())
        carry.carry(318f, 1f)
        assertEquals("bca", carry.row(0f).names())
        assertEquals(listOf(159, 318, 318), carry.row(0f).xs())
    }

    @Test
    fun aCardThatGoesBackLeavesTheRowAsItWas() {
        val carry = CardCarry(row, 2)
        carry.carry(-300f, 1f)
        carry.back()
        assertEquals(row, carry.put())
    }

    /** On a card's own page the others are faint: each keeps its strength wherever it goes. */
    @Test
    fun aFaintCardStaysFaint() {
        val page = row.copy(cards = listOf(card(0, "a", .35), card(159, "b"), card(318, "c", .35)))
        val carry = CardCarry(page, 1)
        carry.carry(159f, 1f)
        assertEquals(listOf(.35, .35, 1.0), carry.put().cards.map { it.alpha })
        assertEquals(listOf(.35, .35, GHOST), carry.row(1f).cards.map { it.alpha })
    }

    @Test
    fun onlyACardWithValuesIsLifted() {
        val some = row.copy(cards = row.cards.toMutableList().apply {
            set(1, PlacedCard(159, plan(W, emptyList())))
        })
        assertEquals(0, CardCarry.at(some, 20f, 60f))
        assertNull("an empty card", CardCarry.at(some, 200f, 60f))
        assertEquals(2, CardCarry.at(some, 477f, 0f))
        for ((x, y) in listOf(-1f to 60f, 478f to 60f, 20f to -1f, 20f to H.toFloat())) {
            assertNull("beside the field: $x, $y", CardCarry.at(some, x, y))
        }
        assertNull("one card alone", CardCarry.at(row.cards.first().plan, 20f, 60f))
        val rows = row.copy(cards = row.cards.mapIndexed { i, card -> card.copy(x = 0, y = i * H) })
        assertNull("rows one under the other", CardCarry.at(rows, 20f, 60f))
    }

    private companion object {
        const val W = 160
        const val H = 148
        val FACE = Face.LABEL
    }
}

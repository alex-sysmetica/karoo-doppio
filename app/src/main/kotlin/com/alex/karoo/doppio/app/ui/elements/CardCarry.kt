package com.alex.karoo.doppio.app.ui.elements

import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.model.moved
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A card of the row [plan] on its way to another place (KE-242): a finger has lifted the one at
 * [from] and carries it sideways. It goes to the place [to], the one its middle is nearest to, and
 * the others stand as they will once it is let go there. The lines between the cards are the row's
 * and stay. Lengths are px of the field, unscaled.
 *
 * The picture of each order is made of the cards the engine has planned: a card looks the same in
 * every place, so none of them is planned again while the finger is down. Only in the cells of the
 * map page, 474 px wide, is the middle card 1 px narrower: there a card is that much off until the
 * plan of the new order comes.
 *
 * Plain Kotlin, so a JVM test reaches it.
 */
internal class CardCarry(private val plan: FieldPlan, val from: Int) {
    private val cards = plan.cards

    /** The card in the air, where it was lifted. */
    val card: PlacedCard get() = cards[from]

    /** Where the card in the air goes when the finger leaves now. */
    var to = from
        private set

    /** How far it is from where it was lifted; never past the row's ends by more than [OVER]. */
    var dx = 0f
        private set

    /** Where the left edge of each card was when the cards last set off, in their first order. */
    private var starts = cards.map { it.x.toFloat() }

    /**
     * The finger has carried the card by [by] px in all, the others being at [share] of their way.
     * Whether it goes to another place now: then the others set off anew, from where they are.
     */
    fun carry(by: Float, share: Float): Boolean {
        dx = by.coerceIn(cards.first().x - OVER - card.x, cards.last().x + OVER - card.x)
        val middle = card.x + dx + card.plan.w / 2f
        // At the same way to both it stays where it is going.
        val next = cards.indices.minByOrNull { i ->
            abs(cards[i].x + cards[i].plan.w / 2f - middle) - if (i == to) STAY else 0f
        } ?: to
        if (next == to) return false
        starts = cards.indices.map { leftOf(it, share) }
        to = next
        return true
    }

    /** The cards by their first places, in the order they have with the card at [to]. */
    private val order: List<Int> get() = cards.indices.toList().moved(from, to)

    /** The left edge of the card first at [i], at [share] of its way to its new place. */
    private fun leftOf(i: Int, share: Float): Float =
        starts[i] + (cards[order.indexOf(i)].x - starts[i]) * share

    /**
     * The row while the card is in the air: the others at [share] of their way, from 0 to 1, and
     * the card itself faint in the place it goes to.
     */
    fun row(share: Float): FieldPlan = ghosted(
        plan.copy(
            cards = order.map { i ->
                val x = if (i == from) cards[to].x else leftOf(i, share).roundToInt()
                cards[i].copy(x = x)
            },
        ),
        to,
    )

    /** The card goes back where it came from. */
    fun back() {
        to = from
    }

    /** The left edge of the place [i]. */
    fun placeOf(i: Int): Float = cards[i].x.toFloat()

    /** The row once the card is down at [to]. */
    fun put(): FieldPlan = plan.copy(
        cards = cards.moved(from, to).mapIndexed { place, card -> card.copy(x = cards[place].x) },
    )

    companion object {
        /** How strong a card is drawn in the place it goes to, while it is in the air. */
        const val GHOST = 0.2

        /** How far past the first or the last place a card can be carried, in px. */
        const val OVER = 16f

        /** How much nearer another place has to be before the card goes there, in px. */
        private const val STAY = 8f

        /**
         * The card of [plan] at [x], [y] that a finger can lift; `null` where there is none: beside
         * the field, on an empty card, and in a field that has no row of cards side by side.
         */
        fun at(plan: FieldPlan, x: Float, y: Float): Int? {
            if (plan.cards.size < 2 || plan.cards.any { it.y != 0 }) return null
            if (y < 0 || y >= plan.h) return null
            return plan.cards.indexOfLast { x >= it.x && x < it.right }
                .takeIf { it >= 0 && plan.cards[it].plan.ops.isNotEmpty() }
        }

        /** [row] with its card at [place] faint: it is in the air, or about to come down there. */
        fun ghosted(row: FieldPlan, place: Int): FieldPlan = row.copy(
            cards = row.cards.mapIndexed { i, card ->
                if (i == place) card.copy(alpha = card.alpha * GHOST) else card
            },
        )

        private val PlacedCard.right: Int get() = x + plan.w
    }
}

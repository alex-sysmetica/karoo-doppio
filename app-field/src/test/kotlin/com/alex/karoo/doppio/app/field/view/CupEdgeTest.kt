package com.alex.karoo.doppio.app.field.view

import com.alex.karoo.doppio.app.core.field.PreviewCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class CupEdgeTest {
    @Test
    fun theEdgeIsTheOwnersPickInsideTheCardsOutline() {
        assertEquals(2f, CupEdge.LINE)
        assertEquals(16f, CupEdge.DASH)
        assertEquals(10f, CupEdge.GAP)
        assertEquals("half the line inside the outline", 1f, CupEdge.INSET)
        assertEquals("the card's 19 less the inset", 18f, CupEdge.radius)
        val w = PreviewCell.W - 2f
        val h = PreviewCell.H - 2f
        val expected = 2 * (w - 36) + 2 * (h - 36) + 2 * PI.toFloat() * 18
        assertEquals(expected, CupEdge.perimeter, 0.001f)
    }

    @Test
    fun aWholeNumberOfDashesGoesRoundSoNoTwoCloseUp() {
        val (dash, gap) = CupEdge.intervals().toList()
        val turns = CupEdge.perimeter / (dash + gap)
        val whole = Math.round(turns).toFloat()
        assertEquals("a whole number of dashes once round", whole, turns, 1e-3f)
        assertEquals("dash and gap keep their ratio", 16f / 10f, dash / gap, 1e-4f)
        assertTrue("within 5 % of the pick: $dash", dash in 15.2f..16.8f)
        assertTrue("within 5 % of the pick: $gap", gap in 9.5f..10.5f)
    }

    @Test
    fun anyLengthTakesAWholeNumberAndAShortOneAtLeastOne() {
        for (perimeter in listOf(26f, 40f, 100f, 689.1f, 1000f)) {
            val (dash, gap) = CupEdge.intervals(perimeter).toList()
            val turns = perimeter / (dash + gap)
            assertEquals("$perimeter", Math.round(turns).toFloat(), turns, 1e-3f)
        }
        val (dash, gap) = CupEdge.intervals(10f).toList()
        assertEquals("one dash and gap at the least", 10f, dash + gap, 1e-4f)
    }
}

package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.OverlapFamily
import com.alex.karoo.doppio.app.field.OverlapIcon
import com.alex.karoo.doppio.app.field.UnitBox
import com.alex.karoo.doppio.app.field.gen.IconAnatomyGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlapEdgesTest {
    private val distance = IconAnatomyGen.overlaps.single { it.family == OverlapFamily.DISTANCE }
    private val rows = OverlapEdges.rows(distance.icons)

    private fun row(part: OverlapPart, edge: String): EdgeRow =
        rows.single { it.part == part && it.edge == edge }

    private fun icon(startLeft: Double) = OverlapIcon(
        id = IconIds.NV_DISTANCE,
        start = UnitBox(startLeft, 3.0, 15.0, 14.0),
        route = UnitBox(4.0, 7.0, 33.92, 30.92),
        end = UnitBox(23.0, 24.0, 34.0, 35.0),
        mark = null,
        bend = 27.23,
        runEnd = 19.0,
    )

    @Test
    fun everyPartHasItsEdgesInOrderTheFirstOneNamingThePart() {
        assertEquals(
            listOf(
                "Start dot left", "top", "right", "bottom",
                "Route left", "top", "bottom", "top bend reaches", "last run ends",
                "Its end left", "top", "right", "bottom",
                "Check left", "top", "right", "bottom",
            ),
            rows.map { if (it.first) "${it.part.title} ${it.edge}" else it.edge },
        )
        rows.forEach { assertEquals(distance.icons.size, it.values.size) }
    }

    @Test
    fun theStartDotAndTheLastRunAreTheSameOnEveryIcon() {
        rows.filter { it.part == OverlapPart.START }.forEach {
            assertEquals(Agree.SAME, it.agree)
            assertEquals("the same", it.agreeText)
        }
        assertEquals(Agree.SAME, row(OverlapPart.ROUTE, "last run ends").agree)
    }

    @Test
    fun aStrayValueIsMarkedAndTheRowCountsItsPlaces() {
        // One icon's route turns sooner than the others'.
        val bend = row(OverlapPart.ROUTE, "top bend reaches")
        assertEquals(Agree.PLACES, bend.agree)
        assertEquals("2 places", bend.agreeText)
        val last = distance.icons.indexOfFirst { it.id == IconIds.LS_LAST_DISTANCE }
        assertEquals(distance.icons.indices.map { it == last }, bend.strays)
    }

    @Test
    fun anEdgeOnlyOneIconHasIsNotCompared() {
        val check = rows.filter { it.part == OverlapPart.MARK }
        assertEquals(4, check.size)
        check.forEach {
            assertEquals(1, it.values.count { v -> v != null })
            assertEquals(Agree.NONE, it.agree)
            assertEquals("—", it.agreeText)
            assertTrue(it.strays.none { stray -> stray })
        }
    }

    @Test
    fun aPartNoIconShownHasIsLeftOut() {
        val shown = distance.icons.filterNot { it.id == IconIds.LS_LAST_DISTANCE }
        assertTrue(OverlapEdges.rows(shown).none { it.part == OverlapPart.MARK })
        assertTrue(OverlapEdges.rows(emptyList()).isEmpty())
    }

    @Test
    fun valuesWithinATenthOfAUnitAreInOnePlace() {
        val near = OverlapEdges.rows(listOf(icon(4.0), icon(4.1))).first()
        assertEquals(Agree.SAME, near.agree)
        val apart = OverlapEdges.rows(listOf(icon(4.0), icon(4.0), icon(4.25))).first()
        assertEquals(Agree.PLACES, apart.agree)
        assertEquals(listOf(false, false, true), apart.strays)
    }
}

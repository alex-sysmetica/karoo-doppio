package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.MarkKind
import com.alex.karoo.doppio.app.field.ModifierKind
import com.alex.karoo.doppio.app.field.ModifierPlace
import com.alex.karoo.doppio.app.field.ModifierRow
import com.alex.karoo.doppio.app.field.UnitBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModifierAlignTest {
    private val lines = ModifierAlign.lines()

    private fun row(place: ModifierPlace, box: UnitBox, own: Boolean = false) = ModifierRow(
        place, ModifierKind.MAX, IconIds.SP_TR_MAX_SPEED, MarkKind.TRIANGLE, box, own,
    )

    @Test
    fun sevenTopModifiersThenEightBottomOnes() {
        assertEquals(
            listOf(
                "Average bar", "Max", "Min", "Last lap", "Target", "To sunset", "To sunrise",
            ),
            lines.filter { it.row.place == ModifierPlace.TOP }.map { it.label },
        )
        assertEquals(
            listOf(
                "Max", "Min", "Lap", "Lap distance", "Number", "Target", "To sunset", "To sunrise",
            ),
            lines.filter { it.row.place == ModifierPlace.BOTTOM }.map { it.label },
        )
        assertEquals(lines.sortedBy { it.row.place }, lines)
    }

    @Test
    fun eachExampleIsNamedByItsValue() {
        assertEquals(
            listOf(
                "AVG SPEED", "MAX SPEED", "MIN POWER", "LAST LAP SPEED", "TARGET POWER",
                "TIME TO SUNSET", "TIME TO SUNRISE",
                "MAX HR", "MIN CADENCE", "LAP AVG SPEED", "LAP DISTANCE", "LAP #", "TARGET HR",
                "TIME TO SUNSET", "TIME TO SUNRISE",
            ),
            lines.map { it.value },
        )
    }

    @Test
    fun eachLineDrawsTheExamplesMarkOfItsKind() {
        lines.forEach { line ->
            val mark = requireNotNull(line.mark) { line.label }
            assertEquals(line.label, line.row.mark, mark.kind)
            assertEquals(line.label, line.row.box, mark.box)
        }
    }

    @Test
    fun theTableReadsWidthRightAndOuterEdge() {
        val max = lines.first { it.row.place == ModifierPlace.TOP && it.label == "Max" }
        assertEquals(11.0, max.wide, 0.0)
        assertEquals(39.0, max.right, 0.0)
        assertEquals(-1.0, max.edge, 0.0)
        val lap = lines.first { it.label == "Lap" }
        assertEquals(13.0, lap.wide, 0.0)
        assertEquals(39.0, lap.edge, 0.0)
    }

    @Test
    fun theOwnModifiersAreOwnAndTheRestSitOnTheCorner() {
        val own = lines.filter { it.row.own }.map { it.label }
        assertEquals(listOf("Average bar", "Lap distance"), own)
        lines.forEach { line ->
            val expected = if (line.row.own) EdgeAlign.OWN else EdgeAlign.OK
            assertEquals(line.label, expected, line.rightAlign)
            assertEquals(line.label, expected, line.edgeAlign)
            assertFalse(line.label, line.off)
        }
        assertEquals("all aligned", ModifierAlign.summary(lines))
    }

    @Test
    fun aMarkOffTheCornerIsOff() {
        val inside = row(ModifierPlace.TOP, UnitBox(27.5, -0.5, 38.5, 6.5))
        val line = ModifierAlign.lines(listOf(inside)).single()
        assertEquals(EdgeAlign.OFF, line.rightAlign)
        assertEquals(EdgeAlign.OFF, line.edgeAlign)
        assertTrue(line.off)
        assertEquals("1 of 1 not aligned", ModifierAlign.summary(listOf(line)))
        val own = ModifierAlign.lines(listOf(row(ModifierPlace.TOP, inside.box, own = true)))
        assertEquals(EdgeAlign.OWN, own.single().rightAlign)
        assertFalse(own.single().off)
    }

    @Test
    fun theCornersAreTheRooms() {
        assertEquals(-1.0, ModifierAlign.corner(ModifierPlace.TOP), 0.0)
        assertEquals(39.0, ModifierAlign.corner(ModifierPlace.BOTTOM), 0.0)
        assertEquals(39.0, ModifierAlign.CORNER_RIGHT, 0.0)
        assertEquals("top", ModifierAlign.edgeHeading(ModifierPlace.TOP))
        assertEquals("Bottom", ModifierAlign.title(ModifierPlace.BOTTOM))
    }

    @Test
    fun everyKindHasALabel() {
        assertEquals(
            listOf(
                "Average bar", "Max", "Min", "Last lap", "Target", "To sunset", "To sunrise",
                "Lap", "Lap distance", "Number",
            ),
            ModifierKind.entries.map { ModifierAlign.label(it) },
        )
    }
}

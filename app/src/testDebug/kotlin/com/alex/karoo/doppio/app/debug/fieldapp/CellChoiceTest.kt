package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CellChoiceTest {
    @Test
    fun theThreeRowsGiveSixKeysTheTableHolds() {
        val keys = PageRows.entries.flatMap { rows ->
            listOf(true, false).flatMap { keyIcons ->
                listOf(false, true).map { large ->
                    CellChoice.key(ViewSettings(rows = rows, keyIcons = keyIcons, large = large))
                }
            }
        }.toSet()
        val six = setOf("238x148", "238x126", "238x126L", "238x168", "238x142", "238x142L")
        assertEquals(six, keys)
        keys.forEach { assertNotNull(it, CellTableGen.byKey(it)) }
    }

    @Test
    fun labelSizeCountsOnlyWithFiveRows() {
        assertEquals("238x148", CellChoice.key(ViewSettings(rows = PageRows.FOUR, large = true)))
        assertEquals("238x126L", CellChoice.key(ViewSettings(rows = PageRows.FIVE, large = true)))
    }

    @Test
    fun theCellRowOffersAllNineteenKeysAndWins() {
        assertEquals(19, Panel.CELL_KEYS.size)
        assertEquals(CellTableGen.all.map { it.key }, Panel.CELL_KEYS)
        assertEquals("474x167", CellChoice.key(ViewSettings(cell = "474x167")))
    }
}

package com.alex.karoo.doppio.app.debug.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconSheetTest {
    @Test
    fun everyLayerIsOnByDefaultButTheUnitGridAndThePlainIcon() {
        val off = SheetLayer.entries.filter { it !in SheetLayers.DEFAULT }
        assertEquals(listOf(SheetLayer.GRID, SheetLayer.PLAIN), off)
        assertTrue(SheetLayers.DEFAULT.anyGuide)
    }

    @Test
    fun hidingTheGuidesLeavesTheOtherLayersAsTheyAre() {
        val withGrid = SheetLayers.DEFAULT.with(SheetLayer.GRID, true)
        val bare = withGrid.withGuides(false)
        assertFalse(bare.anyGuide)
        val left = listOf(SheetLayer.GRID, SheetLayer.SMALL, SheetLayer.PIXELS)
        assertEquals(left.toSet(), bare.toSet())
        assertEquals(withGrid, bare.withGuides(true))
    }

    @Test
    fun aLayerTogglesAndComesBack() {
        val layers = SheetLayers.DEFAULT
        val off = layers.toggled(SheetLayer.GAPS)
        assertFalse(SheetLayer.GAPS in off)
        assertEquals(layers, off.toggled(SheetLayer.GAPS))
        assertEquals(layers, SheetLayers.of(layers.toSet()))
    }
}

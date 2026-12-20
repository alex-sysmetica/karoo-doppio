package com.alex.karoo.doppio.app.debug.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconsViewTest {
    private val fresh = IconsView()

    @Test
    fun theIconsTabStandsBetweenSizesAndSave() {
        assertEquals(listOf(Page.FIELDS, Page.SIZES, Page.ICONS, Page.SAVE), Page.entries)
    }

    @Test
    fun thePageStartsOnHeadersIconsWithTheBoxTheSharedLinesAndThePictures() {
        assertEquals(IconSet.HEADER, fresh.set)
        assertEquals(listOf("Header icons", "Baseline icons"), IconSet.entries.map { it.label })
        assertEquals(
            setOf(
                SheetLayer.BOX, SheetLayer.LINES, SheetLayer.NUMBERS, SheetLayer.SMALL,
                SheetLayer.PIXELS, SheetLayer.FIELD,
            ),
            fresh.layers.toSet(),
        )
        assertEquals(SheetLayers.DEFAULT, fresh.layers)
        assertEquals(IconSize.LARGE, fresh.size)
        assertFalse(fresh.seeThrough)
        assertFalse(fresh.keyFolded)
        assertTrue(fresh.closed.isEmpty())
        assertFalse(fresh.marksClosed)
        assertFalse(fresh.allClosed)
        assertEquals(fresh, FieldAppState().icons)
    }

    @Test
    fun theLayersReadBackAsSet() {
        val samples = listOf(
            SheetLayers.DEFAULT,
            SheetLayers.DEFAULT.withGuides(false),
            SheetLayers.DEFAULT.toggled(SheetLayer.GRID).toggled(SheetLayer.PIXELS),
            SheetLayers.of(SheetLayer.entries),
            SheetLayers.of(emptyList()),
        )
        samples.forEach { layers ->
            val view = fresh.withLayers(layers)
            assertEquals(layers, view.layers)
            assertEquals(SheetLayer.entries.filterNot { it in layers }.toSet(), view.hidden)
        }
    }

    @Test
    fun collapseAllFoldsEveryFamilyAndTheMarksAndExpandAllOpensThem() {
        val folded = fresh.withAll(closed = true)
        assertEquals(IconFamily.entries.toSet(), folded.closed)
        assertTrue(folded.marksClosed)
        assertTrue(folded.allClosed)
        assertFalse(folded.copy(closed = folded.closed - IconFamily.SUN).allClosed)
        assertEquals(fresh, folded.withAll(closed = false))
    }

    @Test
    fun eachSizeHasItsColumnsAndItsZooms() {
        assertEquals(listOf("Medium", "Large", "Huge"), IconSize.entries.map { it.label })
        assertEquals(listOf(5, 3, 2), IconSize.entries.map { it.columns })
        assertEquals(listOf(4, 8, 12), IconSize.entries.map { it.zoom })
        assertEquals(listOf(1, 2, 3), IconSize.entries.map { it.field })
    }

    @Test
    fun aSavedSetKeepsTheNamesItKnowsAndAMissingOneIsTheDefault() {
        val default = IconsView.HIDDEN
        assertEquals(
            setOf(SheetLayer.GAPS),
            IconsView.named(listOf("GAPS", "NO_SUCH_LAYER"), SheetLayer.entries, default),
        )
        assertEquals(default, IconsView.named(null, SheetLayer.entries, default))
        val none = IconsView.named(emptyList(), SheetLayer.entries, default)
        assertEquals(emptySet<SheetLayer>(), none)
        assertEquals(
            setOf(IconFamily.SPEED, IconFamily.SUN),
            IconsView.named(listOf("SUN", "SPEED", "NEW"), IconFamily.entries, emptySet()),
        )
    }
}

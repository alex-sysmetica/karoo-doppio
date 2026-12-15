package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.ModifierPlace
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
    fun thePageStartsWithEveryLayerButTheUnitGridAndThePlainIcon() {
        assertEquals(setOf(SheetLayer.GRID, SheetLayer.PLAIN), fresh.hidden)
        assertEquals(SheetLayers.DEFAULT, fresh.layers)
        assertEquals(IconSize.LARGE, fresh.size)
        assertFalse(fresh.seeThrough)
        assertFalse(fresh.keyFolded)
        assertTrue(fresh.closed.isEmpty())
        assertFalse(fresh.modifiersClosed)
        assertTrue(fresh.cornersClosed.isEmpty())
        assertTrue(fresh.overlaysClosed.isEmpty())
        assertTrue(fresh.overlayHidden.isEmpty())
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
    fun collapseAllFoldsEveryFamilyAndTheModifiers() {
        val folded = fresh.copy(cornersClosed = setOf(ModifierPlace.BOTTOM)).withAll(closed = true)
        assertEquals(IconFamily.entries.toSet(), folded.closed)
        assertTrue(folded.modifiersClosed)
        assertTrue(folded.allClosed)
        // The modifiers' top and bottom keep what they were: they show again as they were.
        assertEquals(setOf(ModifierPlace.BOTTOM), folded.cornersClosed)
        // One family open: not all are closed.
        assertFalse(folded.copy(closed = folded.closed - IconFamily.SUN).allClosed)
    }

    @Test
    fun expandAllOpensEverythingTheModifiersTopAndBottomToo() {
        val folded = fresh.copy(
            closed = setOf(IconFamily.SPEED),
            modifiersClosed = true,
            cornersClosed = ModifierPlace.entries.toSet(),
        )
        val open = folded.withAll(closed = false)
        assertTrue(open.closed.isEmpty())
        assertFalse(open.modifiersClosed)
        assertTrue(open.cornersClosed.isEmpty())
    }

    @Test
    fun eachSizeHasItsColumnsAndItsPixelZoom() {
        assertEquals(listOf("Medium", "Large", "Huge"), IconSize.entries.map { it.label })
        assertEquals(listOf(5, 3, 2), IconSize.entries.map { it.columns })
        assertEquals(listOf(4, 8, 12), IconSize.entries.map { it.zoom })
        assertEquals(listOf(240, 340, 520), IconSize.entries.map { it.overlay })
        IconSize.entries.zipWithNext().forEach { (smaller, larger) ->
            assertTrue(larger.modifiers < smaller.modifiers)
        }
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

    @Test
    fun onlyIconsThePageShowsAreKeptLeftOut() {
        assertEquals(
            setOf(IconIds.NV_DISTANCE),
            IconsView.icons(listOf("nv_distance", "no_such_icon", "max_speed")),
        )
        assertTrue(IconsView.icons(null).isEmpty())
    }
}

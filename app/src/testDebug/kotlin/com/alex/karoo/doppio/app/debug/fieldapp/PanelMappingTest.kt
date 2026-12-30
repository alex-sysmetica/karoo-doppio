package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.SecondaryFit
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.values.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelMappingTest {
    private val fresh = FieldAppState()

    private fun row(label: String): PanelRow = Panel.rows.single { it.label == label }

    private fun set(label: String, option: String, from: FieldAppState = fresh): FieldAppState {
        val row = row(label)
        return row.apply(from, row.options.indexOf(option).also { check(it >= 0) { option } })
    }

    @Test
    fun theDefaultsAreTheContracts() {
        assertEquals(StyleSettings(), fresh.style)
        assertEquals(ViewSettings(), fresh.view)
        assertEquals(MainSize.PER_FIELD, fresh.style.mainSize)
        assertEquals(SecondarySize.DEFAULT, fresh.style.secondarySize)
        assertEquals(SecondaryFont.VALUE, fresh.style.secondaryFont)
        val size = row("Secondary size")
        assertEquals("Default", size.options[size.selected(fresh)])
        assertEquals(SecondaryFit.COMPACT_SLASH, fresh.fieldStyle().secondaryFit)
        assertEquals("238x148", fresh.boardCell)
        assertEquals(0, fresh.fieldStyle().mainBold)
        assertEquals(0, fresh.fieldStyle().secondBold)
        assertSame(SecondaryRules.CURRENT, fresh.fieldStyle().secondaryRules)
    }

    @Test
    fun everyOptionOfEveryRowReadsBackAsSet() {
        val cause = fresh.withFocused { it.copy(mainState = MainState.CAUSE) }
        Panel.rows.forEach { row ->
            row.options.indices.forEach { i ->
                val from = if (row.group == "States") cause else fresh
                assertEquals("${row.label} ${row.options[i]}", i, row.selected(row.apply(from, i)))
            }
        }
    }

    @Test
    fun eachRowSetsItsKey() {
        assertEquals(Layout.HEADER, set("Secondary", "Header").fieldStyle().layout)
        assertEquals(Line.ABOVE, set("Secondary line", "Above name").fieldStyle().line)
        assertEquals(LongNames.WRAP, set("Long names", "Karoo (Wrap)").fieldStyle().longNames)
        assertEquals(MainSize.PER_FIELD, set("Main size", "Fit each field").fieldStyle().mainSize)
        assertEquals(3, set("Secondary size", "+3").fieldStyle().secondarySize)
        assertEquals(-3, set("Secondary size", "−3").fieldStyle().secondarySize)
        // The style row starts the font as a preset does. Secondary font is Header's alone.
        val header = set("Secondary", "Header")
        val narrow = set("Secondary font", "Header", header).fieldStyle().secondaryFont
        assertEquals(SecondaryFont.NARROW, narrow)
        val baseline = set("Secondary font", "Header", set("Secondary", "Baseline"))
        assertEquals(SecondaryFont.VALUE, baseline.fieldStyle().secondaryFont)
        assertEquals(SecondaryFont.NARROW, header.style.secondaryFont)
        assertEquals(SecondaryFont.VALUE, set("Secondary", "Baseline", header).style.secondaryFont)
        assertTrue(set("Lap average bar", "On").fieldStyle().lapAvgBar)
        // Header's own bar, on by default (KE-141).
        assertTrue(header.fieldStyle().lapAvgBar)
        val off = set("Lap average bar", "Off", header)
        assertFalse(off.fieldStyle().lapAvgBar)
        assertFalse(off.style.headerLapAvgBar)
        assertFalse(off.style.lapAvgBar)
        assertTrue(fresh.fieldStyle().zoneBar)
        assertEquals(ZoneLook.TEXT, set("Zone look", "Text").style.zoneLook)
        val tenths = set("Zone look", "Tenths")
        assertFalse(tenths.fieldStyle().zoneBar)
        assertTrue(set("Zone look", "Zone bar", tenths).fieldStyle().zoneBar)
        assertFalse(set("Zone number", "Off").style.zoneNumber)
        assertFalse(row("Zone number").shown(tenths))
        // The first field is heart rate with its average: a specialty field shows it too (KE-206).
        assertTrue(row("Heart rate, Power").shown(fresh))
        assertFalse(row("Average bar").shown(fresh))
        val special = set("Heart rate, Power", "Specialty field", tenths)
        assertTrue(special.view.special)
        assertTrue(row("Zone number").shown(special))
        assertTrue(row("Average bar").shown(special))
        assertTrue(set("Average bar", "On", special).fieldStyle().averageBar)
        assertFalse("of Power alone", row("Over 1000 W").shown(special))
        val watts = special.copy(slots = listOf(SlotPick(ValueIds.POWER, ValueIds.AVERAGE_POWER)))
        assertTrue(row("Over 1000 W").shown(watts))
        assertTrue(set("Over 1000 W", "Often", watts).fieldStyle().over1000)
        assertFalse(set("Colour of numbers", "Black").palette().lastZones)
        assertTrue(set("Bar colour", "Your zone").fieldStyle().barOneColour)
        assertFalse(fresh.fieldStyle().zoneMain)
        assertTrue(set("Main value in zone colour", "On").fieldStyle().zoneMain)
        assertFalse(row("Bar colour").shown(tenths))
        assertFalse(row("Over 1000 W").shown(set("Secondary", "Header", watts)))
        val speed = fresh.copy(slots = listOf(SlotPick(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)))
        assertFalse(row("Heart rate, Power").shown(speed))
        val secondary = set("Highlight", "Secondary")
        val muted = set("Main name and icon", "Muted", secondary).palette().mainTone
        assertEquals(MainTone.MUTED, muted)
        assertFalse(row("Main name and icon").shown(fresh))
        assertTrue(row("Main name and icon").shown(secondary))
        val tint = set("Zone tint", "Follow highlight").palette().zoneTint
        assertEquals(ZoneTint.FOLLOW_HIGHLIGHT, tint)
        assertEquals(Theme.DARK, set("Theme", "Dark").palette().theme)
        assertTrue(set("Data boundaries", "Off").env().cardsOff)
        assertFalse(fresh.env().cardsOff)
        assertEquals(LangIds.DE, set("Language", "Deutsch").app.language)
        assertEquals(true, set("Field names in English", "On").app.fieldNamesEnglish)
        assertFalse(set("Clock", "12 h").clock24h)
        assertEquals(2, set("Zoom", "2×").view.zoom)
        assertEquals(4, set("Zoom", "4×").view.zoom)
        assertEquals(listOf("1×", "2×", "4×"), Panel.rows.first { it.label == "Zoom" }.options)
        assertTrue(set("Guides", "On").view.guides)
        assertFalse(fresh.view.guides)
        assertEquals("238x126", set("Cells", "5 rows").boardCell)
        assertEquals("238x168", set("Key button icons", "Off").boardCell)
        assertEquals("478x200", set("Cell", "478x200").boardCell)
        assertEquals(MainState.CAUSE, set("Main", "A cause").focused.mainState)
        assertEquals(SecondState.DATA_STOPS, set("Second", "Data stops").focused.secondState)
        val cause = set("Main", "A cause")
        assertEquals(Why.OFF_CLIMB, set("Cause", "OFF_CLIMB", cause).focused.cause)
        assertEquals(3, set("Bold main value", "+3").fieldStyle().mainBold)
        assertEquals(0, set("Bold main value", "+3").fieldStyle().secondBold)
        assertEquals(1, set("Bold second value", "+1").fieldStyle().secondBold)
        assertEquals(0, set("Bold second value", "+1").fieldStyle().mainBold)
        assertEquals(listOf("Off", "+1", "+2", "+3"), row("Bold main value").options)
    }

    /** The bold steps are the style's, as the app stores them; the rules stay the rider's own. */
    @Test
    fun theBoldStepsTravelInTheStyle() {
        val bold = set("Bold main value", "+2", set("Bold second value", "+3"))
        assertEquals(2, bold.fieldStyle().mainBold)
        assertEquals(3, bold.fieldStyle().secondBold)
        assertSame(SecondaryRules.CURRENT, bold.fieldStyle().secondaryRules)
        assertEquals(Bold.PLUS_2, bold.style.mainBold)
        assertEquals(Bold.PLUS_3, bold.style.secondBold)
    }

    @Test
    fun everyRowSitsInItsGroupAndColumn() {
        val names = Panel.groups.map { it.name }
        Panel.rows.forEach { assertTrue(it.label, it.group in names) }
        val order = Panel.rows.map { names.indexOf(it.group) }
        assertEquals(order.sorted(), order)
        val preview = Panel.groups.filter { it.column == PanelColumn.PREVIEW }.map { it.name }
        assertEquals(listOf("Karoo", "Preview", "States"), preview)
        val inPreview = Panel.rows.filter { it.group in preview }.map { it.label }
        assertEquals(
            listOf(
                "Cells", "Key button icons", "Label size", "Theme", "Data boundaries",
                "Dark screen", "Cell", "Zoom", "Guides", "Guides show", "Guides on board",
                "House blends status", "Main", "Cause", "Second",
            ),
            inPreview,
        )
        Panel.rows.forEach { row ->
            row.short?.let { assertEquals(row.label, row.options.size, it.size) }
        }
    }

    @Test
    fun rowsHideAndGreyAsTheyApply() {
        assertFalse(row("Label size").shown(fresh))
        assertTrue(row("Label size").shown(set("Cells", "5 rows")))
        assertTrue(row("Icon order").shown(fresh))
        assertFalse(row("Secondary line").shown(fresh))
        val header = set("Secondary", "Header")
        assertTrue(row("Secondary line").shown(header))
        assertFalse(row("Icon order").shown(header))
        val wrap = set("Long names", "Karoo (Wrap)", header)
        // Header always shortens a long name, so a stored Wrap leaves its Secondary line free.
        assertTrue(row("Long names").shown(fresh))
        assertFalse(row("Long names").shown(wrap))
        assertFalse(row("Secondary line").greyed(wrap))
        assertFalse(row("Cause").shown(fresh))
        // Bold's two rows, in both layouts, never greyed; no probe of bold is left.
        val bold = Panel.rows.filter { it.label.startsWith("Bold") }.map { it.label }
        assertEquals(listOf("Bold main value", "Bold second value"), bold)
        bold.forEach {
            assertTrue(it, row(it).shown(fresh))
            assertTrue(it, row(it).shown(header))
            assertFalse(it, row(it).greyed(fresh))
        }
    }

    @Test
    fun resetKeepsTheBoard() {
        val changed = set("Secondary", "Header").copy(slots = fresh.slots + fresh.slots, focus = 1)
        val reset = Panel.reset(changed)
        assertEquals(StyleSettings(), reset.style)
        assertEquals(changed.slots, reset.slots)
        assertEquals(1, reset.focus)
        val steps = set("Bold main value", "+3", set("Bold second value", "+2"))
        val cleared = Panel.reset(steps)
        assertEquals(Bold.OFF, cleared.style.mainBold)
        assertEquals(Bold.OFF, cleared.style.secondBold)
        assertSame(SecondaryRules.CURRENT, cleared.fieldStyle().secondaryRules)
    }
}

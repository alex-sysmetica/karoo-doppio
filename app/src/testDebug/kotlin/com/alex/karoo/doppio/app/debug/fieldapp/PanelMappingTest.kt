package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.BoldLook
import com.alex.karoo.doppio.app.core.field.HeaderPlace
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.SecondaryFit
import com.alex.karoo.doppio.app.core.field.SecondIconPlace
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.values.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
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
        // Header's second value always stands on the right: the Left side is dropped.
        assertEquals(Side.RIGHT, fresh.fieldStyle().side)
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
        assertEquals(MarkPlace.TOP, set("Icon marks", "Top").fieldStyle().markPlace)
        assertTrue(set("Lap average bar", "On").fieldStyle().lapAvgBar)
        assertFalse(set("Zone meter", "Off").fieldStyle().zoneMeter)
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
        assertTrue(set("Field names in English", "On").app.fieldNamesEnglish)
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

    @Test
    fun eachBoldLookRowSetsItsSwitch() {
        fun look(s: FieldAppState): BoldLook = s.fieldStyle().secondaryRules.boldLook
        val rider = SecondaryRules.CURRENT.boldLook
        assertEquals(rider, look(fresh))
        assertFalse(look(set("Bold marks (probe)", "Thin")).heavyMarks)
        assertTrue(look(set("Bold marks (probe)", "Heavier")).heavyMarks)
        assertTrue(look(set("Bold gap (probe)", "Clear ink")).gapKeepsInk)
        assertFalse(look(set("Bold gap (probe)", "Advance boxes")).gapKeepsInk)
        assertTrue(look(set("Bold main edge (probe)", "Plain ink")).baselineMainAtInk)
        assertEquals(null, look(set("Bold cap (probe)", "None")).capPx)
        assertEquals(3.0, look(set("Bold cap (probe)", "3 px")).capPx)
        val header = set("Secondary", "Header")
        listOf("Preview", "Balance", "Ink edge").zip(HeaderPlace.entries).forEach { (o, p) ->
            assertEquals(o, p, look(set("Bold place (probe)", o, header)).headerPlace)
        }
        // Each switch changes only its own part of the look.
        val capped = look(set("Bold cap (probe)", "2 px"))
        assertEquals(rider.copy(capPx = 2.0), capped)
    }

    @Test
    fun oneRulesObjectForEachProbeAndLook() {
        val preview = set("Bold place (probe)", "Preview", set("Secondary", "Header"))
        val again = set("Bold place (probe)", "Preview", set("Secondary", "Header"))
        assertSame(preview.fieldStyle().secondaryRules, again.fieldStyle().secondaryRules)
        assertNotSame(SecondaryRules.CURRENT, preview.fieldStyle().secondaryRules)
        // Back to the rider's look, the rules are the rider's own again.
        val back = set("Bold place (probe)", "Balance", preview)
        assertSame(SecondaryRules.CURRENT, back.fieldStyle().secondaryRules)
        // A look laid over the Mark on value probe keeps the probe's icon place.
        val mark = set("Second icon (probe)", "Mark on value", preview)
        val rules = mark.fieldStyle().secondaryRules
        assertEquals(SecondIconPlace.ON_VALUE, rules.secondIconPlace)
        assertEquals(HeaderPlace.PREVIEW, rules.boldLook.headerPlace)
        assertSame(rules, ProbeRules.of(SecondIconProbe.MODIFIER, mark.boldLook))
        assertNotSame(rules, preview.fieldStyle().secondaryRules)
        // The bold steps travel in the style, not in the rules.
        val bold = set("Bold main value", "+2", set("Bold second value", "+3"))
        assertSame(SecondaryRules.CURRENT, bold.fieldStyle().secondaryRules)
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
        assertTrue(row("Secondary line").greyed(wrap))
        assertFalse(row("Cause").shown(fresh))
        // Bold's rows: the steps and two switches everywhere, the rest by layout.
        val everywhere = listOf(
            "Bold main value", "Bold second value", "Bold marks (probe)", "Bold cap (probe)",
        )
        everywhere.forEach {
            assertTrue(it, row(it).shown(fresh))
            assertTrue(it, row(it).shown(header))
        }
        listOf("Bold gap (probe)", "Bold main edge (probe)").forEach {
            assertTrue(it, row(it).shown(fresh))
            assertFalse(it, row(it).shown(header))
        }
        assertFalse(row("Bold place (probe)").shown(fresh))
        assertTrue(row("Bold place (probe)").shown(header))
        // Bold Off greys nothing: the switches can be set before bold is.
        Panel.rows.filter { it.label.startsWith("Bold") }.forEach {
            assertFalse(it.label, it.greyed(fresh))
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
        val bold = set("Bold place (probe)", "Ink edge", set("Bold cap (probe)", "4 px", steps))
        val cleared = Panel.reset(bold)
        assertEquals(BoldStep.OFF, cleared.mainBold)
        assertEquals(BoldStep.OFF, cleared.secondBold)
        assertEquals(SecondaryRules.CURRENT.boldLook, cleared.boldLook)
        assertSame(SecondaryRules.CURRENT, cleared.fieldStyle().secondaryRules)
    }
}

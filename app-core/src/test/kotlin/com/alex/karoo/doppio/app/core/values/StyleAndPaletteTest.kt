package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.SecondaryFit
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.withOwn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stored style as the engine and the palette get it. */
class StyleAndPaletteTest {
    private val app = AppSettings()

    /** The stored defaults. */
    private val global = StyleSettings()

    /** Every key away from its default. */
    private val other = StyleSettings(
        layout = Layout.HEADER,
        iconOrder = IconOrder.SECONDARY_FIRST,
        secondarySize = SecondarySize.PLUS_3,
        secondaryFont = SecondaryFont.NARROW,
        secondaryLine = Line.ABOVE,
        longNames = LongNames.WRAP,
        mainSize = MainSize.PER_FIELD,
        colour = ColourId("mint"),
        highlight = Highlight.SECONDARY,
        zoneColours = ZoneColours.KAROO,
        zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
        lapAvgBar = true,
        mainTone = MainTone.MUTED,
        mainBold = Bold.PLUS_2,
        secondBold = Bold.PLUS_3,
        headerLapAvgBar = false,
        zoneLook = ZoneLook.TENTHS,
        zoneNumber = false,
        averageBar = true,
        over1000 = true,
        lastZones = false,
        barOneColour = false,
        zoneMain = true,
    )

    private val otherStyle = FieldStyle(
        layout = Layout.HEADER,
        iconOrder = IconOrder.SECONDARY_FIRST,
        secondarySize = 3,
        line = Line.ABOVE,
        // Header always shortens (KE-163), Wrap in [other].
        longNames = LongNames.SHORTEN,
        mainSize = MainSize.PER_FIELD,
        zoneBar = false,
        dataIcons = true,
        // Header reads its own bar (KE-141), off in [other].
        lapAvgBar = false,
        secondaryFit = SecondaryFit.COMPACT_SLASH,
        secondaryFont = SecondaryFont.NARROW,
        mainBold = 2,
        secondBold = 3,
        zoneNumber = false,
        averageBar = true,
        over1000 = true,
        barOneColour = false,
        zoneMain = true,
    )

    @Test
    fun theGlobalStyleArrivesKeyByKey() {
        assertEquals(otherStyle, FieldAssembler.style(other, app))
    }

    /** Zone look (KE-206): the bar under one of the three alone, in both layouts. */
    @Test
    fun onlyTheZoneBarIsABar() {
        for (layout in Layout.entries) {
            val bars = ZoneLook.entries.filter {
                FieldAssembler.style(global.copy(layout = layout, zoneLook = it), app).zoneBar
            }
            assertEquals("$layout", listOf(ZoneLook.BAR), bars)
        }
        assertTrue(FieldAssembler.style(global, app).zoneBar)
    }

    /** The stored size is its step on the rider's ladder, −3 … 3. */
    @Test
    fun theSecondarySizePassesAsItsStep() {
        val steps = SecondarySize.entries.map {
            FieldAssembler.style(global.copy(secondarySize = it), app)
        }
        assertEquals((-3..3).toList(), steps.map { it.secondarySize })
        assertTrue(steps.all { it.secondaryRules == SecondaryRules.CURRENT })
    }

    /**
     * Main size is Baseline's only: a Header field is Per field whatever the record or a patch
     * holds, and the stored setting stays for Baseline (KE-105).
     */
    @Test
    fun headerIsAlwaysPerField() {
        val same = global.copy(mainSize = MainSize.SAME)
        assertEquals(MainSize.SAME, FieldAssembler.style(same, app).mainSize)
        val header = same.copy(layout = Layout.HEADER)
        assertEquals(MainSize.PER_FIELD, FieldAssembler.style(header, app).mainSize)
        val patched = StylePatch(layout = Layout.HEADER, mainSize = MainSize.SAME)
        assertEquals(MainSize.PER_FIELD, FieldAssembler.style(same.withOwn(patched), app).mainSize)
        val back = StylePatch(layout = Layout.BASELINE)
        assertEquals(MainSize.SAME, FieldAssembler.style(header.withOwn(back), app).mainSize)
        val perField = StylePatch(mainSize = MainSize.PER_FIELD)
        assertEquals(MainSize.PER_FIELD, FieldAssembler.style(same.withOwn(perField), app).mainSize)
        val own = FieldAssembler.style(global.withOwn(patchOf(same)), app)
        assertEquals(MainSize.SAME, own.mainSize)
    }

    /**
     * Long names is Baseline's only: a Header field shortens whatever the record or a patch
     * holds, and the stored setting stays for Baseline (KE-163).
     */
    @Test
    fun headerAlwaysShortensALongName() {
        val wrap = global.copy(longNames = LongNames.WRAP)
        assertEquals(LongNames.WRAP, FieldAssembler.style(wrap, app).longNames)
        val header = wrap.copy(layout = Layout.HEADER)
        assertEquals(LongNames.SHORTEN, FieldAssembler.style(header, app).longNames)
        val patched = StylePatch(layout = Layout.HEADER, longNames = LongNames.WRAP)
        val own = FieldAssembler.style(global.withOwn(patched), app)
        assertEquals(LongNames.SHORTEN, own.longNames)
        val back = StylePatch(layout = Layout.BASELINE)
        assertEquals(LongNames.WRAP, FieldAssembler.style(header.withOwn(back), app).longNames)
        val shorten = StylePatch(longNames = LongNames.SHORTEN)
        assertEquals(LongNames.SHORTEN, FieldAssembler.style(wrap.withOwn(shorten), app).longNames)
    }

    /**
     * Bold main value and Bold second value pass as their steps, 0 (Off) to 3, under Baseline
     * and under Header alike: no layout gates them, so a pick follows a change of layout.
     */
    @Test
    fun boldPassesAsItsStepUnderBothLayouts() {
        Layout.entries.forEach { layout ->
            Bold.entries.forEach { main ->
                Bold.entries.forEach { second ->
                    val s = global.copy(layout = layout, mainBold = main, secondBold = second)
                    val style = FieldAssembler.style(s, app)
                    assertEquals("$layout $main", main.step, style.mainBold)
                    assertEquals("$layout $second", second.step, style.secondBold)
                }
            }
        }
    }

    /** At Off the style is the one of a field before bold: both steps 0. */
    @Test
    fun theDefaultStyleIsOff() {
        val style = FieldAssembler.style(global, app)
        assertEquals(0 to 0, style.mainBold to style.secondBold)
    }

    @Test
    fun anOverrideOfBoldWinsAndALeftOutOneStaysGlobal() {
        val bold = global.copy(mainBold = Bold.PLUS_1, secondBold = Bold.PLUS_2)
        val main = FieldAssembler.style(bold.withOwn(StylePatch(mainBold = Bold.PLUS_3)), app)
        assertEquals(3 to 2, main.mainBold to main.secondBold)
        val second = FieldAssembler.style(bold.withOwn(StylePatch(secondBold = Bold.OFF)), app)
        assertEquals(1 to 0, second.mainBold to second.secondBold)
        val header = FieldAssembler.style(bold.withOwn(StylePatch(layout = Layout.HEADER)), app)
        assertEquals(1 to 2, header.mainBold to header.secondBold)
    }

    /** A new rider's Main name and icon is Muted (KE-105). */
    @Test
    fun aNewRiderStartsMuted() {
        assertEquals(MainTone.MUTED, StyleSettings().mainTone)
        assertEquals(MainTone.MUTED, FieldAssembler.palette(global, Theme.LIGHT).mainTone)
    }

    /** Secondary font is Header's alone: Baseline draws Value, even over a stored Header font. */
    @Test
    fun baselineAlwaysDrawsTheValueFont() {
        val narrow = other.copy(secondaryFont = SecondaryFont.NARROW)
        assertEquals(
            SecondaryFont.VALUE,
            FieldAssembler.style(narrow.copy(layout = Layout.BASELINE), app).secondaryFont,
        )
        val patch = StylePatch(layout = Layout.BASELINE, secondaryFont = SecondaryFont.NARROW)
        val own = FieldAssembler.style(narrow.withOwn(patch), app)
        assertEquals(SecondaryFont.VALUE, own.secondaryFont)
        assertEquals(
            SecondaryFont.NARROW,
            FieldAssembler.style(narrow.copy(layout = Layout.HEADER), app).secondaryFont,
        )
    }

    /** Data icons is not offered: a record that holds Off still draws the icons. */
    @Test
    fun theDataIconsAreAlwaysOn() {
        assertTrue(FieldAssembler.style(global, AppSettings(dataIcons = false)).dataIcons)
    }

    /** Both ways, so that an Off wins over a stored On and an On over a stored Off. */
    @Test
    fun everyKeyOfAnOverrideWins() {
        assertEquals(otherStyle, FieldAssembler.style(global.withOwn(patchOf(other)), app))
        val globalStyle = FieldAssembler.style(global, app)
        assertEquals(globalStyle, FieldAssembler.style(other.withOwn(patchOf(global)), app))
    }

    private fun patchOf(style: StyleSettings) = StylePatch(
        layout = style.layout,
        iconOrder = style.iconOrder,
        secondarySize = style.secondarySize,
        secondaryFont = style.secondaryFont,
        secondaryLine = style.secondaryLine,
        longNames = style.longNames,
        mainSize = style.mainSize,
        lapAvgBar = style.lapAvgBar,
        mainBold = style.mainBold,
        secondBold = style.secondBold,
        headerLapAvgBar = style.headerLapAvgBar,
        zoneLook = style.zoneLook,
        zoneNumber = style.zoneNumber,
        averageBar = style.averageBar,
        over1000 = style.over1000,
        lastZones = style.lastZones,
        barOneColour = style.barOneColour,
        zoneMain = style.zoneMain,
    )

    @Test
    fun aKeyTheOverrideLeavesOutStaysGlobal() {
        assertEquals(otherStyle, FieldAssembler.style(other.withOwn(StylePatch()), app))
        val globalStyle = FieldAssembler.style(global, app)
        val bar = FieldAssembler.style(global.withOwn(StylePatch(lapAvgBar = true)), app)
        assertEquals(globalStyle.copy(lapAvgBar = true), bar)
        val on = FieldAssembler.style(other.withOwn(StylePatch(headerLapAvgBar = true)), app)
        assertEquals(otherStyle.copy(lapAvgBar = true), on)
    }

    /**
     * Each style has a lap average bar of its own (KE-141): Header's on by default, Baseline's
     * off. A stored bar or a patch of one never moves the other's.
     */
    @Test
    fun eachStyleHasItsOwnLapAverageBar() {
        val header = global.copy(layout = Layout.HEADER)
        assertEquals(true, FieldAssembler.style(header, app).lapAvgBar)
        assertEquals(false, FieldAssembler.style(global, app).lapAvgBar)
        val stored = header.copy(lapAvgBar = false)
        assertEquals(true, FieldAssembler.style(stored, app).lapAvgBar)
        val patch = StylePatch(lapAvgBar = false)
        assertEquals(true, FieldAssembler.style(header.withOwn(patch), app).lapAvgBar)
        val back = StylePatch(layout = Layout.BASELINE)
        assertEquals(false, FieldAssembler.style(stored.withOwn(back), app).lapAvgBar)
        val off = header.copy(headerLapAvgBar = false)
        assertEquals(false, FieldAssembler.style(off, app).lapAvgBar)
    }

    @Test
    fun thePaletteHoldsTheThemeAndTheColourKeys() {
        assertEquals(
            PaletteSpec(
                theme = Theme.DARK,
                colour = ColourId("mint"),
                highlight = Highlight.SECONDARY,
                zoneColours = ZoneColours.KAROO,
                zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
                mainTone = MainTone.MUTED,
                lastZones = false,
            ),
            FieldAssembler.palette(other, Theme.DARK),
        )
        assertEquals(Theme.LIGHT, FieldAssembler.palette(other, Theme.LIGHT).theme)
    }

    /** Same for all is a choice for all Blends: one with its own style keeps to it (KE-199). */
    @Test
    fun aStyleOfItsOwnTakesTheMainSizeOfAllBlends() {
        val same = global.copy(layout = Layout.BASELINE, mainSize = MainSize.SAME)
        assertNull(FieldAssembler.style(same, app).ofAll)
        assertNull(FieldAssembler.style(same, app, all = same).ofAll)
        val own = same.withOwn(StylePatch(secondarySize = SecondarySize.PLUS_3))
        assertEquals(FieldAssembler.style(same, app), FieldAssembler.style(own, app, same).ofAll)
        // Under Per field, and as a Header field, it needs no size of the others.
        val free = same.copy(mainSize = MainSize.PER_FIELD)
        assertNull(FieldAssembler.style(own.copy(mainSize = MainSize.PER_FIELD), app, free).ofAll)
        assertNull(FieldAssembler.style(own.copy(layout = Layout.HEADER), app, same).ofAll)
        // The others may be Header fields: the size is still the one Baseline would give them.
        val header = same.copy(layout = Layout.HEADER, secondaryFont = SecondaryFont.NARROW)
        val others = FieldAssembler.style(own, app, header).ofAll
        assertEquals(FieldAssembler.style(same, app), others)
    }

    /** How a zone looks is no size: with only that of its own a Blend asks for no other's. */
    @Test
    fun aZoneLookOfItsOwnIsNoReasonToMeasureTheOthers() {
        val same = global.copy(layout = Layout.BASELINE, mainSize = MainSize.SAME)
        for (own in listOf(
            StylePatch(zoneLook = ZoneLook.TEXT), StylePatch(zoneLook = ZoneLook.TENTHS),
            StylePatch(zoneNumber = false), StylePatch(averageBar = true),
            StylePatch(over1000 = true), StylePatch(lastZones = false),
            StylePatch(barOneColour = true), StylePatch(zoneMain = true),
        )) {
            assertNull("$own", FieldAssembler.style(same.withOwn(own), app, same).ofAll)
        }
        val both = StylePatch(secondarySize = SecondarySize.PLUS_3, zoneLook = ZoneLook.TEXT)
        val others = FieldAssembler.style(same.withOwn(both), app, same).ofAll
        assertEquals(FieldAssembler.style(same.copy(zoneLook = ZoneLook.TEXT), app), others)
    }
}

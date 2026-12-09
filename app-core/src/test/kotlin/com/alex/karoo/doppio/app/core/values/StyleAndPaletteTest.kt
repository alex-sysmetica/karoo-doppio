package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.SecondaryFit
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import org.junit.Assert.assertEquals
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
        secondarySide = Side.RIGHT,
        secondaryLine = Line.ABOVE,
        longNames = LongNames.WRAP,
        mainSize = MainSize.PER_FIELD,
        colour = ColourId("mint"),
        highlight = Highlight.SECONDARY,
        zoneColours = ZoneColours.KAROO,
        zoneTint = ZoneTint.FOLLOW_HIGHLIGHT,
        zoneMeter = false,
        markPlace = MarkPlace.TOP,
        lapAvgBar = true,
        mainTone = MainTone.MUTED,
    )

    private val otherStyle = FieldStyle(
        layout = Layout.HEADER,
        iconOrder = IconOrder.SECONDARY_FIRST,
        secondarySize = 3,
        side = Side.RIGHT,
        line = Line.ABOVE,
        longNames = LongNames.WRAP,
        mainSize = MainSize.PER_FIELD,
        zoneMeter = false,
        dataIcons = true,
        markPlace = MarkPlace.TOP,
        lapAvgBar = true,
        secondaryFit = SecondaryFit.COMPACT_SLASH,
        secondaryFont = SecondaryFont.NARROW,
    )

    @Test
    fun theGlobalStyleArrivesKeyByKey() {
        assertEquals(otherStyle, FieldAssembler.style(other, app))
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
     * holds, and the stored setting stays for Baseline (owner, 2026-12-09, KE-105).
     */
    @Test
    fun headerIsAlwaysPerField() {
        val same = global.copy(mainSize = MainSize.SAME)
        assertEquals(MainSize.SAME, FieldAssembler.style(same, app).mainSize)
        val header = same.copy(layout = Layout.HEADER)
        assertEquals(MainSize.PER_FIELD, FieldAssembler.style(header, app).mainSize)
        val patched = StylePatch(layout = Layout.HEADER, mainSize = MainSize.SAME)
        assertEquals(MainSize.PER_FIELD, FieldAssembler.style(same, app, patched).mainSize)
        val back = StylePatch(layout = Layout.BASELINE)
        assertEquals(MainSize.SAME, FieldAssembler.style(header, app, back).mainSize)
        val perField = StylePatch(mainSize = MainSize.PER_FIELD)
        assertEquals(MainSize.PER_FIELD, FieldAssembler.style(same, app, perField).mainSize)
        assertEquals(MainSize.SAME, FieldAssembler.style(global, app, patchOf(same)).mainSize)
    }

    /** A new rider's Main name and icon is Muted (owner, 2026-12-09, KE-105). */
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
        assertEquals(SecondaryFont.VALUE, FieldAssembler.style(narrow, app, patch).secondaryFont)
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
        assertEquals(otherStyle, FieldAssembler.style(global, app, patchOf(other)))
        val globalStyle = FieldAssembler.style(global, app)
        assertEquals(globalStyle, FieldAssembler.style(other, app, patchOf(global)))
    }

    private fun patchOf(style: StyleSettings) = StylePatch(
        layout = style.layout,
        iconOrder = style.iconOrder,
        secondarySize = style.secondarySize,
        secondaryFont = style.secondaryFont,
        secondarySide = style.secondarySide,
        secondaryLine = style.secondaryLine,
        longNames = style.longNames,
        mainSize = style.mainSize,
        zoneMeter = style.zoneMeter,
        markPlace = style.markPlace,
        lapAvgBar = style.lapAvgBar,
    )

    @Test
    fun aKeyTheOverrideLeavesOutStaysGlobal() {
        assertEquals(otherStyle, FieldAssembler.style(other, app, StylePatch()))
        val marks = FieldAssembler.style(other, app, StylePatch(markPlace = MarkPlace.BOTTOM))
        assertEquals(otherStyle.copy(markPlace = MarkPlace.BOTTOM), marks)
        val bar = FieldAssembler.style(global, app, StylePatch(lapAvgBar = true))
        assertEquals(FieldAssembler.style(global, app).copy(lapAvgBar = true), bar)
        val off = FieldAssembler.style(other, app, StylePatch(lapAvgBar = false))
        assertEquals(otherStyle.copy(lapAvgBar = false), off)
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
            ),
            FieldAssembler.palette(other, Theme.DARK),
        )
        assertEquals(Theme.LIGHT, FieldAssembler.palette(other, Theme.LIGHT).theme)
    }
}

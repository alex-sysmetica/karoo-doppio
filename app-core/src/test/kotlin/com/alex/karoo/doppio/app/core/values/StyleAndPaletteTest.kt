package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.SecondaryFit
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
        secondarySize = 6,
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
    )

    private val otherStyle = FieldStyle(
        layout = Layout.HEADER,
        iconOrder = IconOrder.SECONDARY_FIRST,
        secondarySize = 6,
        side = Side.RIGHT,
        line = Line.ABOVE,
        longNames = LongNames.WRAP,
        mainSize = MainSize.PER_FIELD,
        zoneMeter = false,
        dataIcons = true,
        markPlace = MarkPlace.TOP,
        lapAvgBar = true,
        secondaryFit = SecondaryFit.COMPACT_SLASH,
    )

    @Test
    fun theGlobalStyleArrivesKeyByKey() {
        assertEquals(otherStyle, FieldAssembler.style(other, app))
    }

    @Test
    fun theSecondarySizePassesAsStored() {
        for (size in 1..6) {
            val style = FieldAssembler.style(global.copy(secondarySize = size), app)
            assertEquals(size, style.secondarySize)
        }
    }

    /** Data icons is not offered: a record that holds Off still draws the icons. */
    @Test
    fun theDataIconsAreAlwaysOn() {
        assertTrue(FieldAssembler.style(global, AppSettings(dataIcons = false)).dataIcons)
    }

    @Test
    fun everyKeyOfAnOverrideWins() {
        val patch = StylePatch(
            layout = other.layout,
            iconOrder = other.iconOrder,
            secondarySize = other.secondarySize,
            secondarySide = other.secondarySide,
            secondaryLine = other.secondaryLine,
            longNames = other.longNames,
            mainSize = other.mainSize,
            zoneMeter = other.zoneMeter,
            markPlace = other.markPlace,
            lapAvgBar = other.lapAvgBar,
        )
        assertEquals(otherStyle, FieldAssembler.style(global, app, patch))
    }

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
            ),
            FieldAssembler.palette(other, Theme.DARK),
        )
        assertEquals(Theme.LIGHT, FieldAssembler.palette(other, Theme.LIGHT).theme)
    }
}

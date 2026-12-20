package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.shell.IconGrid
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Panel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `setupIcons` against every fixture line of it, its probe answers included, and what no line
 * holds: the icons' boxes, role and palette, the marks' one place, and the Done pill.
 */
class IconsScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.SETUP_ICONS)
        println("setupIcons: $lines fixture lines equal")
    }

    @Test
    fun theIconsTakeTheRidersColour() = eachLine(ScreenId.SETUP_ICONS) { line, frame ->
        val grid = (frame.element("pv") as Panel).inner as IconGrid
        assertEquals(58, grid.boxPx)
        assertEquals(10, grid.icons.size)
        assertTrue(grid.icons.all { it.role == ColourRole.SingleIcon })
        assertEquals(FieldAssembler.palette(line.ui.style, Theme.LIGHT), grid.palette)
    }

    /** Each icon is the drawing a Baseline field draws, its mark in its one place (KE-145). */
    @Test
    fun theIconsAreBaselinesOwn() {
        val line = ScreenFixtures.line(Lang("en"), "setupIcons__fresh")
        val style = line.ui.style.copy(markPlace = MarkPlace.TOP, colour = ColourIds.COBALT)
        val frame = IconsScreen.build(line.ctx(FakeEditor(line.ui.copy(style = style))))
        val grid = (frame.element("pv") as Panel).inner as IconGrid
        val expected = (0..9).map {
            val icon = DemoFieldsGen.of("setupIcons_pv_$it").icons.single()
            BaselineIconsGen.place(IconChoicesGen, icon, lapAvgBar = false)
        }
        assertEquals(expected, grid.icons.map { it.id })
        assertEquals(ColourIds.COBALT, grid.palette.colour)
        assertEquals("mp-1", frame.start?.id)
        val spoken = frame.element("pv").spoken?.label.orEmpty()
        assertTrue(spoken, spoken.endsWith(": Top, lap average bar off"))
    }

    @Test
    fun theNextPillIsDoneWithATick() = eachLine(ScreenId.SETUP_ICONS) { _, frame ->
        frame.assertNext(MarkIds.TICK)
    }
}

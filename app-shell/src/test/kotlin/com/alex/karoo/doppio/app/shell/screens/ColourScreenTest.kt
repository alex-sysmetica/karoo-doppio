package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Swatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `tint` and `colour` against every fixture line of theirs, the Next pill of `tint`, and a stored
 * colour this build draws but does not offer, which no line holds.
 */
class ColourScreenTest {
    @Test
    fun bothPagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(ScreenId.TINT, ScreenId.COLOUR)
        println("tint, colour: $lines fixture lines equal")
    }

    @Test
    fun tintGoesOnWithAnArrow() = eachLine(ScreenId.TINT) { _, frame ->
        frame.assertNext(MarkIds.NEXT)
    }

    /**
     * `colour` lies on grey with its example on a band across the screen (KE-147); the setup's
     * `tint` stays white. Both keep the same tiles.
     */
    @Test
    fun onlyTheMenusPageLiesOnGrey() {
        fun frameOf(id: String) = ColourScreen.build(ScreenFixtures.line(Lang("en"), id).ctx())
        val tint = frameOf("tint__fresh")
        val colour = frameOf("colour__fresh")
        assertFalse(tint.onGrey)
        assertTrue(colour.onGrey)
        assertTrue(tint.elements.none { it is Panel })
        val panel = colour.elements.filterIsInstance<Panel>().single()
        assertEquals(RectPx(0.0, panel.rect.y, 480.0, 150.0), panel.rect)
        fun sizes(frame: ScreenFrame<*>) = frame.elements.filterIsInstance<Swatch>()
            .map { Triple(it.rect.x, it.rect.w, it.rect.h) }
        assertEquals(sizes(tint), sizes(colour))
    }

    /** A reserved colour selects no swatch, and the page starts on the first one. */
    @Test
    fun aColourThatIsNotOfferedSelectsNoSwatch() {
        listOf("tint__fresh", "colour__fresh").forEach { id ->
            val line = ScreenFixtures.line(Lang("en"), id)
            listOf(ColourIds.MOKA_POT, ColourIds.STARLIGHT).forEach { reserved ->
                val stored = line.ui.copy(style = line.ui.style.copy(colour = reserved))
                val frame = ColourScreen.build(line.ctx(FakeEditor(stored)))
                val swatches = frame.elements.filterIsInstance<Swatch>()
                assertEquals(12, swatches.size)
                assertTrue(swatches.none { it.selected })
                // Every swatch is still offered as a stop, the start among them.
                val ids = swatches.map { it.id }.toSet()
                val stops = frame.stops.filter { it.element in ids }
                assertEquals(12, stops.size)
                assertEquals(StopId("c0"), frame.start)
                assertTrue(stops.any { it.id == StopId("c0") })
                assertTrue(stops.all { it.pill == PillWord.SELECT })
            }
        }
    }
}

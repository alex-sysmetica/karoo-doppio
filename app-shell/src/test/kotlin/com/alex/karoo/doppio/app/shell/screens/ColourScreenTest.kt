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
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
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
        assertEquals(RectPx(0.0, Dims.BAR_H.toDouble(), 480.0, 208.0), panel.rect)
        fun sizes(frame: ScreenFrame<*>) = frame.elements.filterIsInstance<Swatch>()
            .map { Triple(it.rect.x, it.rect.w, it.rect.h) }
        assertEquals(sizes(tint), sizes(colour))
    }

    /**
     * The page's line stands on the drafting paper under the field, as the Blend page's does, and
     * the tiles start under the paper. Japanese takes two lines: the paper grows by the second,
     * and the field stays where it is.
     */
    @Test
    fun theLineStandsOnThePaperUnderTheField() {
        for (lang in ScreenFixtures.langs) {
            val frame = ColourScreen.build(ScreenFixtures.line(lang, "colour__fresh").ctx())
            val panel = frame.elements.filterIsInstance<Panel>().single()
            val field = checkNotNull(panel.inner).rect
            val line = frame.elements.single { it.id.id == "desc" } as Text
            assertEquals(lang.value, if (lang == Lang("ja")) 2 else 1, line.lines.size)
            assertEquals(TextAlign.CENTER, line.align)
            assertEquals(panel.rect.y + panel.rect.h - 4, line.rect.y + line.rect.h, 0.0)
            assertEquals(Heights.text(TextStyle.SMALL, line.lines.size), line.rect.h, 0.0)
            assertEquals(lang.value, Dims.BAR_H + 26.0, field.y, 0.5)
            assertEquals(lang.value, line.rect.y - 26.0, field.y + field.h, 0.5)
            val tiles = frame.elements.filterIsInstance<Swatch>().minOf { it.rect.y }
            assertEquals(panel.rect.y + panel.rect.h + 18, tiles, 0.0)
        }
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

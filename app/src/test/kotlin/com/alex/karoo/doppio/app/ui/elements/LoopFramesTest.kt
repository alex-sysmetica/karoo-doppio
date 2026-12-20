package com.alex.karoo.doppio.app.ui.elements

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.NameProbe
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneBar
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.values.RideStep
import com.alex.karoo.doppio.app.shell.FieldLoop
import org.junit.Assert.assertEquals
import org.junit.Test

/** The ride of an example (KE-206): which frame shows when, and which are planned ahead. */
class LoopFramesTest {
    private val ride = FieldLoop(
        FIELD, steps = listOf(100, 110, 120, 130, 140).map { RideStep(it, 1, 0.5) }, frameMs = 100,
    )

    private fun number(ms: Long): String {
        val shot = LoopFrames.frame(ride, LoopFrames.step(ride, ms))
        return ((shot.content as FieldContent.Values).main as MainText.Text).text
    }

    /** Each number for its time, then from the first again. */
    @Test
    fun eachNumberStandsForItsTime() {
        val shown = mapOf(
            0L to 100, 99L to 100, 100L to 110, 499L to 140, 500L to 100, 5_100L to 110,
        )
        for ((ms, number) in shown) assertEquals("$ms", "$number", number(ms))
        for ((ms, left) in mapOf(0L to 100L, 1L to 99L, 99L to 1L, 100L to 100L)) {
            assertEquals("$ms", left, LoopFrames.untilNext(ride, ms))
        }
    }

    /**
     * A few frames after the one shown are planned, each once. After a pause, or a tick that came
     * late, those that have gone by are left out.
     */
    @Test
    fun aFewFramesArePlannedAheadEachOnce() {
        assertEquals((1L..8L).toList(), LoopFrames.ahead(step = 0, asked = 0).toList())
        assertEquals(listOf(9L), LoopFrames.ahead(step = 1, asked = 8).toList())
        assertEquals(emptyList<Long>(), LoopFrames.ahead(step = 1, asked = 9).toList())
        assertEquals((41L..48L).toList(), LoopFrames.ahead(step = 40, asked = 9).toList())
    }

    private companion object {
        val FIELD = FieldShot(
            content = FieldContent.Values(
                name = FieldName("HR", emptyList()),
                icons = emptyList(),
                main = MainText.Text("142", live = true),
                second = null,
                nameProbe = NameProbe("142", null),
                widest = "000",
                bar = ZoneBar(ZoneKind.HR, 5, ZoneSpot(2, 6), average = null),
            ),
            style = FieldStyle(
                layout = Layout.BASELINE,
                iconOrder = IconOrder.MAIN_FIRST,
                secondarySize = 0,
                line = Line.BELOW,
                longNames = LongNames.SHORTEN,
                mainSize = MainSize.PER_FIELD,
                zoneBar = true,
                dataIcons = true,
                lapAvgBar = false,
            ),
            palette = PaletteSpec(
                Theme.LIGHT,
                ColourIds.KAROO,
                Highlight.MAIN,
                ZoneColours.SHADES,
                ZoneTint.ALWAYS_COLOUR,
                MainTone.DEFAULT,
                lastZones = true,
            ),
        )
    }
}

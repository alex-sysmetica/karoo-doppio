package com.alex.karoo.doppio.app.ui.elements

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.FieldLoop
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.ZoneLoop
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The zone loop of the zones step: HR climbs through 5 frames and POWER through 7, together, in
 * one cycle of 3.5 s, each frame for its share of the cycle with hard cuts. Without a loop the
 * pair shows its still frame.
 */
class PairFramesTest {
    private val hr = List(5) { frame("hr", it + 1) }
    private val power = List(7) { frame("power", it + 1) }
    private val still = FieldPair(
        ElementId("pair"),
        RectPx(0.0, 154.0, 480.0, 120.0),
        a = frame("hr", 3),
        b = frame("power", 5),
        scale = 0.95,
        pad = 12,
    )
    private val looping = still.copy(loop = ZoneLoop(hr, power, 3500))

    @Test
    fun withoutALoopThePairShowsItsStillFrame() {
        for (t in listOf(0L, 699L, 1750L, 3499L, 10_000L)) {
            assertEquals(still.a to still.b, PairFrames.at(still, t))
        }
    }

    @Test
    fun eachFrameHoldsItsShareOfTheCycle() {
        // HR: 700 ms a frame. POWER: 500 ms a frame.
        assertEquals(hr[0] to power[0], PairFrames.at(looping, 0))
        assertEquals(hr[0] to power[0], PairFrames.at(looping, 499))
        assertEquals(hr[0] to power[1], PairFrames.at(looping, 500))
        assertEquals(hr[0] to power[1], PairFrames.at(looping, 699))
        assertEquals(hr[1] to power[1], PairFrames.at(looping, 700))
        assertEquals(hr[2] to power[4], PairFrames.at(looping, 2000))
        assertEquals(hr[4] to power[6], PairFrames.at(looping, 3499))
    }

    @Test
    fun theCycleStartsAgainAtZoneOne() {
        assertEquals(hr[0] to power[0], PairFrames.at(looping, 3500))
        assertEquals(hr[1] to power[2], PairFrames.at(looping, 3500 + 1000))
        assertEquals(hr[4] to power[6], PairFrames.at(looping, 7 * 3500 - 1L))
    }

    @Test
    fun everyFrameIsShownInOrderAndOnlyOnce() {
        val hrShown = (0 until 3500).map { PairFrames.frame(it.toLong(), 5, 3500) }
        assertEquals((0 until 5).toList(), hrShown.distinct())
        assertEquals(List(5) { 700 }, hrShown.groupingBy { it }.eachCount().values.toList())
        val powerShown = (0 until 3500).map { PairFrames.frame(it.toLong(), 7, 3500) }
        assertEquals((0 until 7).toList(), powerShown.distinct())
        assertEquals(List(7) { 500 }, powerShown.groupingBy { it }.eachCount().values.toList())
    }

    @Test
    fun theNextCutIsTheNearerOfTheTwo() {
        val loop = looping.loop!!
        assertEquals(500L, PairFrames.untilNext(loop, 0))
        assertEquals(1L, PairFrames.untilNext(loop, 499))
        assertEquals(200L, PairFrames.untilNext(loop, 500))
        assertEquals(300L, PairFrames.untilNext(loop, 700))
        assertEquals(1L, PairFrames.untilNext(loop, 3499))
    }

    /** A shot that stands for frame [n] of [side]: an empty cup with its own words. */
    /** A ride (KE-206): each frame for its time, then from the first again. */
    @Test
    fun aRideShowsEachFrameForItsTime() {
        val ride = FieldLoop(hr, frameMs = 800)
        val shown = mapOf(0L to 0, 799L to 0, 800L to 1, 3_999L to 4, 4_000L to 0, 40_800L to 1)
        for ((ms, frame) in shown) assertEquals("$ms", frame, LoopFrames.at(ride, ms))
        for ((ms, left) in mapOf(0L to 800L, 1L to 799L, 799L to 1L, 800L to 800L)) {
            assertEquals("$ms", left, LoopFrames.untilNext(ride, ms))
        }
    }

    private fun frame(side: String, n: Int) = FieldShot(
        content = null,
        style = STYLE,
        palette = PALETTE,
        emptyWords = "$side $n",
    )

    private companion object {
        val STYLE = FieldStyle(
            layout = Layout.BASELINE,
            iconOrder = IconOrder.MAIN_FIRST,
            secondarySize = 0,
            line = Line.BELOW,
            longNames = LongNames.SHORTEN,
            mainSize = MainSize.PER_FIELD,
            zoneBar = true,
            dataIcons = true,
            lapAvgBar = false,
        )
        val PALETTE = PaletteSpec(
            Theme.LIGHT,
            ColourIds.KAROO,
            Highlight.MAIN,
            ZoneColours.SHADES,
            ZoneTint.ALWAYS_COLOUR,
            MainTone.DEFAULT,
        )
    }
}

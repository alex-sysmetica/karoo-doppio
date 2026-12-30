package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.layout.ChipGeometry
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three looks of a zone (KE-206): the chip with its number, the chip with a tenth too, and the
 * bar. What the fields around them share, whichever look one has.
 */
class ZoneLookTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val env = FieldFixtures.layoutEnv(FakeMetrics)

    private fun style(layout: Layout, bar: Boolean, main: MainSize = MainSize.PER_FIELD) =
        FieldStyle(
            layout = layout, iconOrder = IconOrder.MAIN_FIRST, secondarySize = 0,
            line = Line.BELOW, longNames = LongNames.SHORTEN, mainSize = main, zoneBar = bar,
            dataIcons = true, lapAvgBar = false,
        )

    private fun zone(tenth: Int?, n: Int = 2, of: Int = 5, word: String = "ZONE") =
        Second.Zone(n, of, ZoneKind.HR, word, IconIds.HR_HEART, live = true, tenth = tenth)

    /** Also with the longest word for a zone, a chip with a tenth has room in every cell. */
    @Test
    fun everyCellHasRoomForATenth() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        var chips = 0
        FixtureLoader.plans(gz)
            .filter { ".tenth." in it.case.id && it.case.palette.theme == Theme.LIGHT }
            .filter { !it.case.style.zoneBar }
            .forEach { plan ->
                val zone = (plan.case.content as FieldContent.Values).second as Second.Zone
                val texts = plan.ops.filterIsInstance<DrawOp.Line>().map { it.text }
                assertTrue(plan.case.id, "${zone.word} ${zone.n}.${zone.tenth}" in texts)
                chips++
            }
        assertTrue("no chip with a tenth is recorded", chips > 0)
    }

    /** The chip keeps its width through all tenths and all zones, so it never jumps in a ride. */
    @Test
    fun aTenthNeverChangesTheWidthOfTheChip() {
        val widths = (1..5).flatMap { n -> (0..9).map { zone(it, n) } }
            .map { ChipGeometry.of(it, 25, env).w }
        assertEquals(1, widths.distinct().size)
        assertTrue(widths.first() > ChipGeometry.of(zone(null), 25, env).w)
    }

    /** Fields side by side at one main size: the look of a zone never tells them apart. */
    @Test
    fun theOneMainSizeIsTheSameForEveryLook() {
        for (cell in CellTableGen.all.map { engine.cell(it.key) }) {
            val sizes = listOf(true, false).map {
                val same = style(Layout.BASELINE, bar = it, main = MainSize.SAME)
                engine.sameMainSize(cell, same, FieldEnv(cardsOff = false))
            }
            assertEquals(cell.m.key, 1, sizes.distinct().size)
        }
    }
}

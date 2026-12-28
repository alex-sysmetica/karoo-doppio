package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.layout.ChipGeometry
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What stands beside the number of a zone (KE-202): the tenth is part of the content, the bars of
 * the style. Header draws both together; Baseline, where both have no room beside the main value,
 * the tenth alone.
 */
class ZoneDetailTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val env = FieldFixtures.layoutEnv(FakeMetrics)

    private fun style(layout: Layout, meter: Boolean, main: MainSize = MainSize.PER_FIELD) =
        FieldStyle(
            layout = layout, iconOrder = IconOrder.MAIN_FIRST, secondarySize = 0,
            line = Line.BELOW, longNames = LongNames.SHORTEN, mainSize = main, zoneMeter = meter,
            dataIcons = true, lapAvgBar = false,
        )

    private fun zone(tenth: Int?, n: Int = 2, of: Int = 5) =
        Second.Zone(n, of, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true, tenth = tenth)

    private fun plan(cell: String, second: Second, style: FieldStyle): FieldPlan {
        val content = FieldContent.Values(
            FieldName("HEART RATE", emptyList()), listOf(IconIds.HR_HEART),
            MainText.Text("142", live = true), second,
        )
        return engine.plan(
            FieldSpec(engine.cell(cell), content, style, FieldEnv(cardsOff = false)),
        )
    }

    /** The bars among [ops], a box in the chip's ink each: one for every zone [of] the rider's. */
    private fun bars(ops: List<DrawOp>, of: Int): Int =
        ops.count { it is DrawOp.Box && (it.role as? ColourRole.ZoneInk)?.of == of }

    private fun texts(ops: List<DrawOp>): List<String> =
        ops.filterIsInstance<DrawOp.Line>().map { it.text }

    /**
     * In every cell and every look that is recorded, also with the longest word for a zone, the
     * tenth is drawn. In Header the bars stand beside it, but for the two largest second values
     * over the name: there a half-width cell may have no room for them.
     */
    @Test
    fun everyCellHasRoomForItsZoneDetail() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        var both = 0
        var tenth = 0
        FixtureLoader.plans(gz)
            .filter { ".tenth." in it.case.id && it.case.palette.theme == Theme.LIGHT }
            .forEach { plan ->
                val zone = (plan.case.content as FieldContent.Values).second as Second.Zone
                val text = "${zone.word} ${zone.n}.${zone.tenth}"
                assertTrue(plan.case.id, text in texts(plan.ops))
                val header = plan.case.style.layout == Layout.HEADER
                val asked = header && plan.case.style.zoneMeter
                val bars = bars(plan.ops, zone.of)
                val tight = plan.case.style.line == Line.ABOVE && plan.case.style.secondarySize > 1
                if (!asked) assertEquals(plan.case.id, 0, bars)
                if (asked && !tight) assertEquals(plan.case.id, zone.of, bars)
                if (bars > 0) both++ else tenth++
            }
        assertTrue("$both with both, $tenth with the tenth alone", both > 0 && tenth > 0)
    }

    /** Also while the zone is missing or held: a field never changes its room at its first zone. */
    @Test
    fun baselineDrawsTheTenthWithoutTheBars() {
        for (cell in CellTableGen.all.map { it.key }) for (main in MainSize.entries) {
            val on = style(Layout.BASELINE, meter = true, main = main)
            val off = on.copy(zoneMeter = false)
            val chip = zone(9)
            val missing = Second.Missing(chip.icon, zone = true, chip = chip)
            for (second in listOf(chip, missing, Second.Held(chip))) {
                assertEquals("$cell $second", plan(cell, second, off), plan(cell, second, on))
            }
        }
    }

    /** The chip keeps its width through all tenths and all zones, so it never jumps in a ride. */
    @Test
    fun aTenthNeverChangesTheWidthOfTheChip() {
        for (meter in listOf(true, false)) {
            val widths = (1..5).flatMap { n -> (0..9).map { zone(it, n) } }
                .map { ChipGeometry.of(it, 25, meter, env).w }
            assertEquals(1, widths.distinct().size)
            assertTrue(widths.first() > ChipGeometry.of(zone(null), 25, meter, env).w)
        }
    }

    /** Fields side by side at one main size: what stands beside a zone never tells them apart. */
    @Test
    fun theOneMainSizeIsTheSameForEveryDetail() {
        for (cell in CellTableGen.all.map { engine.cell(it.key) }) {
            val sizes = listOf(true, false).map {
                val same = style(Layout.BASELINE, meter = it, main = MainSize.SAME)
                engine.sameMainSize(cell, same, FieldEnv(cardsOff = false))
            }
            assertEquals(cell.m.key, 1, sizes.distinct().size)
        }
    }
}

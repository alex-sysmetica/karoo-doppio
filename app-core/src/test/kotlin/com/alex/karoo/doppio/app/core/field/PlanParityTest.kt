package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The engine's display lists against the recorded ones, every line of `plans.jsonl.gz`: every
 * field of every op, the role as recorded, the plan's size and its header band. Sizes and texts
 * are equal, coordinates within [Diff.PX].
 *
 * Left out, and counted: the lines of an example field with an extra in Header
 * ([extraInHeader]). That field is a Baseline pair in every style.
 *
 * A layout object that is still a stub has its test skipped. See [Parity].
 */
class PlanParityTest {
    @Test
    fun emptyLayout() = parity().check(Group.EMPTY)

    @Test
    fun emptyLayoutInAHeaderPair() = parity().check(Group.EMPTY_IN_HEADER)

    @Test
    fun baselineLayout() = parity().check(Group.BASELINE)

    @Test
    fun singleLayout() = parity().check(Group.SINGLE)

    @Test
    fun headerLayout() = parity().check(Group.HEADER)

    @Test
    fun headerSingle() = parity().check(Group.HEADER_SINGLE)

    @Test
    fun windDial() = parity().check(Group.WIND_DIAL)

    @Test
    fun zoneChip() = parity().check(Group.ZONE_CHIP)

    /** The recording has no gear ladder. */
    @Test
    fun everyCaseHasATest() =
        assertEquals(Group.entries.toSet() - Group.GEAR_LADDER, parity().groups)

    private companion object {
        private var run: Parity? = null

        /** One pass over the file for all tests of the class. The theme changes no plan. */
        fun parity(): Parity = run ?: FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            val engine = FieldFixtures.engine()
            val parity = Parity("PlanParityTest")
            var leftOut = 0
            FixtureLoader.plans(gz).filter { it.case.palette.theme == Theme.LIGHT }.forEach {
                val chip = it.chip
                if (it.case.extraInHeader) {
                    leftOut++
                } else if (chip == null) {
                    val spec = it.case.spec(engine)
                    parity.case(Group.of(engine, spec), it.case.id) { diffs(it, engine.plan(spec)) }
                } else {
                    parity.case(Group.ZONE_CHIP, it.case.id) {
                        diffs(it, engine.zoneChip(chip.zone, chip.sizePx, chip.meter))
                    }
                }
            }
            println("PlanParityTest: $leftOut lines with an extra in Header left out")
            parity
        }.also { run = it }

        fun diffs(expected: PlanCase, plan: FieldPlan): List<String> = Diff().apply {
            same("w", expected.w, plan.w)
            same("h", expected.h, plan.h)
            same("headerBandPx", expected.headerBandPx, plan.headerBandPx)
            ops(expected.ops, plan.ops)
        }.lines
    }
}

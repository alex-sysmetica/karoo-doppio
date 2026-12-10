package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The engine's display lists against the recorded ones, every line of `plans.jsonl.gz`: every
 * field of every op, the role as recorded, the plan's size and its header band. Sizes and texts
 * are equal, coordinates within [Diff.PX].
 *
 * Left out, and counted:
 *
 * - The lines of an example field with an extra in Header ([extraInHeader]). That field is a
 *   Baseline pair in every style.
 * - Header under Main size Same for all ([sameInHeader]). The engine plans it at Per field.
 * - Header recorded with its second value on the left ([leftInHeader]): the engine sets it on the
 *   right (KE-114).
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
    fun windDial() = parity().check(Group.WIND_DIAL)

    @Test
    fun zoneChip() = parity().check(Group.ZONE_CHIP)

    /** The recording has no gear ladder. */
    @Test
    fun everyCaseHasATest() =
        assertEquals(Group.entries.toSet() - Group.GEAR_LADDER, parity().groups)

    /**
     * The lines of Header under Same for all and of Header on the left that are left out, and the
     * Header ones that run. The numbers are the recorded fixtures': a new export of them re-pins
     * these, not the engine.
     */
    @Test
    fun headerUnderSameForAllAndOnTheLeftIsLeftOut() {
        assertEquals(MOVED_BY_SIDE.size, parity().counted(Counted.MOVED_BY_SIDE))
        assertEquals(2_128, parity().counted(Counted.SAME_IN_HEADER))
        assertEquals(1_500, parity().counted(Counted.LEFT_IN_HEADER))
        assertEquals(967, parity().counted(Counted.HEADER_RUN))
    }

    private companion object {
        private var run: Parity? = null

        /**
         * A pair's words under Secondary line Above, recorded with the second value on the
         * left: the second value it no longer meets over the later main icons lets the header
         * end a row higher (KE-114). The words draw no second value, so every other such line
         * still runs.
         */
        val MOVED_BY_SIDE = setOf(
            "238x126l.h6al-fit.power.nd-start",
            "238x142l.h6al-fit.power.nd-start",
        )

        /** One pass over the file for all tests of the class. The theme changes no plan. */
        fun parity(): Parity = run ?: FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            val engine = FieldFixtures.engine()
            val parity = Parity("PlanParityTest")
            var leftOut = 0
            FixtureLoader.plans(gz).filter { it.case.palette.theme == Theme.LIGHT }.forEach {
                val chip = it.chip
                if (it.case.extraInHeader) {
                    leftOut++
                } else if (it.case.sameInHeader) {
                    parity.count(Counted.SAME_IN_HEADER)
                } else if (chip == null && it.case.leftInHeader &&
                    Group.of(engine, it.case.spec(engine)) == Group.HEADER
                ) {
                    parity.count(Counted.LEFT_IN_HEADER)
                } else if (it.case.id in MOVED_BY_SIDE) {
                    // Counted only while it still differs, so the list cannot go stale.
                    val plan = engine.plan(it.case.spec(engine))
                    if (diffs(it, plan).isNotEmpty()) parity.count(Counted.MOVED_BY_SIDE)
                } else if (chip == null) {
                    parity.ran(it.case.style)
                    val spec = it.case.spec(engine)
                    parity.case(Group.of(engine, spec), it.case.id) { diffs(it, engine.plan(spec)) }
                } else {
                    parity.case(Group.ZONE_CHIP, it.case.id) {
                        diffs(it, engine.zoneChip(chip.zone, chip.sizePx, chip.meter))
                    }
                }
            }
            println(
                "PlanParityTest: left out $leftOut lines with an extra in Header and " +
                    "${parity.counted(Counted.SAME_IN_HEADER)} of Header under Same for all and " +
                    "${parity.counted(Counted.LEFT_IN_HEADER)} of Header on the left; " +
                    "ran ${parity.counted(Counted.HEADER_RUN)} under Header and " +
                    "${parity.counted(Counted.BASELINE_RUN)} under Baseline, and the chips",
            )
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

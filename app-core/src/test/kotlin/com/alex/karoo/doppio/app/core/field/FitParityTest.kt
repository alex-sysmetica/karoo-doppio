package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The engine's fits against the recorded ones, every case of `fits.jsonl.gz` that a plan answers:
 * the cases of the matrix and the same cases with other digits. The held seconds, the fallback
 * plans and Baseline's main sizes of Same for all have tests of their own.
 *
 * A layout object that is still a stub has its test skipped. See [Parity].
 */
class FitParityTest {
    @Test
    fun emptyLayout() = parity().check(Group.EMPTY)

    @Test
    fun baselineLayout() = parity().check(Group.BASELINE)

    @Test
    fun singleLayout() = parity().check(Group.SINGLE)

    @Test
    fun headerLayout() = parity().check(Group.HEADER)

    @Test
    fun windDial() = parity().check(Group.WIND_DIAL)

    @Test
    fun gearLadder() = parity().check(Group.GEAR_LADDER)

    /** A lone chip has no fit. */
    @Test
    fun everyCaseHasATest() =
        assertEquals(Group.entries.toSet() - Group.ZONE_CHIP, parity().groups)

    /** Every case of the table under Header and under Baseline runs ([FieldCases.planFits]). */
    @Test
    fun headerAndBaselineCasesRun() {
        assertEquals(FieldCases.planFits(Layout.HEADER), parity().counted(Counted.HEADER_RUN))
        assertEquals(FieldCases.planFits(Layout.BASELINE), parity().counted(Counted.BASELINE_RUN))
    }

    private companion object {
        private var run: Parity? = null

        /** One pass over the file for all tests of the class. */
        fun parity(): Parity = run ?: FieldFixtures.read(FieldFixtures.FITS) { gz ->
            val engine = FieldFixtures.engine()
            val parity = Parity("FitParityTest")
            FixtureLoader.fits(gz).filterIsInstance<FitCase>().filter { it.isPlan }.forEach {
                parity.ran(it.case.style)
                val spec = it.case.spec(engine)
                parity.case(Group.of(engine, spec), it.id) { diffs(engine, spec, it.out) }
            }
            println(
                "FitParityTest: ran ${parity.counted(Counted.HEADER_RUN)} under Header and " +
                    "${parity.counted(Counted.BASELINE_RUN)} under Baseline",
            )
            parity
        }.also { run = it }

        fun diffs(engine: FieldEngine, spec: FieldSpec, out: FitOut): List<String> {
            val fit = engine.plan(spec).fit
            return Diff().apply {
                same("m", out.m, fit.main)
                same("s", out.s, fit.second)
                same("secText", out.secText, fit.secondText)
                same("step", out.step, fit.step)
                same("stepDown", out.stepDown, fit.stepDown)
                same("baseline", out.baseline, spec.cell.baseline.toDouble())
                near("secondBaseline", out.secondBaseline, fit.secondBaseline)
                near("labelTop", out.labelTop, fit.labelTop)
                near("iconY", out.iconY, fit.iconY)
                same("name", out.name, fit.name)
                same("nameSize", out.nameSize, fit.nameSize)
                same("same", out.same, fit.sameSize)
                same("cellExact", spec.cell.exact, fit.cellExact)
            }.lines
        }
    }
}

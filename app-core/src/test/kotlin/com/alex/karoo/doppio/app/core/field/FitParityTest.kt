package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The engine's fits against the recorded ones, every case of `fits.jsonl.gz` that a plan answers:
 * the cases of the matrix and the same cases with other digits. The held seconds, the fallback
 * plans and Baseline's main sizes of Same for all have tests of their own.
 *
 * Left out, and counted:
 *
 * - The cases of an example field with an extra in Header ([extraInHeader]). That field is a
 *   Baseline pair in every style.
 * - Header under Main size Same for all ([sameInHeader]). The engine plans it at Per field.
 * - Header recorded with its second value on the left ([leftInHeader]): the engine sets it on the
 *   right (KE-114).
 * - A Baseline pair whose second value has no number ([dashedInBaseline]): the engine draws "--"
 *   there (KE-120).
 * - A pair whose main shows words, where the mock dropped the second value ([wordsKeepSecond]):
 *   the engine keeps it (KE-122).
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

    /** The recording has no gear ladder, and a lone chip has no fit. */
    @Test
    fun everyCaseHasATest() = assertEquals(
        Group.entries.toSet() - Group.GEAR_LADDER - Group.ZONE_CHIP,
        parity().groups,
    )

    /**
     * The cases of Header under Same for all and of Header on the left that are left out, and the
     * Header ones that run. The numbers are the recorded fixtures': a new export of them re-pins
     * these, not the engine.
     */
    @Test
    fun headerUnderSameForAllAndOnTheLeftIsLeftOut() {
        assertEquals(31_407, parity().counted(Counted.SAME_IN_HEADER))
        assertEquals(23_731, parity().counted(Counted.LEFT_IN_HEADER))
        assertEquals(17_385, parity().counted(Counted.HEADER_RUN))
    }

    /** The Baseline cases left out for a second value without a number, of the same fixtures. */
    @Test
    fun wordsThatKeepTheirSecondAreLeftOut() =
        assertEquals(1_634, parity().counted(Counted.WORDS_KEEP_SECOND))

    @Test
    fun baselineWithoutASecondNumberIsLeftOut() =
        assertEquals(2_280, parity().counted(Counted.DASHED_IN_BASELINE))

    private companion object {
        private var run: Parity? = null

        /** One pass over the file for all tests of the class. */
        fun parity(): Parity = run ?: FieldFixtures.read(FieldFixtures.FITS) { gz ->
            val engine = FieldFixtures.engine()
            val parity = Parity("FitParityTest")
            var leftOut = 0
            FixtureLoader.fits(gz).filterIsInstance<FitCase>().filter { it.isPlan }.forEach {
                if (it.case.extraInHeader) {
                    leftOut++
                } else if (it.case.sameInHeader) {
                    parity.count(Counted.SAME_IN_HEADER)
                } else if (it.case.wordsKeepSecond) {
                    parity.count(Counted.WORDS_KEEP_SECOND)
                } else if (it.case.leftInHeader &&
                    Group.of(engine, it.case.spec(engine)) == Group.HEADER
                ) {
                    parity.count(Counted.LEFT_IN_HEADER)
                } else if (it.case.dashedInBaseline &&
                    Group.of(engine, it.case.spec(engine)) == Group.BASELINE
                ) {
                    parity.count(Counted.DASHED_IN_BASELINE)
                } else {
                    parity.ran(it.case.style)
                    val spec = it.case.spec(engine)
                    parity.case(Group.of(engine, spec), it.id) { diffs(engine, spec, it.out) }
                }
            }
            println(
                "FitParityTest: left out $leftOut cases with an extra in Header and " +
                    "${parity.counted(Counted.SAME_IN_HEADER)} of Header under Same for all and " +
                    "${parity.counted(Counted.LEFT_IN_HEADER)} of Header on the left; " +
                    "ran ${parity.counted(Counted.HEADER_RUN)} under Header and " +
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

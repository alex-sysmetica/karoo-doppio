package com.alex.karoo.doppio.app.core.field

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The one main size of a cell under Main size Same for all, against every size the recording
 * worked out: each line of `fits.jsonl.gz` tagged `same`. Only Baseline has one: Header has no
 * Same for all, so the recorded Header sizes are left out, and counted.
 */
class SameSizeTest {
    @Test
    fun baselineLayout() = run().check(Group.BASELINE)

    /**
     * The recorded Header sizes that are left out, and the Baseline ones that run.
     * The numbers are the recorded fixtures': a new export of them re-pins these, not the engine.
     */
    @Test
    fun headerIsLeftOut() {
        assertEquals(532, run().counted(Counted.SAME_IN_HEADER))
        assertEquals(57, run().counted(Counted.BASELINE_RUN))
    }

    private companion object {
        private var run: Parity? = null

        /** One pass over the file for all tests of the class. */
        fun run(): Parity = run ?: FieldFixtures.read(FieldFixtures.FITS) { gz ->
            val engine = FieldFixtures.engine()
            val parity = Parity("SameSizeTest")
            FixtureLoader.fits(gz).filterIsInstance<SameCase>().forEach {
                if (it.style.layout == Layout.HEADER) {
                    parity.count(Counted.SAME_IN_HEADER)
                } else {
                    parity.ran(it.style)
                    parity.case(Group.BASELINE, it.id) { diffs(engine, it) }
                }
            }
            println(
                "SameSizeTest: left out ${parity.counted(Counted.SAME_IN_HEADER)} Header sizes",
            )
            parity
        }.also { run = it }

        fun diffs(engine: FieldEngine, case: SameCase): List<String> = Diff().apply {
            val cell = engine.cell(case.cellKey)
            same("main", case.main, engine.sameMainSize(cell, case.style, case.env))
        }.lines
    }
}

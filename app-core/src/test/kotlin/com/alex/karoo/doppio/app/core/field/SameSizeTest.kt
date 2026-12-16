package com.alex.karoo.doppio.app.core.field

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one main size of a cell under Main size Same for all, against every size the recording
 * worked out: each line of `fits.jsonl.gz` tagged `same`. Only Baseline has one: Header has no
 * Same for all, so the recorded Header sizes are left out, and counted.
 */
class SameSizeTest {
    @Test
    fun baselineLayout() = run().check(Group.BASELINE)

    /** The recording holds Baseline's main sizes of Same for all, and only those. */
    @Test
    fun baselineSizesRun() {
        assertTrue(run().counted(Counted.BASELINE_RUN) > 0)
        assertEquals(0, run().counted(Counted.HEADER_RUN))
    }

    private companion object {
        private var run: Parity? = null

        /** One pass over the file for all tests of the class. */
        fun run(): Parity = run ?: FieldFixtures.read(FieldFixtures.FITS) { gz ->
            val engine = FieldFixtures.engine()
            val parity = Parity("SameSizeTest")
            FixtureLoader.fits(gz).filterIsInstance<SameCase>().forEach {
                parity.ran(it.style)
                parity.case(Group.BASELINE, it.id) { diffs(engine, it) }
            }
            parity
        }.also { run = it }

        fun diffs(engine: FieldEngine, case: SameCase): List<String> = Diff().apply {
            val cell = engine.cell(case.cellKey)
            same("main", case.main, engine.sameMainSize(cell, case.style, case.env))
        }.lines
    }
}

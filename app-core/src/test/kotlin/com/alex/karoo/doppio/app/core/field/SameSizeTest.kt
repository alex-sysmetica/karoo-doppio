package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.SameProbeSetsGen
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

/**
 * The one main size of a cell under Main size Same for all, against every size the recording
 * worked out: each line of `fits.jsonl.gz` tagged `same`. Header's size comes from the widest
 * kinds of pair beside every icon set a field can have; the recording names how many sets it
 * probed, and the generated table must have as many.
 */
class SameSizeTest {
    @Test
    fun headerLayout() = run().check(Group.HEADER)

    @Test
    fun baselineLayout() = run().check(Group.BASELINE)

    private companion object {
        private var run: Parity? = null

        /** One pass over the file for all tests of the class. */
        fun run(): Parity = run ?: FieldFixtures.read(FieldFixtures.FITS) { gz ->
            val engine = FieldFixtures.engine()
            val parity = Parity("SameSizeTest")
            FixtureLoader.fits(gz).filterIsInstance<SameCase>().forEach {
                val group = when (it.style.layout) {
                    Layout.BASELINE -> Group.BASELINE
                    Layout.HEADER -> Group.HEADER
                }
                parity.case(group, it.id) { diffs(engine, it) }
            }
            parity
        }.also { run = it }

        fun diffs(engine: FieldEngine, case: SameCase): List<String> = Diff().apply {
            val cell = engine.cell(case.cellKey)
            same("main", case.main, engine.sameMainSize(cell, case.style, case.env))
            if (case.style.layout == Layout.HEADER) {
                val probes = Json.parseToJsonElement(case.probes).jsonObject
                val sets = probes.getValue("icons").jsonObject.getValue("sets").jsonPrimitive.int
                same("probe sets", sets, SameProbeSetsGen.sets.size)
            }
        }.lines
    }
}

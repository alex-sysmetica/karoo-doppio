package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import java.io.File
import java.nio.file.Files
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The field recorder on the JVM, over stand-in metrics, in one cell: what it writes reads back
 * through [FixtureLoader], and the engine over the replayed measurements gives every recorded fit,
 * plan and name again. So the files hold every measurement a replay asks, and the writer and the
 * readers agree, before anyone records on the emulator.
 */
class FieldRecorderTest {
    @Test
    fun aRecordingReadsBackAndReplays() {
        val dir = Files.createTempDirectory("field").toFile()
        try {
            val recording = RecordingMetrics(FakeMetrics)
            val lines = FieldRecorder.Lines()
            FieldRecorder(recording).record(lines, listOf(CELL))
            val noInk = JsonObject(emptyMap())
            val metrics = FieldFormat.metrics(recording, "stand-in", emptyMap(), noInk)
            FieldFormat.write(dir, FieldFormat.head("stand-in"), lines, metrics)

            val replay = file(dir, FieldFormat.METRICS) { FixtureLoader.metrics(it) }
            val engine =
                FieldEngine(FieldTokensGen, CellTableGen, IconInkGen, IconChoicesGen, replay)
            var fits = 0
            file(dir, FieldFormat.FITS) { gz ->
                FixtureLoader.fits(gz).filterIsInstance<FitCase>().forEach { line ->
                    val spec = FieldSpec(
                        engine.cell(line.case.cellKey), line.case.content, line.case.style,
                        line.case.env,
                    )
                    val fit = if (line.safe) engine.safePlan(spec).fit else engine.plan(spec).fit
                    assertEquals(line.id, line.out.m, fit.main)
                    assertEquals(line.id, line.out.name, fit.name)
                    assertEquals(line.id, line.out.secText, fit.secondText)
                    fits++
                }
            }
            var plans = 0
            file(dir, FieldFormat.PLANS) { gz ->
                FixtureLoader.plans(gz).filter { it.chip == null }.forEach { plan ->
                    val spec = FieldSpec(
                        engine.cell(plan.case.cellKey), plan.case.content, plan.case.style,
                        plan.case.env,
                    )
                    assertEquals(plan.case.id, plan.ops.size, engine.plan(spec).ops.size)
                    assertEquals(plan.case.id, plan.ops.size, plan.hex.size)
                    plans++
                }
            }
            val names = file(dir, FieldFormat.NAMES) { FixtureLoader.names(it).count() }
            assertTrue("$fits fits", fits > FieldCases.looks.size * FieldCases.fields.size)
            assertTrue("$plans plans", plans > 0)
            assertTrue("$names names", names > 0)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun <T> file(dir: File, name: String, read: (java.io.InputStream) -> T): T =
        File(dir, name).inputStream().use(read)

    private companion object {
        const val CELL = "238x126"
    }
}

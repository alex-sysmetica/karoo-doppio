package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
            val metrics = FieldFormat.metrics(recording, "stand-in", emptyMap())
            FieldFormat.write(dir, FieldFormat.head("stand-in"), lines, metrics)

            val replay = file(dir, FieldFormat.METRICS) { FixtureLoader.metrics(it) }
            assertEquals(FakeMetrics.id to FakeMetrics.standIn, replay.id to replay.standIn)
            assertEquals(DRAWINGS, replay.iconInk.size)
            replay.iconInk.forEach { (id, ink) -> assertEquals(id, IconInkGen.of(IconId(id)), ink) }
            val engine =
                FieldEngine(
                    FieldTokensGen, CellTableGen, IconInkGen, IconChoicesGen, HeaderIconsGen,
                    BaselineIconsGen, replay,
                )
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

    /**
     * The code's icon ink is written as the recordings have always written it, so a recording
     * changes only the ink that moved: one entry for every plain drawing, by id in sorted order,
     * top before bottom, a whole number without `.0`, and no entry for a marked icon, which its
     * twins draw, nor for a choice id.
     */
    @Test
    fun theIconInkKeepsTheRecordingsShape() {
        val ink = FieldFormat.iconInk()
        assertEquals(DRAWINGS, ink.size)
        assertEquals(ink.keys.sorted(), ink.keys.toList())
        assertEquals("""{"top":7.25,"bottom":30.25}""", "${ink[IconIds.DP_GLYPH.value]}")
        assertEquals("""{"top":4,"bottom":34}""", "${ink[IconIds.BT_DRAIN.value]}")
        assertNull(ink[IconIds.LS_BADGE_AVG_SPEED.value])
        assertNull(ink[IconIds.MAX_SPEED.value])
    }

    private fun <T> file(dir: File, name: String, read: (java.io.InputStream) -> T): T =
        File(dir, name).inputStream().use(read)

    private companion object {
        const val CELL = "238x126"

        /** The plain drawings, as IconInkGenTest counts them. */
        const val DRAWINGS = 39
    }
}

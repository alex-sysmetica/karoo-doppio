package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.field.TextQuery
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The comparison of a device's text answers with the recorded ones. */
class MetricsDumpTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val outDir: File get() = File(folder.root, "lab")

    /** A font whose every answer is [BOX], moved by [off]. It keeps the glyphs it was asked. */
    private class Moved(val off: TextBox = NOWHERE) : FieldMetrics {
        val glyphs = mutableListOf<String>()

        override val id = "plex-standin/skia"
        override val standIn = true

        override fun text(face: Face, sizePx: Double, text: String) = TextBox(
            advance = BOX.advance + off.advance,
            inkLeft = BOX.inkLeft + off.inkLeft,
            inkRight = BOX.inkRight + off.inkRight,
            ascent = BOX.ascent + off.ascent,
            descent = BOX.descent + off.descent,
        )

        override fun rows(probe: RowProbe): RowSpan = throw UnsupportedOperationException()

        override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> {
            glyphs += "$face $sizePx $ch"
            return listOf(RowInk(0, 2.5, 100.25))
        }
    }

    /**
     * The whole recording against itself: every query is asked and passes, and the two glyphs are
     * asked as they were recorded, else the replay throws.
     */
    @Test
    fun theRecordingPassesItsOwnCheck() {
        val recorded = RecordedFiles.read(RecordedFiles.METRICS, FixtureLoader::metrics)
        val count = RecordedFiles.read(RecordedFiles.METRICS, FixtureLoader::textQueries).size
        val report = MetricsDump.run(recorded, outDir)
        assertTrue(report.pass)
        assertEquals(count, report.deltas.size)
        assertEquals(0.0, report.worstAdvance.advanceEm, 0.0)
        assertEquals(0.0, report.worstInk.inkPx, 0.0)
        val answers = json(MetricsDump.ANSWERS)
        assertEquals(count, answers.getValue("text").jsonArray.size)
        answers.getValue("glyphRows").jsonArray.forEach { glyph ->
            assertEquals(400, glyph.jsonObject.getValue("rows").jsonArray.size)
        }
    }

    /** At 200 px the limits are 1 px of advance and 1 px of ink. */
    @Test
    fun anAnswerOnTheLimitPasses() {
        val box = TextBox(1.0, 1.0, -1.0, 1.0, -1.0)
        assertTrue(run(Moved(box)).pass)
    }

    @Test
    fun eachNumberOfAnAnswerIsJudgedInBothDirections() {
        listOf(1.01, -1.01).forEach { off ->
            mapOf(
                "advance" to NOWHERE.copy(advance = off),
                "inkLeft" to NOWHERE.copy(inkLeft = off),
                "inkRight" to NOWHERE.copy(inkRight = off),
                "ascent" to NOWHERE.copy(ascent = off),
                "descent" to NOWHERE.copy(descent = off),
            ).forEach { (number, box) -> assertFalse("$number $off", run(Moved(box)).pass) }
        }
    }

    /** The same pixel is twice as much of a text half as large. */
    @Test
    fun aDeltaCountsByTheSizeOfItsText() {
        val off = Moved(NOWHERE.copy(advance = 0.5, descent = 0.25))
        val report = run(off, query("BIG", 200.0), query("SMALL", 50.0))
        assertEquals(listOf("SMALL"), report.failures.map { it.query.text })
        assertEquals("SMALL", report.worstAdvance.query.text)
        assertEquals(0.01, report.worstAdvance.advanceEm, 1e-9)
        assertEquals(0.5, report.worstInk.inkPx, 1e-9)
    }

    @Test
    fun anAnswerThatIsNoNumberFails() {
        assertFalse(run(Moved(NOWHERE.copy(advance = Double.NaN))).pass)
        assertFalse(run(Moved(NOWHERE.copy(ascent = Double.NaN))).pass)
    }

    @Test
    fun theReportNamesTheWorstAnswersAndCountsEachFace() {
        run(
            Moved(NOWHERE.copy(advance = 0.5, inkRight = 0.5)),
            query("88", 200.0, Face.VALUE),
            query("ZONE 4", 50.0, Face.CHIP),
            query("SPEED", 125.0),
        )
        val failed = """{"face": "chip", "size": 50.0, "text": "ZONE 4", "advanceEm": 0.01,
            "inkPxAt100": 1.0}"""
        val expected = """
            {
              "pass": false,
              "id": "plex-standin/skia",
              "standIn": true,
              "advanceEmLimit": 0.005,
              "inkPxAt100Limit": 0.5,
              "queries": 3,
              "failed": 1,
              "worstAdvance": $failed,
              "worstInk": $failed,
              "faces": {
                "value": {"queries": 1, "failed": 0,
                          "worstAdvanceEm": 0.0025, "worstInkPxAt100": 0.25},
                "label": {"queries": 1, "failed": 0,
                          "worstAdvanceEm": 0.004, "worstInkPxAt100": 0.4},
                "chip": {"queries": 1, "failed": 1,
                         "worstAdvanceEm": 0.01, "worstInkPxAt100": 1.0}
              },
              "failures": [$failed]
            }
        """
        assertEquals(Json.parseToJsonElement(expected), json(MetricsDump.REPORT))
    }

    @Test
    fun theAnswersHoldTheRowsOfTheTwoSlashGlyphs() {
        val metrics = Moved()
        run(metrics)
        assertEquals(listOf("VALUE 200 /", "VALUE 200 1"), metrics.glyphs)
        val glyphs = json(MetricsDump.ANSWERS).getValue("glyphRows").jsonArray
        assertEquals(
            listOf("/", "1"),
            glyphs.map { it.jsonObject.getValue("ch").jsonPrimitive.content },
        )
    }

    /** Else a pull after a broken run would find the pass of the one before. */
    @Test
    fun aRunThatThrowsLeavesNoFileOfTheOneBefore() {
        run(Moved())
        assertEquals(2, outDir.list()?.size)
        assertThrows(IllegalStateException::class.java) {
            MetricsDump.run(Moved(), outDir) { error("no recording") }
        }
        assertEquals(0, outDir.list()?.size)
    }

    @Test
    fun aRecordingWithoutAQueryIsNoPass() {
        assertThrows(IllegalArgumentException::class.java) {
            MetricsDump.run(Moved(), outDir) { recording(emptyList()) }
        }
    }

    @Test
    fun theSummarySaysHowItWentAndWhereItWasWorst() {
        val off = Moved(NOWHERE.copy(advance = 0.5))
        val text = run(off, query("BIG", 200.0), query("SMALL", 50.0)).summary()
        assertTrue(text, text.startsWith("FAIL: 1 of 2 failed"))
        assertTrue(text, text.contains("0.0100 em, LABEL 50.0 \"SMALL\""))
        assertTrue(run(Moved()).summary().startsWith("PASS: 0 of 1 failed"))
    }

    private fun run(metrics: FieldMetrics, vararg queries: TextQuery): MetricsReport {
        val asked = queries.toList().ifEmpty { listOf(query("SPEED", 200.0)) }
        return MetricsDump.run(metrics, outDir) { recording(asked) }
    }

    private fun query(text: String, size: Double, face: Face = Face.LABEL) =
        TextQuery(face, size, text, BOX)

    /** A `metrics.json.gz` with these text queries alone. */
    private fun recording(queries: List<TextQuery>): InputStream {
        val entries = queries.joinToString(",") {
            """{"face": "${it.face.name.lowercase()}", "size": ${it.sizePx}, "text": "${it.text}",
                "advance": ${it.box.advance}, "inkLeft": ${it.box.inkLeft},
                "inkRight": ${it.box.inkRight}, "ascent": ${it.box.ascent},
                "descent": ${it.box.descent}}"""
        }
        val gz = ByteArrayOutputStream()
        GZIPOutputStream(gz).use { it.write("""{"text": [$entries]}""".toByteArray()) }
        return gz.toByteArray().inputStream()
    }

    private fun json(name: String): JsonObject =
        Json.parseToJsonElement(File(outDir, name).readText()).jsonObject

    private companion object {
        val BOX = TextBox(64.0, inkLeft = -2.0, inkRight = 60.0, ascent = 32.0, descent = 8.0)
        val NOWHERE = TextBox(0.0, 0.0, 0.0, 0.0, 0.0)
    }
}

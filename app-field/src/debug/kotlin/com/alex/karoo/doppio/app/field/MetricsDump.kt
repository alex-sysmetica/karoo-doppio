package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.field.TextQuery
import java.io.File
import java.io.InputStream
import java.util.Locale
import kotlin.math.abs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * DEBUG BUILDS ONLY (src/debug): asks a [FieldMetrics] every text query of the recording
 * `metrics.json.gz` again and compares the answers. It is the check of [AndroidFieldMetrics], on
 * an emulator or a device.
 */
object MetricsDump {
    /** Every answer, as [RecordingMetrics] writes them. */
    const val ANSWERS = "metrics-android.json"

    /** What the comparison found: [MetricsReport.toJson]. */
    const val REPORT = "metrics-report.json"

    /** The glyphs that the compact slash is made from, at the size it asks them at. */
    private const val SLASH_GLYPHS = "/1"
    private const val SLASH_SIZE = 200

    /**
     * Asks [metrics] everything, writes [ANSWERS] and [REPORT] into [outDir] and returns the
     * report. The pixel rows of the two slash glyphs are written, not judged: another rasteriser
     * may differ by a row. The files of an earlier run go first, so a run that throws leaves
     * none. [recording] opens the recorded file.
     */
    fun run(
        metrics: FieldMetrics,
        outDir: File,
        recording: () -> InputStream = { LabFixtures.open(LabFixtures.METRICS) },
    ): MetricsReport {
        val answers = File(outDir, ANSWERS)
        val report = File(outDir, REPORT)
        outDir.mkdirs()
        listOf(answers, report).forEach { it.delete() }

        val asked = RecordingMetrics(metrics)
        val deltas = recording().use(FixtureLoader::textQueries).map { query ->
            TextDelta.of(query, asked.text(query.face, query.sizePx, query.text))
        }
        SLASH_GLYPHS.forEach { asked.glyphRows(Face.VALUE, SLASH_SIZE, it) }
        val found = MetricsReport(metrics.id, metrics.standIn, deltas)
        answers.writeText(asked.toJson().toString())
        report.writeText(found.toJson().toString())
        return found
    }
}

/**
 * How far one answer is from the recorded one, whatever the sign. [advanceEm]: the advance, in em.
 * [inkPx]: the edge of the ink box that is farthest off, in px at 100 px.
 */
data class TextDelta(val query: TextQuery, val advanceEm: Double, val inkPx: Double) {
    /** Near enough in both. A delta that is no number is not. */
    val passes: Boolean get() = advanceEm <= ADVANCE_EM && inkPx <= INK_PX

    internal fun toJson(): JsonObject = buildJsonObject {
        put("face", query.face.name.lowercase())
        put("size", query.sizePx)
        put("text", query.text)
        put("advanceEm", advanceEm)
        put("inkPxAt100", inkPx)
    }

    companion object {
        /** The limits. An answer on the limit passes. */
        const val ADVANCE_EM = 0.005
        const val INK_PX = 0.5

        fun of(query: TextQuery, answer: TextBox): TextDelta {
            val recorded = query.box
            val ink = maxOf(
                maxOf(
                    abs(answer.inkLeft - recorded.inkLeft),
                    abs(answer.inkRight - recorded.inkRight),
                ),
                maxOf(
                    abs(answer.ascent - recorded.ascent),
                    abs(answer.descent - recorded.descent),
                ),
            )
            return TextDelta(
                query = query,
                advanceEm = abs(answer.advance - recorded.advance) / query.sizePx,
                inkPx = 100 * ink / query.sizePx,
            )
        }
    }
}

/**
 * What [MetricsDump.run] found for the metrics [id]. [standIn] is the metrics' own. On a Karoo it
 * is false: the value face is another font than the recorded one there, so only the label and the
 * chip face can pass.
 */
class MetricsReport(val id: String, val standIn: Boolean, val deltas: List<TextDelta>) {
    init {
        require(deltas.isNotEmpty()) { "the recording has no text query" }
    }

    val failures: List<TextDelta> get() = deltas.filterNot { it.passes }

    /** Every answer is near enough the recorded one. */
    val pass: Boolean get() = failures.isEmpty()

    /** The answer whose advance is farthest off. */
    val worstAdvance: TextDelta get() = deltas.worst { it.advanceEm }

    /** The answer whose ink box is farthest off. */
    val worstInk: TextDelta get() = deltas.worst { it.inkPx }

    /** The result, the limits, the two worst answers, a count per face, then every failure. */
    fun toJson(): JsonObject = buildJsonObject {
        put("pass", pass)
        put("id", id)
        put("standIn", standIn)
        put("advanceEmLimit", TextDelta.ADVANCE_EM)
        put("inkPxAt100Limit", TextDelta.INK_PX)
        put("queries", deltas.size)
        put("failed", failures.size)
        put("worstAdvance", worstAdvance.toJson())
        put("worstInk", worstInk.toJson())
        put("faces", buildJsonObject {
            deltas.groupBy { it.query.face }.toSortedMap().forEach { (face, of) ->
                put(face.name.lowercase(), face(of))
            }
        })
        put("failures", JsonArray(failures.map { it.toJson() }))
    }

    /** A few lines for a screen. */
    fun summary(): String = listOf(
        (if (pass) "PASS" else "FAIL") + ": ${failures.size} of ${deltas.size} failed",
        "$id, standIn=$standIn",
        "Worst advance: ${number(worstAdvance.advanceEm)} em, ${name(worstAdvance)}",
        "Worst ink: ${number(worstInk.inkPx)} px at 100 px, ${name(worstInk)}",
    ).joinToString("\n\n")

    private fun face(of: List<TextDelta>): JsonObject = buildJsonObject {
        put("queries", of.size)
        put("failed", of.count { !it.passes })
        put("worstAdvanceEm", of.worst { it.advanceEm }.advanceEm)
        put("worstInkPxAt100", of.worst { it.inkPx }.inkPx)
    }

    private fun name(of: TextDelta): String =
        "${of.query.face} ${of.query.sizePx} \"${of.query.text}\""

    private fun number(delta: Double): String = String.format(Locale.ROOT, "%.4f", delta)

    /** A delta that is no number is the worst. */
    private fun List<TextDelta>.worst(by: (TextDelta) -> Double): TextDelta = maxBy(by)
}

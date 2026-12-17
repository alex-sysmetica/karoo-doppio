package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.RecordingMetrics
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
 * an emulator or a device. Names that Android kerns differently from the recording pass, within
 * narrow limits: see [TextDelta.kerned].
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
 *
 * [kerned]: the answer is off as kerning would make it, and in no other way. A label with a full
 * stop right after a Cyrillic letter may be up to [KERNED_NARROWER_EM] narrower or
 * [KERNED_WIDER_EM] wider than recorded, and one with katakana up to [KERNED_NARROWER_EM]
 * narrower. Its ink has to end as much earlier or later as its advance, within [KERNED_RIGHT_PX],
 * and the other three edges have to be as recorded. An advance error in the middle of such a name
 * that stays within these limits passes too.
 *
 * The limits date from the browser recording that KE-123 retired: the browser took the full stop
 * after a Cyrillic letter from another font file and did not kern the pair, and set every katakana
 * letter 1 em wide, where Android kerns both, as the fonts ask for, and the field keeps that. Since
 * KE-123 the recording holds Android's own answers, kerned the same way.
 */
data class TextDelta(
    val query: TextQuery,
    val advanceEm: Double,
    val inkPx: Double,
    val kerned: Boolean,
) {
    val passes: Boolean get() = kerned || near(advanceEm, inkPx)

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

        /** The limits of a [kerned] answer's advance. */
        const val KERNED_NARROWER_EM = 0.2
        const val KERNED_WIDER_EM = 0.02

        /** How far a [kerned] answer's right edge may be from its advance's move: px at 100 px. */
        const val KERNED_RIGHT_PX = 0.1

        private val CYRILLIC_STOP = Regex("[\\u0400-\\u04FF]\\.")
        private val KATAKANA = Regex("[\\u30A0-\\u30FF]")

        fun of(query: TextQuery, answer: TextBox): TextDelta {
            val recorded = query.box
            val advance = answer.advance - recorded.advance
            val right = answer.inkRight - recorded.inkRight
            val others = maxOf(
                abs(answer.inkLeft - recorded.inkLeft),
                abs(answer.ascent - recorded.ascent),
                abs(answer.descent - recorded.descent),
            )
            val advanceEm = abs(advance) / query.sizePx
            val inkPx = 100 * maxOf(abs(right), others) / query.sizePx
            val kerned = !near(advanceEm, inkPx) &&
                advance / query.sizePx in kerning(query) &&
                100 * abs(right - advance) / query.sizePx <= KERNED_RIGHT_PX &&
                100 * others / query.sizePx <= INK_PX
            return TextDelta(query, advanceEm, inkPx, kerned)
        }

        /** By how much the kerning may move the advance of [query], in em. Else by nothing. */
        private fun kerning(query: TextQuery): ClosedFloatingPointRange<Double> = when {
            query.face != Face.LABEL -> 0.0..0.0
            CYRILLIC_STOP in query.text -> -KERNED_NARROWER_EM..KERNED_WIDER_EM
            KATAKANA in query.text -> -KERNED_NARROWER_EM..0.0
            else -> 0.0..0.0
        }

        /** Near enough in both. A delta that is no number is not. */
        private fun near(advanceEm: Double, inkPx: Double): Boolean =
            advanceEm <= ADVANCE_EM && inkPx <= INK_PX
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

    /** How many answers pass only because they are [TextDelta.kerned]. */
    val kerned: Int get() = deltas.count { it.kerned }

    /** Every answer is near enough the recorded one, or [TextDelta.kerned]. */
    val pass: Boolean get() = failures.isEmpty()

    /** The [TextDelta.kerned] answer whose advance is farthest off, or `null` without any. */
    val worstKerned: TextDelta? get() = deltas.filter { it.kerned }.maxByOrNull { it.advanceEm }

    /** The answer whose advance is farthest off. A kerned one only when all are kerned. */
    val worstAdvance: TextDelta get() = deltas.worst { it.advanceEm }

    /** The answer whose ink box is farthest off. A kerned one only when all are kerned. */
    val worstInk: TextDelta get() = deltas.worst { it.inkPx }

    /** The result, the limits, the worst answers, the counts per face, then every failure. */
    fun toJson(): JsonObject = buildJsonObject {
        put("pass", pass)
        put("id", id)
        put("standIn", standIn)
        put("advanceEmLimit", TextDelta.ADVANCE_EM)
        put("inkPxAt100Limit", TextDelta.INK_PX)
        put("kernedNarrowerEmLimit", TextDelta.KERNED_NARROWER_EM)
        put("kernedWiderEmLimit", TextDelta.KERNED_WIDER_EM)
        put("kernedRightPxAt100Limit", TextDelta.KERNED_RIGHT_PX)
        put("queries", deltas.size)
        put("failed", failures.size)
        put("kerned", kerned)
        put("worstAdvance", worstAdvance.toJson())
        put("worstInk", worstInk.toJson())
        worstKerned?.let { put("worstKerned", it.toJson()) }
        put("faces", buildJsonObject {
            deltas.groupBy { it.query.face }.toSortedMap().forEach { (face, of) ->
                put(face.name.lowercase(), face(of))
            }
        })
        put("failures", JsonArray(failures.map { it.toJson() }))
    }

    /** A few lines for a screen. */
    fun summary(): String = listOfNotNull(
        (if (pass) "PASS" else "FAIL") +
            ": ${failures.size} of ${deltas.size} failed, $kerned kerned",
        "$id, standIn=$standIn",
        "Worst advance: ${number(worstAdvance.advanceEm)} em, ${name(worstAdvance)}",
        "Worst ink: ${number(worstInk.inkPx)} px at 100 px, ${name(worstInk)}",
        worstKerned?.let { "Worst kerned: ${number(it.advanceEm)} em, ${name(it)}" },
    ).joinToString("\n\n")

    private fun face(of: List<TextDelta>): JsonObject = buildJsonObject {
        put("queries", of.size)
        put("failed", of.count { !it.passes })
        put("kerned", of.count { it.kerned })
        put("worstAdvanceEm", of.worst { it.advanceEm }.advanceEm)
        put("worstInkPxAt100", of.worst { it.inkPx }.inkPx)
    }

    private fun name(of: TextDelta): String =
        "${of.query.face} ${of.query.sizePx} \"${of.query.text}\""

    private fun number(delta: Double): String = String.format(Locale.ROOT, "%.4f", delta)

    /** A delta that is no number is the worst. The kerned ones count only when all are kerned. */
    private fun List<TextDelta>.worst(by: (TextDelta) -> Double): TextDelta =
        filterNot { it.kerned }.ifEmpty { this }.maxBy(by)
}

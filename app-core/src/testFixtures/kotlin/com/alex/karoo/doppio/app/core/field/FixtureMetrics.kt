package com.alex.karoo.doppio.app.core.field

/**
 * A [FieldMetrics] that replays recorded measurements. A question that was not recorded throws
 * [MetricsMiss]: a test that passes has asked only what the recording asked.
 *
 * Made by [FixtureLoader.metrics]. The numbers of a question are compared as they are, so a size
 * has to be worked out the same way to the last bit.
 *
 * [id] and [standIn] are those of the metrics that answered the recording, as `metrics.json.gz`
 * names them. [tokenHash] is the hash of the tokens the recording was made with, [iconInk] the
 * ink of each drawing of today's set as the code had it then (`FieldFormat.iconInk`, KE-131).
 */
class FixtureMetrics internal constructor(
    override val id: String,
    override val standIn: Boolean,
    val tokenHash: String,
    val iconInk: Map<String, InkBox>,
    private val texts: Map<TextKey, TextBox>,
    private val rows: Map<RowKey, RecordedRows>,
    private val glyphs: Map<GlyphKey, List<RowInk>>,
) : FieldMetrics {
    internal data class TextKey(val face: Face, val sizePx: Double, val text: String)

    internal data class GlyphKey(val face: Face, val sizePx: Int, val ch: Char)

    /** A recorded row probe: its answer, and the bitmap it was painted on. */
    internal class RecordedRows(val span: RowSpan, val baselineRow: Int, val h: Int)

    override fun text(face: Face, sizePx: Double, text: String): TextBox =
        texts[TextKey(face, sizePx, text)] ?: throw MetricsMiss("text($face, $sizePx, \"$text\")")

    /** Looks up [RowProbe.key]. It paints nothing, but the probe's bitmap must be the recorded. */
    override fun rows(probe: RowProbe): RowSpan {
        val found = rows[replayKey(probe.key)] ?: throw MetricsMiss("rows(${probe.key})")
        if (found.baselineRow != probe.baselineRow || found.h != probe.h) {
            throw MetricsMiss(
                "rows(${probe.key}) with baselineRow ${probe.baselineRow} and h ${probe.h}, " +
                    "recorded with ${found.baselineRow} and ${found.h}",
            )
        }
        return found.span
    }

    override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
        glyphs[GlyphKey(face, sizePx, ch)] ?: throw MetricsMiss("glyphRows($face, $sizePx, '$ch')")

    internal companion object {
        /**
         * A label row's face is left out of the comparison: the engine probes labels in
         * [Face.LABEL] only, and the readers take every recorded label row in it.
         */
        fun replayKey(key: RowKey): RowKey = when (key) {
            is RowKey.Value -> key
            is RowKey.Label -> key.copy(face = Face.LABEL)
        }
    }
}

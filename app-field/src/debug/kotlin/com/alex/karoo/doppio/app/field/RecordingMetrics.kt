package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowKey
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.core.field.TextBox
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * DEBUG BUILDS ONLY (src/debug): a [FieldMetrics] that hands every query to [inner] and keeps
 * it with its answer, each query once, in the order asked. [toJson] is the report of a device.
 * A query that throws is not kept. Not thread-safe, like the metrics it wraps.
 */
class RecordingMetrics(private val inner: FieldMetrics) : FieldMetrics {
    private val texts = LinkedHashMap<TextAsked, TextBox>()
    private val spans = LinkedHashMap<RowsAsked, RowSpan>()
    private val glyphs = LinkedHashMap<GlyphAsked, List<RowInk>>()

    override val id: String get() = inner.id

    override val standIn: Boolean get() = inner.standIn

    override fun text(face: Face, sizePx: Double, text: String): TextBox =
        inner.text(face, sizePx, text).also { texts[TextAsked(face, sizePx, text)] = it }

    override fun rows(probe: RowProbe): RowSpan = inner.rows(probe).also {
        spans[RowsAsked(probe.key, probe.w, probe.h, probe.baselineRow)] = it
    }

    override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
        inner.glyphRows(face, sizePx, ch).also { glyphs[GlyphAsked(face, sizePx, ch)] = it }

    /**
     * Everything asked so far: the metrics' `id` and `standIn`, then one list per kind of query,
     * `text`, `rows` and `glyphRows`. Each entry holds the query and its answer in one object, as
     * `metrics.json.gz` writes them, so one reader takes both. A row entry also has its `w`, and a
     * label's its `face`, which the recording leaves out. A value row with an outline has its
     * `stroke`, which no recording has.
     */
    fun toJson(): JsonObject = buildJsonObject {
        put("id", id)
        put("standIn", standIn)
        put("text", JsonArray(texts.map { (asked, box) -> entry(asked, box) }))
        put("rows", JsonArray(spans.map { (asked, span) -> entry(asked, span) }))
        put("glyphRows", JsonArray(glyphs.map { (asked, rows) -> entry(asked, rows) }))
    }

    private fun entry(asked: TextAsked, box: TextBox): JsonObject = buildJsonObject {
        put("face", asked.face.written)
        put("size", asked.sizePx)
        put("text", asked.text)
        put("advance", box.advance)
        put("inkLeft", box.inkLeft)
        put("inkRight", box.inkRight)
        put("ascent", box.ascent)
        put("descent", box.descent)
    }

    private fun entry(asked: RowsAsked, span: RowSpan): JsonObject = buildJsonObject {
        put(asked.key)
        put("first", span.first)
        put("last", span.last)
        put("baselineRow", asked.baselineRow)
        put("w", asked.w)
        put("h", asked.h)
    }

    private fun entry(asked: GlyphAsked, rows: List<RowInk>): JsonObject = buildJsonObject {
        put("face", asked.face.written)
        put("size", asked.sizePx)
        put("ch", asked.ch.toString())
        put("rows", JsonArray(rows.map { entry(it) }))
    }

    private fun entry(row: RowInk): JsonObject = buildJsonObject {
        put("y", row.y)
        put("sum", row.sum)
        put("cx", row.cx)
    }

    private fun JsonObjectBuilder.put(key: RowKey) = when (key) {
        is RowKey.Value -> {
            put("kind", "value")
            put("text", key.text)
            put("size", key.sizePx)
            put("baseFrac", key.baseFrac)
            put("anchor", key.anchor.written)
            put("xFrac", key.xFrac)
            put("grey", key.grey)
            put("flat", key.flat)
            // The mock records the value face only: a second value's narrow face is written.
            if (key.face != Face.VALUE) put("face", key.face.name.lowercase())
            // The mock draws no outline: a bold probe's outline is written.
            if (key.stroke > 0.0) put("stroke", key.stroke) else Unit
        }
        is RowKey.Label -> {
            put("kind", "label")
            put("text", key.text)
            put("face", key.face.written)
            put("size", key.sizePx)
            put("baseFrac", key.baseFrac)
            put("xFrac", key.xFrac)
        }
    }

    /** An enum's name as the recording writes it. */
    private val Enum<*>.written: String get() = name.lowercase()

    private data class TextAsked(val face: Face, val sizePx: Double, val text: String)

    private data class RowsAsked(val key: RowKey, val w: Int, val h: Int, val baselineRow: Int)

    private data class GlyphAsked(val face: Face, val sizePx: Int, val ch: Char)
}

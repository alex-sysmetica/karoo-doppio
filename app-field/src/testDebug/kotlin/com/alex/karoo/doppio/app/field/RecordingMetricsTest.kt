package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.RecordingMetrics
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowKey
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.core.field.TextBox
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

/** The recording wrapper: it answers as the wrapped metrics do, and reports what it was asked. */
class RecordingMetricsTest {

    private object Inner : FieldMetrics {
        val box = TextBox(46.0, -2.0, 44.0, 70.5, 0.0)
        val span = RowSpan(-70, 1)
        val inks = listOf(RowInk(0, 0.0, 0.0), RowInk(1, 2.5, 100.25))

        override val id = "plex-standin/skia"
        override val standIn = true

        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            require(text.isNotEmpty())
            return box
        }

        override fun rows(probe: RowProbe): RowSpan = span

        override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> = inks
    }

    private val metrics = RecordingMetrics(Inner)

    private val value = RowKey.Value("88", 90, 0.5, Anchor.INK_RIGHT, 0.25, true, false)
    private val label = RowKey.Label("SPEED", Face.LABEL, 25.5, 0.0, 0.5)

    @Test
    fun everyAnswerIsTheWrappedOne() {
        assertEquals("plex-standin/skia", metrics.id)
        assertEquals(true, metrics.standIn)
        assertSame(Inner.box, metrics.text(Face.VALUE, 100.0, "/"))
        assertSame(Inner.span, metrics.rows(probe(value)))
        assertSame(Inner.inks, metrics.glyphRows(Face.VALUE, 200, '1'))
    }

    @Test
    fun theReportHoldsEachQueryWithItsAnswer() {
        metrics.text(Face.VALUE, 100.0, "/")
        metrics.rows(probe(value))
        metrics.rows(probe(label))
        metrics.glyphRows(Face.VALUE, 200, '1')
        val expected = """
            {
              "id": "plex-standin/skia",
              "standIn": true,
              "text": [
                {"face": "value", "size": 100.0, "text": "/", "advance": 46.0,
                 "inkLeft": -2.0, "inkRight": 44.0, "ascent": 70.5, "descent": 0.0}
              ],
              "rows": [
                {"kind": "value", "text": "88", "size": 90, "baseFrac": 0.5,
                 "anchor": "ink_right", "xFrac": 0.25, "grey": true, "flat": false,
                 "first": -70, "last": 1, "baselineRow": 94, "w": 480, "h": 140},
                {"kind": "label", "text": "SPEED", "face": "label", "size": 25.5,
                 "baseFrac": 0.0, "xFrac": 0.5,
                 "first": -70, "last": 1, "baselineRow": 94, "w": 480, "h": 140}
              ],
              "glyphRows": [
                {"face": "value", "size": 200, "ch": "1",
                 "rows": [{"y": 0, "sum": 0.0, "cx": 0.0}, {"y": 1, "sum": 2.5, "cx": 100.25}]}
              ]
            }
        """
        assertEquals(Json.parseToJsonElement(expected), metrics.toJson())
    }

    /** The recording's own reader, over a report with the format, token hash and icon ink added. */
    @Test
    fun theReportReadsAsARecording() {
        metrics.text(Face.CHIP, 15.25, "ZONE 4")
        metrics.rows(probe(value))
        metrics.rows(probe(label))
        metrics.glyphRows(Face.VALUE, 200, '1')
        val noInk = JsonObject(emptyMap())
        val report = metrics.toJson() + mapOf(
            "format" to JsonPrimitive(2),
            "tokenHash" to JsonPrimitive(""),
            "iconInk" to noInk,
        )
        val gz = ByteArrayOutputStream()
        GZIPOutputStream(gz).use { it.write(JsonObject(report).toString().toByteArray()) }
        val replayed = FixtureLoader.metrics(gz.toByteArray().inputStream())
        assertEquals(Inner.id, replayed.id)
        assertEquals(Inner.box, replayed.text(Face.CHIP, 15.25, "ZONE 4"))
        assertEquals(Inner.span, replayed.rows(probe(value)))
        assertEquals(Inner.span, replayed.rows(probe(label)))
        assertEquals(Inner.inks, replayed.glyphRows(Face.VALUE, 200, '1'))
    }

    /** A bold probe's outline is written, and read back; a plain one writes none. */
    @Test
    fun aBoldProbeKeepsItsOutline() {
        val bold = value.copy(stroke = 2.7)
        metrics.rows(probe(value))
        metrics.rows(probe(bold))
        val rows = metrics.toJson().getValue("rows").toString()
        assertEquals(1, Regex(""""stroke":""").findAll(rows).count())
        assertEquals(true, """"flat":false,"stroke":2.7,""" in rows)
        val noInk = JsonObject(emptyMap())
        val report = metrics.toJson() + mapOf(
            "format" to JsonPrimitive(2),
            "tokenHash" to JsonPrimitive(""),
            "iconInk" to noInk,
        )
        val gz = ByteArrayOutputStream()
        GZIPOutputStream(gz).use { it.write(JsonObject(report).toString().toByteArray()) }
        val replayed = FixtureLoader.metrics(gz.toByteArray().inputStream())
        assertEquals(Inner.span, replayed.rows(probe(bold)))
        assertEquals(Inner.span, replayed.rows(probe(value)))
    }

    @Test
    fun aQueryAskedTwiceIsReportedOnceInTheOrderFirstAsked() {
        listOf("0", "1", "0").forEach { metrics.text(Face.VALUE, 90.0, it) }
        metrics.text(Face.LABEL, 90.0, "0")
        val asked = metrics.toJson().getValue("text").toString()
        assertEquals(
            listOf("value 0", "value 1", "label 0"),
            Regex(""""face":"(\w+)","size":90.0,"text":"(\w)"""").findAll(asked)
                .map { "${it.groupValues[1]} ${it.groupValues[2]}" }.toList(),
        )
    }

    @Test
    fun aQueryThatThrowsIsNotReported() {
        assertThrows(IllegalArgumentException::class.java) { metrics.text(Face.VALUE, 90.0, "") }
        assertEquals("[]", metrics.toJson().getValue("text").toString())
    }

    private fun probe(key: RowKey) = RowProbe(emptyList(), w = 480, h = 140, baselineRow = 94, key)
}

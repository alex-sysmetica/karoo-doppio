package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.ui.TextStyle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What `TextFitAudit` lists, on a made-up text table and made-up screen lines. */
class TextFitTest {
    private val table = Json.parseToJsonElement(
        """{"widths":{"BODY":{"Speed":60.5,"Power":61.0},"SMALL":{"km":20.0},"GONE":{"x":9.0}}}""",
    ) as JsonObject

    private fun measure(style: TextStyle, text: String): Double = when {
        style == TextStyle.BODY && text == "Power" -> 62.25
        style == TextStyle.BODY && text == "Speed" -> 60.5
        else -> 20.0
    }

    @Test
    fun aWidthTheDeviceMeasuresOtherwiseIsADifference() {
        val found = TextFit.differences(table, ::measure)
        assertEquals(
            listOf("BODY Power 61.0 62.25", "GONE x 9.0 NaN"),
            found.map { "${it.style} ${it.text} ${it.recorded} ${it.device}" },
        )
        assertEquals(4, TextFit.count(table))
    }

    @Test
    fun equalWidthsAreNoDifference() {
        val same = TextFit.differences(table) { style, text ->
            if (style == TextStyle.BODY && text == "Power") 61.0 else measure(style, text)
        }
        assertEquals(listOf("GONE"), same.map { it.style })
    }

    private val power = TextFit.Difference("BODY", "Power to", 61.0, 62.25)

    private fun named(found: JsonArray) = found.map {
        val o = it.jsonObject
        "${o["line"]!!.jsonPrimitive.content} ${o["id"]!!.jsonPrimitive.content}"
    }

    /**
     * By the element's own lines, joined again, so a width measured for a line and the next
     * word names the element; a plain text of another style does not count, nor a spoken label.
     */
    @Test
    fun theElementsWhoseLinesHoldTheTextAreNamed() {
        val rows = sequenceOf(
            """{"id":"style__fresh","elements":[""" +
                """{"id":"t1","type":"p","text":["Max Power","to you"]},""" +
                """{"id":"t2","type":"p.small","text":["Power to"]},""" +
                """{"id":"t3","type":"p","text":["Speed"],"spoken":{"label":"Power to"}}]}""",
            "",
            """{"id":"home__fresh","elements":[{"id":"r1","type":"row",""" +
                """"parts":{"title":["Power to"],"sub":["x"]}}]}""",
        )
        val found = TextFit.elementsWith(rows, power, 5)
        assertEquals(listOf("style__fresh t1", "home__fresh r1"), named(found))
        assertEquals(1, TextFit.elementsWith(rows, power, 1).size)
    }

    @Test
    fun aLineGivesBothWidthsAndTheirDelta() {
        val line = TextFit.line(power, TextFit.elementsWith(emptySequence(), power, 1))
        assertEquals("61.0", line["recorded"]!!.jsonPrimitive.content)
        assertEquals("62.25", line["device"]!!.jsonPrimitive.content)
        assertEquals("1.25", line["delta"]!!.jsonPrimitive.content)
        assertTrue(line.containsKey("elements"))
    }

    /** A style the app no longer has: no width on the device, written as `null`, valid JSON. */
    @Test
    fun aGoneStyleWritesNull() {
        val gone = TextFit.Difference("GONE", "x", 9.0, Double.NaN)
        val line = TextFit.line(gone, JsonArray(emptyList()))
        assertEquals(JsonNull, line["device"])
        assertEquals(JsonNull, line["delta"])
        Json.parseToJsonElement(line.toString())
    }
}

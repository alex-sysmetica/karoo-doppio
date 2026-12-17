package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.ui.TextStyle
import kotlinx.serialization.json.Json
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

    @Test
    fun theElementsWhoseWordsHoldTheTextAreNamed() {
        val rows = sequenceOf(
            """{"id":"style__fresh","elements":[{"id":"t1","text":["Max Power"]},""" +
                """{"id":"t2","text":["Speed"]}]}""",
            "",
            """{"id":"home__fresh","elements":[{"id":"r1","parts":{"title":"Power"}}]}""",
        )
        val found = TextFit.elementsWith(rows, "Power", max = 5)
        assertEquals(
            listOf("style__fresh t1", "home__fresh r1"),
            found.map {
                val o = it.jsonObject
                "${o["line"]!!.jsonPrimitive.content} ${o["id"]!!.jsonPrimitive.content}"
            },
        )
        assertEquals(1, TextFit.elementsWith(rows, "Power", max = 1).size)
    }

    @Test
    fun aLineGivesBothWidthsAndTheirDelta() {
        val line = TextFit.line(
            TextFit.Difference("BODY", "Power", 61.0, 62.25),
            TextFit.elementsWith(emptySequence(), "Power", 1),
        )
        assertEquals("1.25", line["delta"]!!.jsonPrimitive.content)
        assertTrue(line.containsKey("elements"))
    }
}

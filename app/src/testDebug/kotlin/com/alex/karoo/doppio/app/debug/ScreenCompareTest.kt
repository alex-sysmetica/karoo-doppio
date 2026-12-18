package com.alex.karoo.doppio.app.debug

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The per-screen check's comparison and the walk replay's, on made-up lines and dumps: the
 * rounding of a rect, the reading of a dump, the words `ViewDump` writes per kind, the kinds of
 * a difference, the debug build's Settings row, the frames of a walk.
 */
class ScreenCompareTest {

    @Test
    fun eachEdgeIsRoundedByItselfHalfUp() {
        assertEquals(listOf(254, 216, 202, 95), ScreenCompare.rectPx(254.0, 215.5, 202.0, 95.0))
        assertEquals(listOf(17, 553, 106, 66), ScreenCompare.rectPx(17.0, 553.0, 105.5, 66.0))
        // The next option starts where the first ends: the two still touch on whole px.
        assertEquals(listOf(123, 553, 105, 66), ScreenCompare.rectPx(122.5, 553.0, 105.5, 66.0))
        // Ties go up, also below 0, as Math.round does.
        assertEquals(listOf(0, 10, 1, 1), ScreenCompare.rectPx(-0.5, 10.4, 1.0, 0.2))
    }

    @Test
    fun aDumpIsReadLineByLine() {
        val dump = ScreenCompare.parseDump(
            """
            {"screen":"settings","slot":null,"role":null,"focus":"r1","ring":false,"scroll":0}
            {"screen":"settings","scroll":40,"views":2,"ring":{"id":"r1","part":0,"look":"ON"}}
            {"id":"bar","type":"TitleBar","fixed":true,"rect":[0,0,480,56],"text":"ONE"}
            {"in":"bar","view":"TextView","at":[0,0,10,10]}
            {"id":"r1","type":"Row","fixed":false,"rect":[0,76,480,103],"text":"Title\nhttp:\/\/a"}
            """.trimIndent(),
        )
        assertEquals("settings", (dump.line!!["screen"] as JsonPrimitive).content)
        assertEquals(40, dump.scroll)
        assertEquals(
            listOf(
                ViewLine("bar", listOf(0, 0, 480, 56), "ONE"),
                ViewLine("r1", listOf(0, 76, 480, 103), "Title\nhttp://a"),
            ),
            dump.views,
        )
    }

    @Test
    fun aDumpWithoutAFrameHasNoLine() {
        assertNull(ScreenCompare.parseDump("null\n").line)
        assertNull(ScreenCompare.parseDump("").line)
        assertEquals(emptyList<ViewLine>(), ScreenCompare.parseDump("null").views)
    }

    @Test
    fun aDumpShowsARouteByScreenSlotAndRole() {
        val line = json("""{"screen":"pickValue","slot":1,"role":"main","focus":null}""")
        assertTrue(ScreenCompare.shows(line, route("pickValue", 1, "MAIN")))
        assertFalse(ScreenCompare.shows(line, route("pickValue", 1, "second")))
        assertFalse(ScreenCompare.shows(line, route("pickValue", 2, "main")))
        assertFalse(ScreenCompare.shows(null, route("pickValue", 1, "main")))
        val home = json("""{"screen":"home","slot":null,"role":null}""")
        assertTrue(ScreenCompare.shows(home, route("home", null, null)))
    }

    @Test
    fun theWordsAreThoseViewDumpWritesForEachKind() {
        fun words(e: String, vararg after: String) =
            ScreenCompare.expectedText(json(e), after.map(::json))?.text
        assertEquals("a\nb", words("""{"type":"p.small","text":["a","b"]}"""))
        assertEquals("SETTINGS", words("""{"type":"bar","text":["SETTINGS"]}"""))
        // A row: title, second line, then the toggle word and the count.
        assertEquals(
            "Show in\nCards\nOn\n3",
            words(
                """{"type":"switch.srow","text":["x"],"parts":{"title":["Show in"],""" +
                    """"sub":["Cards"],"toggleWord":"On","count":3}}""",
            ),
        )
        // A card: the title first, then the version and the badge, unlike the fixture's text.
        assertEquals(
            "Title\n1.0\nNEW\na\nb\nMore",
            words(
                """{"type":"news","text":["1.0","Title","NEW","a","b","More"],"parts":""" +
                    """{"title":["Title"],"lines":[["a"],["b"]],"version":"1.0","badge":"NEW",""" +
                    """"more":"More"}}""",
            ),
        )
        // A segmented control: the words of its options, which follow it in the line.
        assertEquals(
            "Off\nOn",
            words(
                """{"id":"bold","type":"seg","text":[]}""",
                """{"id":"bold-0","type":"segopt","text":["Off"]}""",
                """{"id":"bold-1","type":"segopt","text":["On"]}""",
                """{"id":"next","type":"p","text":["After"]}""",
            ),
        )
        assertEquals("Next", words("""{"type":"pillok","text":["Next"]}"""))
    }

    @Test
    fun aPillWithoutItsWordAndTheAppsOwnElementsHaveNoWordsToCompare() {
        val pill = ScreenCompare.expectedText(json("""{"type":"pillb","text":[]}"""), emptyList())
        assertEquals(ScreenCompare.Expected(null), pill)
        listOf("card", "preset.oc", "cells", "bp", "chip", "illus.r", "dots", "zones").forEach {
            val e = json("""{"type":"$it","text":["a"]}""")
            assertNull(it, ScreenCompare.expectedText(e, emptyList()))
        }
    }

    @Test
    fun equalRectsAndWordsPassAndTheOptionsAreCountedNotCompared() {
        val line = line(
            "setupSize",
            el("bar", "bar", 0.0, 0.0, 480.0, 56.0, fixed = true, text = listOf("SIZE")),
            el("bold", "seg", 12.0, 548.0, 456.0, 76.0),
            el("bold-0", "segopt", 17.0, 553.0, 105.5, 66.0, text = listOf("Off")),
            el("bold-1", "segopt", 122.5, 553.0, 105.5, 66.0, text = listOf("On")),
            el("ca", "callout", 254.0, 215.5, 202.0, 95.0, text = listOf("Base", "line")),
        )
        val seen = seen(
            ViewLine("bar", listOf(0, 0, 480, 56), "SIZE"),
            ViewLine("bold", listOf(12, 548, 456, 76), "Off\nOn"),
            ViewLine("ca", listOf(254, 216, 202, 95), "Base\nline"),
            ViewLine("host.pill", listOf(380, 683, 100, 100), null),
        )
        val compared = ScreenCompare.compare(line, seen)
        assertEquals(emptyList<Diff>(), compared.diffs)
        assertEquals(2, compared.notCompared)
        assertEquals(LineResult.PASS, compared.result)
    }

    @Test
    fun eachDifferenceHasItsKind() {
        val line = line(
            "intro1",
            el("t", "h2", 24.0, 80.0, 432.0, 46.0, text = listOf("Hello")),
            el("p", "p", 24.0, 140.0, 432.0, 66.0, text = listOf("One", "two")),
            el("gone", "p.small", 24.0, 300.0, 432.0, 32.0, text = listOf("x")),
        )
        val seen = seen(
            ViewLine("t", listOf(24, 81, 432, 46), "Hello"),
            ViewLine("p", listOf(24, 140, 432, 66), "One two"),
            ViewLine("new", listOf(0, 0, 10, 10), null),
        )
        val compared = ScreenCompare.compare(line, seen)
        assertEquals(
            listOf(
                Diff("t", DiffKind.RECT, ints(24, 80, 432, 46), ints(24, 81, 432, 46)),
                Diff("p", DiffKind.TEXT, JsonPrimitive("One\ntwo"), JsonPrimitive("One two")),
                Diff("gone", DiffKind.MISSING, ints(24, 300, 432, 32), JsonNull),
                Diff("new", DiffKind.EXTRA, JsonNull, ints(0, 0, 10, 10)),
            ),
            compared.diffs,
        )
        assertEquals(LineResult.FAIL, compared.result)
        assertEquals(listOf("gone"), ScreenCompare.unseen(line, seen))
    }

    @Test
    fun theDebugRowExplainsTheShiftBelowShowIntroduction() {
        val compared = ScreenCompare.compare(settings(), settingsSeen(footShift = 103))
        assertEquals(LineResult.DEBUG_ROW, compared.result)
        assertEquals(
            listOf("hAbout" to DiffKind.DEBUG_ROW, "foot" to DiffKind.DEBUG_ROW,
                "rDebug" to DiffKind.DEBUG_ROW),
            compared.diffs.map { it.id to it.kind },
        )
    }

    @Test
    fun aShiftOtherThanTheRowsHeightIsAFailure() {
        val compared = ScreenCompare.compare(settings(), settingsSeen(footShift = 104))
        assertEquals(LineResult.FAIL, compared.result)
        assertEquals(
            listOf("hAbout" to DiffKind.RECT, "foot" to DiffKind.RECT, "rDebug" to DiffKind.EXTRA),
            compared.diffs.map { it.id to it.kind },
        )
    }

    @Test
    fun theDebugRowExcusesNothingElse() {
        val seen = settingsSeen(footShift = 103).toMutableMap()
        seen["rLang"] = ViewLine("rLang", listOf(0, 76, 480, 103), "Language\nPolski")
        val compared = ScreenCompare.compare(settings(), seen)
        assertEquals(LineResult.FAIL, compared.result)
        assertEquals(
            listOf("rLang" to DiffKind.TEXT, "hAbout" to DiffKind.DEBUG_ROW,
                "foot" to DiffKind.DEBUG_ROW, "rDebug" to DiffKind.DEBUG_ROW),
            compared.diffs.map { it.id to it.kind },
        )
    }

    @Test
    fun onlySettingsHasTheDebugRow() {
        val line = JsonObject(settings() + ("screen" to JsonPrimitive("style")))
        val compared = ScreenCompare.compare(line, settingsSeen(footShift = 103))
        assertEquals(LineResult.FAIL, compared.result)
        assertTrue(compared.diffs.none { it.kind == DiffKind.DEBUG_ROW })
    }

    @Test
    fun aWalkFrameIsComparedAsJson() {
        val frame = json("""{"screen":"intro1","focus":"next","ring":false,"said":null}""")
        val same = json("""{"ring":false,"said":null,"focus":"next","screen":"intro1"}""")
        val other = json("""{"screen":"intro1","focus":"skip","ring":false,"said":null}""")
        assertTrue(ScreenCompare.sameFrame(frame, same))
        assertFalse(ScreenCompare.sameFrame(frame, other))
        assertFalse(ScreenCompare.sameFrame(frame, null))
        // A step that leaves the app: no activity may show.
        assertTrue(ScreenCompare.sameFrame(JsonNull, null))
        assertFalse(ScreenCompare.sameFrame(JsonNull, frame))
    }

    @Test
    fun theWalksAreReadAfterTheHead() {
        val walks = ScreenCompare.walks(
            sequenceOf(
                """{"format":2}""",
                """{"walk":"back","lang":"en","keys":true,"start":{"state":"fresh",""" +
                    """"route":{"screen":"lang","slot":null,"role":null}},"steps":[""" +
                    """{"event":{"type":"Press","key":"down"},"frame":{"screen":"lang"},""" +
                    """"line":"lang__fresh"},""" +
                    """{"event":{"type":"Press","key":"back"},"frame":null,"line":null}]}""",
                """{"walk":"pill","lang":"de","keys":false,"start":{"state":"filled",""" +
                    """"route":{"screen":"home","slot":null,"role":null}},"steps":[""" +
                    """{"event":{"type":"TapPill"},"frame":{"screen":"fields"}}]}""",
                "",
            ),
        )
        assertEquals(listOf("back", "pill"), walks.map { it.id })
        val back = walks.first()
        assertTrue(back.keys)
        assertEquals("en", back.lang)
        assertEquals("fresh", back.state)
        assertEquals(route("lang", null, null), back.route)
        assertEquals(listOf(WalkKey.DOWN, WalkKey.BACK), back.steps.map { it.key })
        assertEquals(json("""{"screen":"lang"}"""), back.steps[0].frame)
        assertEquals(JsonNull, back.steps[1].frame)
        assertFalse(walks[1].keys)
        assertNull(walks[1].steps.single().key)
    }

    @Test
    fun theReportLinesHaveTheirShape() {
        val counts = mapOf(LineResult.PASS to 3, LineResult.DEBUG_ROW to 1)
        assertEquals(
            json(
                """{"lang":"de","device":"d","lines":5,"pass":3,"fail":0,"debugRow":1,""" +
                    """"notCompared":7}""",
            ),
            ScreenCompare.checkHead("de", "d", 5, counts, 7),
        )
        val compared = Compared(listOf(Diff("t", DiffKind.TEXT, JsonPrimitive("a"), JsonNull)), 0)
        assertEquals(
            json(
                """{"line":"intro1__fresh","result":"fail","diffs":[{"id":"t","kind":"text",""" +
                    """"fixture":"a","device":null}]}""",
            ),
            ScreenCompare.checkLine("intro1__fresh", compared),
        )
    }

    // A Settings page: Show introduction ends at 312; below it, About and the foot.
    private fun settings(): JsonObject = line(
        "settings",
        el("bar", "bar", 0.0, 0.0, 480.0, 56.0, fixed = true, text = listOf("SETTINGS")),
        el("rLang", "row", 0.0, 76.0, 480.0, 103.0, parts = """{"title":["Language"],""" +
            """"sub":["English"],"toggleWord":null,"count":null}"""),
        el("rIntro", "row", 0.0, 179.0, 480.0, 133.0, parts = """{"title":["Intro"],""" +
            """"sub":["Again"],"toggleWord":null,"count":null}"""),
        el("hAbout", "sect", 0.0, 312.0, 480.0, 64.0, parts = """{"title":["ABOUT"],""" +
            """"sub":[],"toggleWord":null,"count":null}"""),
        el("foot", "p.small", 24.0, 394.0, 432.0, 96.0, text = listOf("Doppio")),
        el("back", "pillb", 0.0, 683.0, 100.0, 100.0, fixed = true),
    )

    /** The views of [settings] in a debug build: its row of 103 px under Show introduction. */
    private fun settingsSeen(footShift: Int): Map<String, ViewLine> = seen(
        ViewLine("bar", listOf(0, 0, 480, 56), "SETTINGS"),
        ViewLine("rLang", listOf(0, 76, 480, 103), "Language\nEnglish"),
        ViewLine("rIntro", listOf(0, 179, 480, 133), "Intro\nAgain"),
        ViewLine("rDebug", listOf(0, 312, 480, 103), "Debug\nTools"),
        ViewLine("hAbout", listOf(0, 415, 480, 64), "ABOUT"),
        ViewLine("foot", listOf(24, 394 + footShift, 432, 96), "Doppio"),
        ViewLine("back", listOf(0, 683, 100, 100), null),
    )

    private fun seen(vararg views: ViewLine): Map<String, ViewLine> =
        views.associateByTo(LinkedHashMap()) { it.id }

    private fun line(screen: String, vararg elements: String): JsonObject =
        json("""{"id":"${screen}__x","screen":"$screen","elements":[${elements.joinToString()}]}""")

    private fun el(
        id: String,
        type: String,
        x: Double,
        y: Double,
        w: Double,
        h: Double,
        fixed: Boolean = false,
        text: List<String> = emptyList(),
        parts: String? = null,
    ): String {
        val words = JsonArray(text.map(::JsonPrimitive))
        val more = parts?.let { ""","parts":$it""" }.orEmpty()
        return """{"id":"$id","type":"$type","x":$x,"y":$y,"w":$w,"h":$h,"fixed":$fixed,""" +
            """"text":$words$more}"""
    }

    private fun route(screen: String, slot: Int?, role: String?): JsonObject = json(
        """{"screen":"$screen","slot":$slot,"role":${role?.let { "\"$it\"" }}}""",
    )

    private fun ints(vararg n: Int) = ScreenCompare.ints(n.toList())

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject
}

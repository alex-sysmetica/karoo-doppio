package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.IconId
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The readers of the fixture files, on small files made here: every test of the engine rests on
 * them. What they read from the real files is checked by the parity tests.
 */
class FixtureReadersTest {
    private fun gz(text: String): InputStream {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).bufferedWriter().use { it.write(text) }
        return ByteArrayInputStream(bytes.toByteArray())
    }

    // metrics.json.gz

    private val metricsFile = """
        {"format": 2, "id": "plex-standin/skia", "standIn": true,
         "tokenHash": "ab12", "iconInk": {"speed": {"top": 7.33, "bottom": 30.67},
           "bolt": {"top": -2, "bottom": 39}},
         "glyphRows": [{"face": "value", "size": 200, "ch": "/", "rows": [
           {"y": 0, "sum": 0, "cx": 0}, {"y": 1, "sum": 1.5, "cx": 99.25}]}],
         "rows": [
           {"kind": "value", "text": "8", "size": 44, "baseFrac": 0, "anchor": "ink_left",
            "xFrac": 0.25, "grey": true, "flat": false, "first": -31, "last": 0,
            "baselineRow": 48, "h": 70},
           {"kind": "label", "text": "HR", "size": 29, "baseFrac": 0.24200057983398438,
            "xFrac": 0.5, "first": null, "last": null, "baselineRow": 33, "h": 49}],
         "text": [{"face": "label", "size": 35.816618911174785, "text": "g", "advance": 18.5,
           "inkLeft": -0.5, "inkRight": 17, "ascent": 19, "descent": 8.25}]}
    """

    private val metrics = FixtureLoader.metrics(gz(metricsFile))

    private val valueKey = RowKey.Value(
        "8", 44, 0.0, Anchor.INK_LEFT, xFrac = 0.25, grey = true, flat = false,
    )

    private fun probe(key: RowKey, baselineRow: Int, h: Int) =
        RowProbe(emptyList(), 480, h, baselineRow, key)

    @Test
    fun theRecordedAnswersComeBack() {
        assertEquals("ab12", metrics.tokenHash)
        assertEquals("plex-standin/skia", metrics.id)
        assertTrue(metrics.standIn)
        assertEquals(
            mapOf("speed" to InkBox(7.33, 30.67), "bolt" to InkBox(-2.0, 39.0)),
            metrics.iconInk,
        )
        assertEquals(
            TextBox(18.5, -0.5, 17.0, 19.0, 8.25),
            metrics.text(Face.LABEL, 25 / 0.698, "g"),
        )
        assertEquals(RowSpan(-31, 0), metrics.rows(probe(valueKey, 48, 70)))
        assertEquals(
            listOf(RowInk(0, 0.0, 0.0), RowInk(1, 1.5, 99.25)),
            metrics.glyphRows(Face.VALUE, 200, '/'),
        )
        val query = FixtureLoader.textQueries(gz(metricsFile)).single()
        assertEquals(metrics.text(query.face, query.sizePx, query.text), query.box)
    }

    /** The metrics' id and stand-in flag are the file's, and a file without either fails. */
    @Test
    fun theIdAndTheStandInComeFromTheFile() {
        val id = "\"id\": \"plex-standin/skia\", "
        val standIn = "\"standIn\": true,"
        val native = FixtureLoader.metrics(
            gz(metricsFile.replace(id, "\"id\": \"relative/skia\", ")
                .replace(standIn, "\"standIn\": false,")),
        )
        assertEquals("relative/skia", native.id)
        assertFalse(native.standIn)
        for (key in listOf(id, standIn)) {
            assertThrows(key, NoSuchElementException::class.java) {
                FixtureLoader.metrics(gz(metricsFile.replace(key, "")))
            }
        }
    }

    /** Nothing is ever answered with a guess, however near the question is. */
    @Test
    fun aQuestionThatWasNotRecordedThrows() {
        val asked = listOf<() -> Any>(
            { metrics.text(Face.CHIP, 25 / 0.698, "g") },
            { metrics.text(Face.LABEL, 35.8166, "g") },
            { metrics.text(Face.LABEL, 25 / 0.698, "gg") },
            { metrics.rows(probe(valueKey.copy(xFrac = 0.26), 48, 70)) },
            { metrics.rows(probe(valueKey.copy(grey = false), 48, 70)) },
            { metrics.rows(probe(valueKey, 47, 70)) },
            { metrics.rows(probe(valueKey, 48, 71)) },
            { metrics.glyphRows(Face.VALUE, 200, '1') },
        )
        for (ask in asked) assertThrows(MetricsMiss::class.java) { ask() }
        val miss = assertThrows(MetricsMiss::class.java) { metrics.text(Face.VALUE, 88.0, "0") }
        assertEquals("text(VALUE, 88.0, \"0\")", miss.query)
        assertEquals("not in metrics.json.gz: ${miss.query}", miss.message)
    }

    /**
     * A row recorded without an outline: a bold probe is never answered with its plain rows. A
     * key with an outline of 0.0 is the plain one.
     */
    @Test
    fun aStrokedRowIsNeverTheRecordedOne() {
        for (stroke in listOf(0.44, 0.88, 2.7)) {
            assertThrows(MetricsMiss::class.java) {
                metrics.rows(probe(valueKey.copy(stroke = stroke), 48, 70))
            }
        }
        assertEquals(RowSpan(-31, 0), metrics.rows(probe(valueKey.copy(stroke = 0.0), 48, 70)))
    }

    /** A row written with an outline reads back with it, and only with it. */
    @Test
    fun aRowWithAStrokeReadsWithIt() {
        val file = """
            {"format": 2, "id": "plex-standin/skia", "standIn": true, "tokenHash": "",
             "iconInk": {},
             "glyphRows": [], "text": [], "rows": [
              {"kind": "value", "text": "8", "size": 44, "baseFrac": 0, "anchor": "ink_left",
               "xFrac": 0.25, "grey": true, "flat": false, "stroke": 0.88, "first": -32,
               "last": 1, "baselineRow": 48, "h": 70}]}
        """
        val stroked = FixtureLoader.metrics(gz(file))
        assertEquals(RowSpan(-32, 1), stroked.rows(probe(valueKey.copy(stroke = 0.88), 48, 70)))
        assertThrows(MetricsMiss::class.java) { stroked.rows(probe(valueKey, 48, 70)) }
    }

    /** A probe without ink spans the first row of its bitmap. The face is no part of the key. */
    @Test
    fun aRecordedRowWithoutInkAndWithoutAFace() {
        for (face in listOf(Face.LABEL, Face.CHIP)) {
            val key = RowKey.Label("HR", face, 29.0, 0.24200057983398438, 0.5)
            assertEquals(RowSpan(-33, -33), metrics.rows(probe(key, 33, 49)))
        }
    }

    // The line files.

    private val head = """{"format":2,"device":"test"}"""

    private fun style(lapAvgBar: String = ""","lapAvgBar":true""") =
        """{"layout":"header","iconOrder":"secondary_first","secondarySize":-2,
            "line":"above","longNames":"wrap","mainSize":"same","zoneBar":true,
            "zoneNumber":false,"averageBar":false,"over1000":true,
            "barOneColour":false,"zoneMain":true,"secondIcon":false,"zonesAlike":true,
            "averageTitle":"bar_above","averageAsName":true,
            "dataIcons":true$lapAvgBar,"secondaryFit":"compact_slash",
            "secondaryFont":"narrow","mainBold":3,"secondBold":1}"""
            .replace("\n", "")

    private val env = """{"cardsOff":true,"align":"left","extra":{"type":"WindDial","deg":200}}"""

    private val zone =
        """{"type":"Zone","n":3,"of":5,"kind":"hr","word":"ZONE","icon":null,"live":true}"""

    private val field = """{"type":"Values","name":{"full":"HR","shorts":["H"]},
        "icons":["hr_heart"],"main":{"type":"Words","text":"Searching...","yields":true},
        "second":{"type":"Held","last":$zone},"nameProbe":{"main":"142","second":null}}"""
        .replace("\n", "")

    private fun fit(tags: String = "", style: String = style(), id: String = "a") =
        """{"id":"$id","cell":"238x126L","style":$style,"field":$field,"env":$env$tags,
            "out":{"m":0,"s":38,"secText":null,"step":4,"stepDown":2,"baseline":120,
            "secondBaseline":null,"labelTop":41.5,"iconY":6.75,"name":"HR","nameSize":28.5,
            "same":61}}""".replace("\n", "")

    private val same = """{"id":"b","cell":"238x126","style":${style()},"env":$env,
        "probes":{"pairs":"SAME_PAIRS","icons":null},"same":true,"out":{"main":70}}"""
        .replace("\n", "")

    private fun lines(vararg lines: String) =
        gz((listOf(head) + lines).joinToString("\n") + "\n")

    /**
     * No value of the style or the surroundings is the one a constant would have, but the one way
     * to fit a second value.
     */
    @Test
    fun aFitHasItsCaseItsNumbersAndItsTags() {
        val case = FixtureLoader.fits(lines(fit())).single() as FitCase
        assertEquals("a", case.id)
        assertEquals("238x126L", case.case.cellKey)
        assertEquals(
            FieldStyle(
                Layout.HEADER, IconOrder.SECONDARY_FIRST, -2, Line.ABOVE,
                LongNames.WRAP, MainSize.SAME, zoneBar = true, dataIcons = true,
                lapAvgBar = true, secondaryFit = SecondaryFit.COMPACT_SLASH,
                secondaryFont = SecondaryFont.NARROW, secondaryRules = SecondaryRules.CURRENT,
                mainBold = 3, secondBold = 1, zoneNumber = false, averageBar = false,
                over1000 = true, barOneColour = false, zoneMain = true, secondIcon = false,
                zonesAlike = true, averageTitle = AverageTitle.BAR_ABOVE,
                averageAsName = true,
            ),
            case.case.style,
        )
        assertEquals(FieldEnv(true, Align.LEFT, FieldExtra.WindDial(200.0)), case.case.env)
        assertEquals(
            FieldContent.Values(
                FieldName("HR", listOf("H")),
                listOf(IconId("hr_heart")),
                MainText.Words("Searching...", yields = true),
                Second.Held(Second.Zone(3, 5, ZoneKind.HR, "ZONE", null, live = true)),
                NameProbe("142", null),
            ),
            case.case.content,
        )
        assertEquals(
            FitOut(0, 38, null, 4, 2, 120.0, null, 41.5, 6.75, "HR", 28.5, 61),
            case.out,
        )
        assertNull(case.stab)
        assertTrue(case.isPlan)
    }

    @Test
    fun theTagsSayWhoseLineItIs() {
        val read = FixtureLoader.fits(
            lines(
                fit(""","stab":"x""""), fit(""","held":"y""""), fit(""","safe":true"""), same,
            ),
        ).toList()
        val (stab, held, safe) = read.take(3).map { it as FitCase }
        assertEquals("x", stab.stab)
        assertTrue(stab.isPlan)
        assertEquals("y", held.held)
        assertFalse(held.isPlan)
        assertTrue(safe.safe)
        assertFalse(safe.isPlan)
        val size = read[3] as SameCase
        assertEquals(70, size.main)
        assertEquals("""{"pairs":"SAME_PAIRS","icons":null}""", size.probes)
    }

    /** The setting of Style › Icons has no default anywhere. */
    @Test
    fun aMissingKeyFails() {
        assertThrows(NoSuchElementException::class.java) {
            FixtureLoader.fits(lines(fit(style = style(lapAvgBar = "")))).toList()
        }
    }

    /** A recording of another format says so, the retired one (no format) as format 1. */
    @Test
    fun aFileOfAnotherFormatFails() {
        val old = """{"sources": [{"name": "a.json", "sha256": "00"}]}"""
        val stale = gz(listOf(old, fit()).joinToString("\n") + "\n")
        val error = assertThrows(IllegalStateException::class.java) {
            FixtureLoader.fits(stale).toList()
        }
        assertTrue(error.message, error.message!!.startsWith("field fixtures of format 1;"))
        val oldMetrics = assertThrows(IllegalStateException::class.java) {
            FixtureLoader.metrics(gz(metricsFile.replace("\"format\": 2, ", "")))
        }
        assertTrue(oldMetrics.message!!.startsWith("field fixtures of format 1;"))
    }

    /** A Secondary size is a step of the rider's −3 … 3. */
    @Test
    fun aSizeOutOfTheStepsFails() {
        val style = style().replace("\"secondarySize\":-2", "\"secondarySize\":5")
        assertThrows(IllegalArgumentException::class.java) {
            FixtureLoader.fits(lines(fit(style = style))).toList()
        }
    }

    private val palette = """{"colour":"forest","highlight":"secondary","zoneColours":"karoo",
        "zoneTint":"follow_highlight","mainTone":"default",
        "lastZones":false}""".replace("\n", "")

    private fun plan(id: String, cell: String, field: String) =
        """{"id":"$id","cell":$cell,"style":${style()},"field":$field,"env":$env,
            "palette":$palette,"w":238,"h":126,"headerBandPx":66,"ops":[{"op":"Icon",
            "id":"hr_heart","x":8,"y":1.5,"box":29,"role":"MainIcon",
            "hex":{"light":"#129A5E","dark":"#32E09A"}}]}""".replace("\n", "")

    private val chip = """{"type":"ZoneChip","zone":$zone,"sizePx":25}"""

    @Test
    fun aPlanIsReadOncePerTheme() {
        val (light, dark) = FixtureLoader.plans(lines(plan("p", "\"238x126\"", field))).toList()
        assertEquals(listOf("#129A5E"), light.hex)
        assertEquals(listOf("#32E09A"), dark.hex)
        assertEquals(
            PaletteSpec(
                Theme.DARK, ColourId("forest"), Highlight.SECONDARY, ZoneColours.KAROO,
                ZoneTint.FOLLOW_HIGHLIGHT, MainTone.DEFAULT, lastZones = false,
            ),
            dark.case.palette,
        )
        val icon = DrawOp.Icon(IconId("hr_heart"), 8.0, 1.5, 29.0, ColourRole.MainIcon)
        assertEquals(listOf(icon), dark.ops)
        assertEquals(66, light.headerBandPx)
        assertNull(light.chip)
    }

    @Test
    fun aLoneChipIsAPlanWithoutACell() {
        val plan = FixtureLoader.plans(lines(plan("c", "null", chip))).first()
        val drawn = Second.Zone(3, 5, ZoneKind.HR, "ZONE", null, live = true)
        assertEquals(ChipCase(drawn, 25), plan.chip)
        assertEquals("", plan.case.cellKey)
    }

    @Test
    fun theCasesAreTheLinesWithAField() {
        val plans = lines(plan("p", "\"238x126\"", field), plan("c", "null", chip))
        assertEquals(listOf("p"), FixtureLoader.cases(plans).map { it.id }.toList())
        val fits = lines(fit(), same, fit(id = "z"))
        assertEquals(listOf("a", "z"), FixtureLoader.cases(fits).map { it.id }.toList())
    }

    @Test
    fun aNameHasItsOptionsAndItsLines() {
        val line = """{"id":"n","lang":"ja","name":"x","full":"AB","shorts":["A"],
            "cell":"238x126","labelSize":29,"icons":2,"longNames":"best_fit","layout":"baseline",
            "topLine":false,"noOverflow":true,"room":157,"left":72,"how":"short, smaller",
            "overflow":false,"lines":[{"text":"A","size":26.5,"x":71.5,"baseline":39.5,
            "capsTop":21}],"cjkWrap":true,"halves":["A","B"]}""".replace("\n", "")
        assertEquals(
            NameCase(
                "n", "ja", FieldName("AB", listOf("A")), "238x126", 2, "best_fit",
                topLine = false, noOverflow = true, room = 157.0, left = 72.0,
                how = "short, smaller", overflow = false,
                lines = listOf(NameCase.Line("A", 26.5, 71.5, 39.5, 21.0)),
                cjkWrap = true, halves = listOf("A", "B"),
            ),
            FixtureLoader.names(lines(line)).single(),
        )
    }

    // PlanJson

    private val everyOp = listOf(
        DrawOp.Glyph('7', 1.5, 2.0, 88.0, ColourRole.Text, scaleY = 0.75),
        DrawOp.Line("ゾーン \"3\"", 1.0, 2.25, 15.019340974212035, Face.CHIP,
            ColourRole.ZoneInk(3, 5, ZoneKind.HR), outline = 1.05),
        DrawOp.Box(1.0, 2.0, 3.0, 4.0, 0.5, ColourRole.ZoneRim(1, 7, ZoneKind.POWER), 0.3),
        DrawOp.Box(1.0, 2.0, 3.0, 4.0, 0.0, ColourRole.ZoneFill(7, 7, ZoneKind.POWER)),
        DrawOp.Box(1.0, 2.0, 9.5, 4.0, 3.0, ColourRole.ZoneFill(3, 7, ZoneKind.HR), upTo = 6.0),
        DrawOp.Box(1.0, 2.0, 9.5, 4.0, 3.0, ColourRole.ZoneRest(3, 7, ZoneKind.HR)),
        DrawOp.Box(1.0, 2.0, 9.5, 4.0, 0.0, ColourRole.ZoneMain(6, 7, ZoneKind.POWER)),
        DrawOp.Box(1.0, 2.0, 9.5, 4.0, 3.0, ColourRole.ZoneOff),
        DrawOp.Box(1.0, 5.0, 9.0, 9.0, 2.0, ColourRole.ZoneAverage),
        DrawOp.Poly(listOf(0.0, 1.5, -2.0, 3.0), ColourRole.Secondary),
        DrawOp.Icon(IconId("speed"), 8.0, 1.75, 29.0, ColourRole.SingleIcon),
        DrawOp.Arc(40.0, 60.0, 12.5, -98.648, 57.3, 4.0, ColourRole.DialTrack),
        DrawOp.Stroke(listOf(1.0, 2.0, 3.0, 4.0), 2.5, ColourRole.Cell, round = false),
        DrawOp.Icon(IconId("dp_glyph"), 8.0, 1.0, 29.0, ColourRole.UnsetInk),
        DrawOp.Icon(IconId("speed"), 8.0, 1.0, 29.0, ColourRole.MainIcon),
        DrawOp.Icon(IconId("speed"), 8.0, 1.0, 29.0, ColourRole.IdleIcon),
        DrawOp.Line("TRIO", 1.0, 2.0, 24.0, Face.CHIP, ColourRole.SignInk, turnDeg = -45.0),
        DrawOp.Poly(listOf(0.0, 1.0, 1.0, 0.0), ColourRole.Sign),
        DrawOp.Poly(listOf(0.0, 1.0, 1.0, 0.0), ColourRole.SignRim),
        DrawOp.Poly(listOf(0.0, 1.0, 1.0, 0.0), ColourRole.PiecePage),
        DrawOp.Poly(listOf(0.0, 1.0, 1.0, 0.0), ColourRole.PieceField),
        DrawOp.Glyph('4', 3.0, 2.0, 40.0, ColourRole.Secondary, 0.8, Face.LABEL, stroke = 0.8),
    )

    @Test
    fun aPlanGoesToJsonAndBack() {
        val fit = FitInfo(70, 0, null, 1, 0, "HR", 28.5, 70, true, null, null, 6.75)
        val json = PlanJson.encode(FieldPlan(238, 126, everyOp, fit, 66))
        val o = Json.parseToJsonElement(json).jsonObject
        assertEquals(everyOp, PlanJson.decodeOps(o.getValue("ops").jsonArray.toString()))
        assertEquals("""{"w":238,"h":126,"headerBandPx":66,""", json.substringBefore("\"ops\""))
        assertEquals(
            """{"m":70,"s":0,"secText":null,"step":1,"stepDown":0,"secondBaseline":null,""" +
                """"labelTop":null,"iconY":6.75,"name":"HR","nameSize":28.5,"same":70}""",
            o.getValue("out").toString(),
        )
        assertEquals(
            """{"op":"Glyph","ch":"7","x":1.5,"baseline":2,"size":88,"scaleY":0.75,""" +
                """"role":"Text"}""",
            o.getValue("ops").jsonArray[0].toString(),
        )
        assertEquals(
            """{"op":"Glyph","ch":"4","x":3,"baseline":2,"size":40,"scaleY":0.8,""" +
                """"face":"label","stroke":0.8,"role":"Secondary"}""",
            o.getValue("ops").jsonArray.last().toString(),
        )
    }

    /** What a box has beside a filled rectangle is written only where it has it. */
    @Test
    fun aPlainBoxIsWrittenAsItWasBeforeTheZoneBar() {
        val fit = FitInfo(70, 0, null, 0, 0, "HR", 28.5, null, true, null, null, null)
        val plain = DrawOp.Box(1.0, 2.0, 3.0, 4.0, 0.0, ColourRole.Text)
        fun keys(box: DrawOp.Box): Set<String> {
            val json = PlanJson.encode(FieldPlan(238, 126, listOf(box), fit, 0))
            return Json.parseToJsonElement(json).jsonObject.getValue("ops").jsonArray.single()
                .jsonObject.keys
        }
        val old = setOf("op", "l", "t", "r", "b", "radius", "alpha", "role")
        assertEquals(old, keys(plain))
        assertEquals(old + "upTo", keys(plain.copy(upTo = 2.0)))
    }

    /** A field with a zone bar reads as it was written, and one without writes no key of it. */
    @Test
    fun aZoneBarGoesToJsonAndBack() {
        val spot = ZoneSpot(3, 9)
        val bars = listOf(
            ZoneBar(ZoneKind.POWER, 7, spot, ZoneSpot(2, 0)), ZoneBar(ZoneKind.HR, 5, null, spot),
            ZoneBar(ZoneKind.HR, 5, spot, null),
        )
        val plain = FieldContent.Values(
            FieldName("HR", emptyList()), listOf(IconId("hr_heart")),
            MainText.Text("142", live = true), Second.Missing(IconId("hr_heart"), zone = true),
        )
        fun back(content: FieldContent): FieldContent {
            val field = FieldJson.content(content).toString()
            return FixtureLoader.plans(lines(plan("p", "\"238x126\"", field))).first().case.content
        }
        val without = plain.copy(second = Second.Missing(null, zone = true, zones = false))
        for (content in bars.map { plain.copy(widest = "0000", bar = it) } + plain + without) {
            assertEquals(content, back(content))
        }
        val written = FieldJson.content(plain).toString()
        for (key in listOf("widest", "bar", "zones")) assertFalse(key, "\"$key\"" in written)
    }

    /** A card's place is written, and what is not its default: a small row is told from a row. */
    @Test
    fun aCardIsWrittenWithItsPlace() {
        val fit = FitInfo(70, 0, null, 1, 0, "HR", 28.5, 70, true, null, null, 6.75)
        val card = FieldPlan(160, 148, emptyList(), fit, 0)
        fun keys(placed: PlacedCard): Map<String, String> {
            val json = PlanJson.encode(card.copy(cards = listOf(placed)))
            return Json.parseToJsonElement(json).jsonObject.getValue("cards").jsonArray.single()
                .jsonObject.filterKeys { it != "plan" }.mapValues { it.value.toString() }
        }
        assertEquals(mapOf("x" to "159"), keys(PlacedCard(159, card)))
        assertEquals(
            mapOf("x" to "80", "alpha" to "0.3", "y" to "49", "scale" to "0.5"),
            keys(PlacedCard(80, card, alpha = 0.3, y = 49, scale = 0.5)),
        )
    }

    @Test
    fun aGlyphWithoutAStrokeReadsAsUnstroked() {
        val ops = """[{"op":"Glyph","ch":"7","x":1.5,"baseline":2,"size":88,"scaleY":1,""" +
            """"role":"Text"}]"""
        assertEquals(
            listOf(DrawOp.Glyph('7', 1.5, 2.0, 88.0, ColourRole.Text)),
            PlanJson.decodeOps(ops),
        )
        val stroked = DrawOp.Glyph('7', 1.5, 2.0, 88.0, ColourRole.Text, stroke = 2.64)
        val fit = FitInfo(70, 0, null, 0, 0, "HR", 28.5, null, true, null, null, null)
        val json = PlanJson.encode(FieldPlan(238, 126, listOf(stroked), fit, 0))
        val back = Json.parseToJsonElement(json).jsonObject.getValue("ops").jsonArray
        assertEquals(listOf(stroked), PlanJson.decodeOps(back.toString()))
    }
}

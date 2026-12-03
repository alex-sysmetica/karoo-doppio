package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.store.SettingsCodec
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.ui.TextStyle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every line of the screen fixtures loads, and the doubles over them answer nothing else. */
class FixtureFilesTest {
    private val en = Lang("en")
    private val de = Lang("de")

    @Test
    fun everyScreenLineLoads() = ScreenFixtures.langs.forEach { lang ->
        val lines = ScreenFixtures.lines(lang)
        val fresh = lines.filter { it.state == "fresh" }.map { it.screen }
        assertEquals("every screen, fresh, in ${lang.value}", ScreenId.entries, fresh.sorted())
        lines.forEach { line ->
            val ids = line.elements.map { it.id }.toSet()
            line.stops.forEach { assertTrue("${line.where}, ${it.id}", it.element in ids) }
            line.touch.forEach { assertTrue("${line.where}, ${it.element}", it.element in ids) }
            assertEquals("${line.where}, start", line.stops.isEmpty(), line.start == null)
        }
        val elements = lines.sumOf { it.elements.size }
        val stops = lines.sumOf { it.stops.size }
        println("${lang.value}: ${lines.size} screen lines, $elements elements, $stops stops")
    }

    @Test
    fun everyTextWidthTableLoads() = ScreenFixtures.langs.forEach { lang ->
        val widths = ScreenFixtures.widths(lang)
        assertEquals(TextStyle.entries.toSet(), widths.keys)
        val all = widths.values.flatMap { it.entries }
        assertTrue("${lang.value}: ${all.size}", all.isNotEmpty() && all.all { it.value > 0.0 })
        println("${lang.value}: ${all.size} text widths")
    }

    @Test
    fun everyWalkLoads() {
        val walks = ScreenFixtures.walks
        val names = walks.map { it.name }.distinct()
        assertEquals(
            "every walk once per language",
            names.flatMap { name -> ScreenFixtures.langs.map { name to it } }.toSet(),
            walks.map { it.name to it.lang }.toSet(),
        )
        assertEquals(names.size * ScreenFixtures.langs.size, walks.size)
        println("${walks.size} walk lines, ${names.size} walks in each language")
    }

    /** The harness reads a state as the app's own codec does, after a press too. */
    @Test
    fun everyStateReadsAsTheCodecReadsIt() {
        val codec = SettingsCodec(ColourTableGen)
        ScreenFixtures.langs.forEach { lang ->
            val states = ScreenFixtures.records(ScreenFixtures.screenFile(lang)) { json, _ ->
                statesIn(json)
            }.flatten().distinct()
            assertTrue(states.size > 1)
            states.forEach { assertEquals(codec.state(it), StateJson.read(it)) }
        }
    }

    @Test
    fun aStateWithAnUnknownOrAMissingKeyThrows() {
        val state = ScreenFixtures.records(ScreenFixtures.screenFile(en)) { json, _ ->
            statesIn(json).first()
        }.first()
        fun record(
            name: String,
            change: (Map<String, JsonElement>) -> Map<String, JsonElement>,
        ) = JsonObject(state + (name to JsonObject(change(state.getValue(name) as JsonObject))))
        StateJson.read(state)
        val unknown = Json.parseToJsonElement("\"sideways\"")
        listOf(
            record("style") { it - "layout" },
            record("style") { it + ("layout" to unknown) },
            record("style") { it + ("more" to unknown) },
            // `null` is a value of this key, so its absence is not the same.
            record("state") { it - "whatsNewSeen" },
        ).forEach { assertThrows(IllegalStateException::class.java) { StateJson.read(it) } }
    }

    @Test
    fun theColourAPageWearsIsTheLines() = allLines { line ->
        assertEquals(line.where, line.shownColour, line.ctx().ui.style.colour)
    }

    @Test
    fun everyExampleFieldHasTheNameOfItsLabel() = allLines { line ->
        val names = line.ctx().names
        line.elements.flatMap { it.f }.filterNotNull().forEach {
            assertEquals("${line.where}, ${it.demo}", it.name, names.name(it.label).full)
        }
    }

    /** `english` of a German run shows English and is measured in the German run. */
    @Test
    fun theThreeStringTablesFollowTheLanguageRule() {
        fun tables(id: String) = ScreenFixtures.line(de, id).ctx()
            .let { listOf(it.t.lang, it.valueNames.lang, it.names.lang, it.env.systemLang) }
        assertEquals(listOf(de, de, de, de), tables("settings__fresh"))
        assertEquals(listOf(de, en, en, de), tables("settings__fields_en"))
        assertEquals(listOf(en, en, en, de), tables("langSet__english"))
    }

    /** So a line breaker meets only texts the run measured: each line as it grows by a word. */
    @Test
    fun theNoticesAreTheLinesOfLicences() {
        ScreenFixtures.langs.forEach { lang ->
            val page = ScreenFixtures.line(lang, "licences__fresh")
            assertEquals(page.element("p").text, page.ctx().env.notices.lines())
        }
        val ctx = ScreenFixtures.line(en, "licences__fresh").ctx()
        val grown = ctx.env.notices.lines().map { it.split(' ') }.flatMap { words ->
            (2..words.size).map { words.take(it).joinToString(" ") }
        }
        assertTrue(grown.isNotEmpty())
        grown.forEach { assertTrue(it, ctx.measure.width(it, TextStyle.BODY) in 1.0..432.0) }
    }

    @Test
    fun aTextTheDesignNeverMeasuredThrows() {
        val measure = FixtureTextMeasure(en)
        val (text, width) = ScreenFixtures.widths(en).getValue(TextStyle.BODY).entries.first()
        assertEquals(width, measure.width(text, TextStyle.BODY), 0.0)
        val style = assertThrows(FixtureMiss::class.java) { measure.width(text, TextStyle.H1) }
        val other = assertThrows(FixtureMiss::class.java) {
            measure.width("$text?", TextStyle.BODY)
        }
        assertEquals("text-en.json.gz has no width of \"$text\" in H1", style.message)
        assertEquals("text-en.json.gz has no width of \"$text?\" in BODY", other.message)
    }

    @Test
    fun theFieldProbeAnswersWhatTheLineHoldsAndThrowsOnTheRest() {
        var asked = 0
        allLines { line ->
            val names = line.ctx().names
            val probe = line.ctx().fieldProbe
            line.probe.chipWidth.forEach {
                assertEquals(it.width, probe.chipWidth(it.word, it.of, it.sizePx, it.meter), 0.0)
                asked++
            }
            line.probe.shownName.forEach {
                val name = names.name(it.name)
                assertEquals(it.lines, probe.shownName(name, it.icons, it.longNames, it.cellKey))
                asked++
            }
            line.probe.shortOf.forEach {
                assertEquals(it.text, probe.shortOf(names.name(it.name), it.sizePx, it.maxW))
                asked++
            }
        }
        assertTrue("no probe answer in any line", asked > 0)

        val style = ScreenFixtures.line(en, "style__fresh")
        val chip = style.probe.chipWidth.first()
        val names = StringTables.fieldNames(en)
        val name = names.name(style.elements.flatMap { it.f }.filterNotNull().first().label)
        listOf<Pair<ScreenLine, (FieldProbe) -> Any>>(
            style to { it.chipWidth(chip.word, chip.of, chip.sizePx + 1, chip.meter) },
            style to { it.shownName(name, 2, LongNames.WRAP, PreviewCell.KEY) },
            style to { it.shortOf(name, 15.0, 74.0) },
            ScreenFixtures.line(en, "home__fresh") to
                { it.chipWidth(chip.word, chip.of, chip.sizePx, chip.meter) },
        ).forEach { (line, ask) ->
            assertThrows(FixtureMiss::class.java) { ask(line.ctx().fieldProbe) }
        }
    }

    @Test
    fun theEditorChangesOneRecordAndTheNextContextHoldsIt() {
        val line = ScreenFixtures.line(en, "settings__fresh")
        val editor = FakeEditor(line.ui)
        val before = line.ctx(editor)
        editor.field(Slot(2)) { it.copy(main = ValueId("SPEED")) }
        editor.app { it.copy(topButtonArrows = true, buttonText = true, animateExamples = false) }
        editor.style { it.copy(colour = ColourIds.COBALT) }
        editor.state { it.copy(seenOnRide = true) }
        val after = line.ctx(editor)
        assertEquals(line.ui, before.ui)
        assertFalse(before.topButtonArrows || before.buttonText)
        assertTrue(after.topButtonArrows && after.buttonText && before.env.animate)
        assertFalse(after.env.animate)
        val keys = StateJson.keys(line.ui)
        assertEquals(
            setOf(
                "fields[2].main", "app.topButtonArrows", "app.buttonText", "app.animateExamples",
                "style.colour", "state.seenOnRide",
            ),
            StateJson.keys(after.ui).filter { keys[it.key] != it.value }.keys,
        )
        assertThrows(IllegalArgumentException::class.java) { editor.field(Slot(11)) { it } }
    }

    /** Only what the recorded press changed is written, so it also fits another state. */
    @Test
    fun aRecordedPressIsReplayedKeyByKey() {
        val line = ScreenFixtures.line(en, "style__fresh")
        val after = line.stop("sty-1").outcome.ui ?: error("sty-1 writes no record")
        val editor = FakeEditor(line.ui.copy(style = line.ui.style.copy(secondarySize = 2)))
        StateJson.replay(editor, line.ui, after)
        assertEquals(after.copy(style = after.style.copy(secondarySize = 2)), editor.ui)
    }

    private fun allLines(check: (ScreenLine) -> Unit) =
        ScreenFixtures.lines().forEach(check)

    /** Every `UiState` in a line: its own and the ones after a press. */
    private fun statesIn(json: JsonElement): List<JsonObject> = when (json) {
        is JsonObject -> json.entries.flatMap { (key, value) ->
            if (key == "ui" && value is JsonObject) listOf(value) else statesIn(value)
        }
        is JsonArray -> json.flatMap(::statesIn)
        else -> emptyList()
    }

    private fun SettingsCodec.state(json: JsonObject) = UiState(
        fields = (json.getValue("fields") as JsonArray).map { field(it.toString())!! },
        style = style(json.getValue("style").toString())!!,
        app = app(json.getValue("app").toString())!!,
        state = state(json.getValue("state").toString())!!,
    )
}

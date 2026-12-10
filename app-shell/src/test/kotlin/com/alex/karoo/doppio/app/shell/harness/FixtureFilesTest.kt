package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.store.SettingsCodec
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.ui.TextStyle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

    /**
     * A line lost in one language fails here: [ScreenParity] compares the lines there are. English
     * has no state with the field names in English.
     */
    @Test
    fun everyLanguageHoldsTheSameLines() {
        val all = ScreenFixtures.lines(de).map { it.id }
        ScreenFixtures.langs.forEach { lang ->
            val expected = if (lang == en) all.filterNot { it.endsWith("__fields_en") } else all
            assertEquals(lang.value, expected, ScreenFixtures.lines(lang).map { it.id })
        }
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

    /**
     * The harness reads a state as the app's own codec does, after a press too. The mock records
     * Secondary size as a number of the earlier six: the codec gets it as the harness reads it.
     */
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

    /** A line is a page at the bottom of the stack, seen with a 24 hour clock. */
    @Test
    fun theContextHoldsTheSurroundingsOfTheLine() = allLines { line ->
        val ctx = line.ctx()
        assertEquals(line.where, line.route, ctx.route)
        assertEquals(line.where, line.view, ctx.view)
        assertTrue(line.where, ctx.root)
        assertEquals(
            line.where,
            Env(
                line.versionName, line.lang, ScreenFixtures.notices(line.lang),
                animate = true, clock24h = true,
                // The line's Karoo is in the line's language (KE-112).
                karooEnglish = line.lang == en,
            ),
            ctx.env,
        )
    }

    /** Examples may move in every line there is, so this one is changed. */
    @Test
    fun aLineWhoseExamplesMayNotMoveStaysStill() {
        val still = ScreenFixtures.records(ScreenFixtures.screenFile(en)) { json, at ->
            val line = json as JsonObject
            val env = line.getValue("env") as JsonObject + ("animate" to JsonPrimitive(false))
            readScreenLine(JsonObject(line + ("env" to JsonObject(env))), at)
        }.first()
        assertTrue(still.ui.app.animateExamples)
        assertFalse(still.ctx().env.animate)
    }

    @Test
    fun theColourAPageWearsIsTheLines() = allLines { line ->
        assertEquals(line.where, line.shownColour, line.ctx().ui.style.colour)
    }

    /** No line shows the introduction after Match your kit and before the end of the setup. */
    @Test
    fun theIntroductionWearsDoppioUntilMatchYourKitOrTheEnd() {
        val fresh = ScreenFixtures.line(en, "intro1__fresh").ui
        fun shown(screen: ScreenId, kitSeen: Boolean, introDone: Boolean) = shownColour(
            screen,
            fresh.copy(
                style = fresh.style.copy(colour = ColourIds.COBALT),
                state = fresh.state.copy(kitSeen = kitSeen, introDone = introDone),
            ),
        )
        assertEquals(ColourIds.DOPPIO, shown(ScreenId.INTRO1, kitSeen = false, introDone = false))
        assertEquals(ColourIds.COBALT, shown(ScreenId.INTRO1, kitSeen = true, introDone = false))
        assertEquals(ColourIds.COBALT, shown(ScreenId.INTRO1, kitSeen = false, introDone = true))
        assertEquals(ColourIds.COBALT, shown(ScreenId.LANG, kitSeen = false, introDone = false))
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
    fun theFieldProbeAnswersWhatTheLineHolds() {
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

    }

    /** One other argument is another question. A line without an answer answers nothing. */
    @Test
    fun theFieldProbeThrowsOnAQuestionTheLineDoesNotHold() {
        fun misses(line: ScreenLine, vararg questions: (FieldProbe) -> Any) =
            questions.forEachIndexed { i, ask ->
                assertThrows("${line.where}, question $i", FixtureMiss::class.java) {
                    ask(line.ctx().fieldProbe)
                }
            }
        val names = StringTables.fieldNames(en)
        val style = ScreenFixtures.line(en, "style__fresh")
        val other = names.name(style.elements.flatMap { it.f }.filterNotNull().first().label)

        val chip = style.probe.chipWidth.first()
        misses(
            style,
            { it.chipWidth("${chip.word}?", chip.of, chip.sizePx, chip.meter) },
            { it.chipWidth(chip.word, chip.of + 1, chip.sizePx, chip.meter) },
            { it.chipWidth(chip.word, chip.of, chip.sizePx + 1, chip.meter) },
            { it.chipWidth(chip.word, chip.of, chip.sizePx, !chip.meter) },
        )
        val setup = ScreenFixtures.line(en, "setup2__fresh")
        val shown = setup.probe.shownName.first()
        val long = names.name(shown.name)
        misses(
            setup,
            { it.shownName(other, shown.icons, shown.longNames, shown.cellKey) },
            { it.shownName(long, shown.icons + 1, shown.longNames, shown.cellKey) },
            { it.shownName(long, shown.icons, shown.longNames, "478x200") },
        )
        val icons = ScreenFixtures.line(en, "setupIcons__fresh")
        val caption = icons.probe.shortOf.first()
        val icon = names.name(caption.name)
        misses(
            icons,
            { it.shortOf(other, caption.sizePx, caption.maxW) },
            { it.shortOf(icon, caption.sizePx + 1, caption.maxW) },
            { it.shortOf(icon, caption.sizePx, caption.maxW + 1) },
        )
        misses(
            ScreenFixtures.line(en, "home__fresh"),
            { it.chipWidth(chip.word, chip.of, chip.sizePx, chip.meter) },
            { it.shownName(long, shown.icons, shown.longNames, shown.cellKey) },
            { it.shortOf(icon, caption.sizePx, caption.maxW) },
        )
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
        assertTrue(after.topButtonArrows && after.buttonText && before.env.animateHome)
        assertFalse(after.env.animateHome)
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
        val size = SecondarySize.MINUS_1
        val editor = FakeEditor(line.ui.copy(style = line.ui.style.copy(secondarySize = size)))
        StateJson.replay(editor, line.ui, after)
        assertEquals(after.copy(style = after.style.copy(secondarySize = size)), editor.ui)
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
        style = style(migrated(json.getValue("style").toString()))!!,
        app = app(json.getValue("app").toString())!!,
        state = state(json.getValue("state").toString())!!,
    )
}

/**
 * A style record of the mock's with its Secondary size 1 … 6 as the harness reads it: the step of
 * its nearest look, whatever the layout. The store's own step moves a size by its layout; within
 * one flow of screens a press of the layout must not move it, so the harness keeps one rule.
 * `MigrationsTest` and `StoreFixtureTest` test the store's step.
 */
private fun migrated(style: String): String {
    val record = Json.parseToJsonElement(style).jsonObject
    val old = record["secondarySize"]?.jsonPrimitive?.intOrNull ?: return style
    val size = checkNotNull(SecondarySize.nearest(old)) { "no Secondary size $old" }
    return JsonObject(record + ("secondarySize" to JsonPrimitive(size.name.lowercase()))).toString()
}

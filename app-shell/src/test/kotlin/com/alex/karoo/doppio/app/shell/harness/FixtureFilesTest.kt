package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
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

/**
 * Every line of the screen fixtures loads, and the doubles over them answer nothing else. Run
 * over the fixtures recorded from the code (format 2).
 */
class FixtureFilesTest {
    private val en = Lang("en")
    private val de = Lang("de")

    /** The end of a line's id in the state with the mechanic's texts. */
    private val mechanicLine = "__mechanic"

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
     * has no state with the field names in English, and only a language with both voices has the
     * one in the mechanic's (KE-189): on every screen.
     */
    @Test
    fun everyLanguageHoldsTheSameLines() {
        fun ids(lang: Lang, without: String) =
            ScreenFixtures.lines(lang).map { it.id }.filterNot { it.endsWith(without) }
        val all = ids(de, mechanicLine)
        ScreenFixtures.langs.forEach { lang ->
            val expected = if (lang == en) all.filterNot { it.endsWith("__fields_en") } else all
            assertEquals(lang.value, expected, ids(lang, mechanicLine))
            val mechanic = ScreenFixtures.lines(lang).filter { it.id.endsWith(mechanicLine) }
            val screens = if (lang in RecordPlan.VOICED) ScreenId.entries.toSet() else emptySet()
            assertEquals(lang.value, screens, mechanic.map { it.screen }.toSet())
        }
    }

    @Test
    fun everyTextWidthTableLoads() = ScreenFixtures.langs.forEach { lang ->
        val widths = ScreenFixtures.widths(lang)
        assertEquals(TextStyle.entries.toSet(), widths.keys)
        val all = widths.values.flatMap { it.entries }
        assertTrue(
            "${lang.value}: ${all.size}",
            all.isNotEmpty() && all.all { it.value > 0.0 || it.key.isBlank() },
        )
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

    /** Every state in a line, after a press too, is written as the store's codec writes it. */
    @Test
    fun everyStateIsWrittenAsTheCodecWritesIt() {
        ScreenFixtures.langs.forEach { lang ->
            val states = ScreenFixtures.records(ScreenFixtures.screenFile(lang)) { json, _ ->
                statesIn(json)
            }.flatten().distinct()
            assertTrue(states.size > 1)
            states.forEach { assertEquals(it, StateJson.write(StateJson.read(it))) }
        }
    }

    @Test
    fun aStateWithAnUnknownKeyValueOrRecordThrows() {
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
            record("style") { it + ("layout" to unknown) },
            record("style") { it + ("more" to unknown) },
            JsonObject(state - "app"),
        ).forEach { assertThrows(IllegalStateException::class.java) { StateJson.read(it) } }
    }

    /**
     * A line is a page at the bottom of the stack, seen with a 24 hour clock, as the recording
     * saw it: the context the test builds holds the recorded values from the Android side.
     */
    @Test
    fun theContextHoldsTheSurroundingsOfTheLine() = allLines { line ->
        val ctx = line.ctx()
        assertEquals(line.where, line.route, ctx.route)
        assertEquals(line.where, line.view, ctx.view)
        assertTrue(line.where, ctx.root)
        val env = ctx.env
        assertEquals(
            line.where,
            line.env,
            LineEnv(
                env.versionName, env.systemLang, env.karooEnglish, env.animate, env.animateHome,
                env.clock24h,
            ),
        )
        val shown = RecordPlan.state(line.state).shown
        assertEquals(line.where, RecordCtx.env(line.lang, line.ui, env.notices, shown), env)
        // The line's Karoo is in the line's language (KE-112).
        assertEquals(line.where, line.lang == en, env.karooEnglish)
        assertEquals(line.where, RecordCtx.VERSION_NAME, env.versionName)
    }

    /** Reduce animation stills Welcome's props; the examples switch stills Home's rider. */
    @Test
    fun aStateWithReduceAnimationStaysStill() {
        val still = ScreenFixtures.line(en, "welcome__reduce_motion")
        assertTrue(still.ui.app.reduceAnimation)
        assertFalse(still.ctx().env.animate || still.ctx().env.animateHome)
        assertTrue(ScreenFixtures.line(en, "welcome__fresh").ctx().env.animate)
    }

    @Test
    fun theColourAPageWearsIsTheLines() = allLines { line ->
        assertEquals(line.where, line.shownColour, line.ctx().ui.style.colour)
    }

    /** No line shows the introduction after Match your kit and before the end of the setup. */
    @Test
    fun theIntroductionWearsDoppioUntilMatchYourKitOrTheEnd() {
        val fresh = ScreenFixtures.line(en, "intro1__fresh").ui
        fun shown(screen: ScreenId, kitSeen: Boolean, introDone: Boolean) = RecordCtx.shownColour(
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

    /** `english` of a German run shows English and is measured in the German run. */
    @Test
    fun theThreeStringTablesFollowTheLanguageRule() {
        fun tables(id: String) = ScreenFixtures.line(de, id).ctx()
            .let { listOf(it.t.lang, it.valueNames.lang, it.names.lang, it.env.systemLang) }
        assertEquals(listOf(de, de, de, de), tables("settings__fresh"))
        assertEquals(listOf(de, en, en, de), tables("settings__fields_en"))
        assertEquals(listOf(en, en, en, de), tables("langSet__english"))
    }

    /** The notices the recording read are in the head, the same in every run. */
    @Test
    fun theNoticesAreTheRecordingsOwn() {
        val notices = ScreenFixtures.notices(en)
        assertTrue(notices.isNotBlank())
        ScreenFixtures.langs.forEach { lang ->
            assertEquals(notices, ScreenFixtures.notices(lang))
            assertEquals(notices, ScreenFixtures.line(lang, "licences__fresh").ctx().env.notices)
        }
    }

    @Test
    fun aTextTheRecordingNeverMeasuredThrows() {
        val measure = FixtureTextMeasure(en)
        val (text, width) = ScreenFixtures.widths(en).getValue(TextStyle.BODY).entries.first()
        assertEquals(width, measure.width(text, TextStyle.BODY), 0.0)
        val style = assertThrows(FixtureMiss::class.java) { measure.width(text, TextStyle.H1) }
        val other = assertThrows(FixtureMiss::class.java) {
            measure.width("$text?", TextStyle.BODY)
        }
        assertEquals(
            "text-en.json.gz has no width of \"$text\" in H1: record again",
            style.message,
        )
        assertEquals(
            "text-en.json.gz has no width of \"$text?\" in BODY: record again",
            other.message,
        )
    }

    @Test
    fun theFieldProbeAnswersWhatTheRunAsked() {
        var asked = 0
        ScreenFixtures.langs.forEach { lang ->
            val answers = ScreenFixtures.probe(lang)
            val probe = FixtureFieldProbe(lang)
            answers.chipWidth.forEach {
                assertEquals(it.width, probe.chipWidth(it.word, it.of, it.sizePx), 0.0)
                asked++
            }
            answers.shownName.forEach {
                assertEquals(it.lines, probe.shownName(it.name, it.icons, it.longNames, it.cellKey))
                asked++
            }
            answers.longNamesShow.forEach {
                assertEquals(it.show, probe.longNamesShow(it.name, it.icons))
                asked++
            }
        }
        assertTrue("no probe answer in any run", asked > 0)
    }

    /** One other argument is another question. */
    @Test
    fun theFieldProbeThrowsOnAQuestionTheRunNeverAsked() {
        val answers = ScreenFixtures.probe(en)
        val probe = FixtureFieldProbe(en)
        fun misses(vararg questions: (FieldProbe) -> Any) =
            questions.forEachIndexed { i, ask ->
                assertThrows("question $i", FixtureMiss::class.java) { ask(probe) }
            }
        val other = FieldName("NO SUCH NAME", emptyList())
        answers.chipWidth.firstOrNull()?.let { chip ->
            misses(
                { it.chipWidth("${chip.word}?", chip.of, chip.sizePx) },
                { it.chipWidth(chip.word, chip.of + 1, chip.sizePx) },
                { it.chipWidth(chip.word, chip.of, chip.sizePx + 1) },
            )
        } ?: error("no chip width in en")
        answers.shownName.firstOrNull()?.let { shown ->
            misses(
                { it.shownName(other, shown.icons, shown.longNames, shown.cellKey) },
                { it.shownName(shown.name, shown.icons + 1, shown.longNames, shown.cellKey) },
                { it.shownName(shown.name, shown.icons, shown.longNames, "1x1") },
            )
        } ?: error("no shown name in en")
        answers.longNamesShow.firstOrNull()?.let { asked ->
            misses(
                { it.longNamesShow(other, asked.icons) },
                { it.longNamesShow(asked.name, asked.icons + 1) },
            )
        } ?: error("no question of Long names in en")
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
        assertEquals(
            setOf(
                "fields[2].main", "app.topButtonArrows", "app.buttonText", "app.animateExamples",
                "style.colour", "state.seenOnRide",
            ),
            StateJson.differing(line.ui, after.ui),
        )
        assertThrows(IllegalArgumentException::class.java) { editor.field(Slot(16)) { it } }
    }

    /** Only what the recorded press changed is written, so it also fits another state. */
    @Test
    fun aRecordedPressIsReplayedKeyByKey() {
        val line = ScreenFixtures.line(en, "style__fresh")
        val after = line.stops.mapNotNull { it.outcome.ui }.first {
            it.style.secondarySize == line.ui.style.secondarySize && it.style != line.ui.style
        }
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
}

package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.harness.StateJson
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What `ScreenOpener` opens, on made-up states and lines: the language pin, the screens found by
 * state or by line, the requests it cannot serve, and the records written over the stores.
 */
class ScreenTargetsTest {
    private val fresh = StateJson.FRESH
    private val filled = fresh.copy(
        fields = listOf(FieldConfig(main = ValueId("SPEED"))) + fresh.fields.drop(1),
        state = fresh.state.copy(introDone = true),
    )
    private val english = fresh.copy(app = fresh.app.copy(language = LangIds.EN))
    private val fieldsEn = fresh.copy(app = fresh.app.copy(fieldNamesEnglish = true))

    @Test
    fun theRunLanguageIsPinnedAsKeepLanguagePinsIt() {
        val en = ScreenTargets.pin(fresh, LangIds.EN).app
        assertEquals(LangIds.EN, en.language)
        assertEquals(true, en.fieldNamesEnglish)
        val de = ScreenTargets.pin(fresh, LangIds.DE).app
        assertEquals(LangIds.DE, de.language)
        assertEquals(false, de.fieldNamesEnglish)
        // A stored choice stays: the state english keeps en, fields_en its English names.
        val englishInDe = ScreenTargets.pin(english, LangIds.DE).app
        assertEquals(LangIds.EN, englishInDe.language)
        assertEquals(false, englishInDe.fieldNamesEnglish)
        val fieldsEnInJa = ScreenTargets.pin(fieldsEn, LangIds.JA).app
        assertEquals(LangIds.JA, fieldsEnInJa.language)
        assertEquals(true, fieldsEnInJa.fieldNamesEnglish)
        // Nothing else of the records changes.
        assertEquals(filled.copy(app = de), ScreenTargets.pin(filled, LangIds.DE).copy(app = de))
    }

    @Test
    fun theLanguagesAreAllOrThoseNamed() {
        val all = listOf("en", "de", "fr", "it", "pl", "uk", "ja")
        assertEquals(all, ScreenTargets.LANGS.map { it.value })
        assertEquals(ScreenTargets.LANGS, ScreenTargets.langs(null))
        assertEquals(listOf(LangIds.JA, LangIds.UK), ScreenTargets.langs("ja, uk,ja"))
        assertNull(ScreenTargets.langs("ja,xx"))
        assertNull(ScreenTargets.lang("EN"))
        assertEquals(LangIds.PL, ScreenTargets.lang("pl"))
    }

    @Test
    fun aScreenIsFoundByItsState() {
        val settings = target(ScreenTargets.fromStates(states(), "settings", "fresh", LangIds.UK))
        assertEquals("settings__fresh", settings.id)
        assertEquals(json(SETTINGS), settings.route)
        assertEquals(json(VIEW), settings.view)
        assertEquals(ScreenTargets.pin(fresh, LangIds.UK), settings.ui)
        val field = target(ScreenTargets.fromStates(states(), "field", "filled", LangIds.EN))
        assertEquals("field-1__filled", field.id)
        assertEquals(ScreenTargets.pin(filled, LangIds.EN), field.ui)
    }

    @Test
    fun aRequestItCannotServeNamesWhat() {
        fun what(found: Found) = (found as? Found.Unknown)?.what ?: error("found $found")
        assertEquals("screen nope", what(ScreenTargets.fromStates(states(), "nope", "fresh", en)))
        assertEquals("state gone", what(ScreenTargets.fromStates(states(), "home", "gone", en)))
        assertEquals(
            "pair home in state fresh",
            what(ScreenTargets.fromStates(states(), "home", "fresh", en)),
        )
        assertEquals("asset states.json", what(ScreenTargets.fromStates(null, "home", "fresh", en)))
        val bad = what(ScreenTargets.fromStates(states(), "settings", "bad", en))
        assertTrue(bad, bad.startsWith("ui of settings__bad: "))
        // MainActivity reads no pickValue route without a role.
        val noRole = what(ScreenTargets.fromStates(states(), "pickValue", "fresh", en))
        assertTrue(noRole, noRole.startsWith("route of pickValue-1__fresh: "))
        assertEquals(
            "line home__news in en",
            what(ScreenTargets.fromLines(lines(), "home__news", en)),
        )
        assertEquals(
            "asset fixtures/screens/screens-en.jsonl",
            what(ScreenTargets.fromLines(null, "home__fresh", en)),
        )
    }

    @Test
    fun aLineIsFoundByItsIdAfterTheHead() {
        val found = target(ScreenTargets.fromLines(lines(), "field-2__filled", LangIds.DE))
        assertEquals("field-2__filled", found.id)
        assertEquals(json("""{"screen":"field","slot":2,"role":null}"""), found.route)
        assertEquals(ScreenTargets.pin(filled, LangIds.DE), found.ui)
        // The head is no line, even when it holds the id.
        val head = ScreenTargets.fromLines(lines(), "head", LangIds.DE)
        assertEquals(Found.Unknown("line head in de"), head)
    }

    @Test
    fun aWalkStartsInItsStateOnItsRoute() {
        val walk = Walk("values", "en", true, "filled", json(FIELD_1), emptyList())
        val found = target(ScreenTargets.fromWalk(states(), walk, LangIds.EN))
        assertEquals("field-1__filled", found.id)
        assertEquals(json(FIELD_1), found.route)
        assertEquals(json(VIEW), found.view)
        assertEquals(ScreenTargets.pin(filled, LangIds.EN), found.ui)
        // On another route the walk keeps its state's view, as the recording starts it.
        val other = walk.copy(route = json("""{"screen":"field","slot":3,"role":null}"""))
        assertEquals(json(VIEW), target(ScreenTargets.fromWalk(states(), other, LangIds.EN)).view)
    }

    @Test
    fun everyStoredRecordIsReplaced() {
        val config = ConfigStore(MemoryKeyValue(), newestRelease = "1.0.0")
        config.edit {
            (1..Blends.COUNT).forEach { field(Slot(it)) { busy } }
            (1..Specials.COUNT).forEach { n ->
                special(SpecialSlot(n)) { it.copy(kind = SpecialIds.TRIO).withCard(0) { busy } }
            }
            style { it.copy(layout = Layout.HEADER) }
            app { it.copy(language = LangIds.PL, buttonText = true) }
            state { it.copy(introDone = true, kitSeen = true) }
        }
        val ui = ScreenTargets.pin(filled, LangIds.JA)
        config.edit { ScreenTargets.write(this, ui) }
        assertEquals(ui, UiState(config.fields.value, config.style.value, config.app.value,
            config.state.value, config.specials.value))
        // What's new stays unseen, as the recording has it, until the process starts again.
        assertNull(config.state.value.whatsNewSeen)
    }

    private val en: Lang = LangIds.EN
    private val busy = FieldConfig(main = ValueId("POWER"), second = ValueId("CADENCE"))

    private fun target(found: Found): OpenTarget =
        (found as? Found.Target)?.target ?: error("no target: $found")

    /** States in the form of `states.json`: `fresh`, `filled`, and `bad`, refused by the store. */
    private fun states(): String {
        val badUi = """{"fields":[],"specials":[],"style":{},"app":{},"state":{}}"""
        return """{"fresh":{"ui":${StateJson.write(fresh)},"routes":{""" +
            """"settings":{"route":$SETTINGS,"view":$VIEW},""" +
            """"pickValue":{"route":$NO_ROLE,"view":$VIEW}}},""" +
            """"filled":{"ui":${StateJson.write(filled)},"routes":{""" +
            """"field":{"route":$FIELD_1,"view":$VIEW}}},""" +
            """"bad":{"ui":$badUi,"routes":{"settings":{"route":$SETTINGS,"view":$VIEW}}}}"""
    }

    /** Lines of the form of `screens-<lang>.jsonl`, the head first. */
    private fun lines(): Sequence<String> = sequenceOf(
        """{"format":2,"id":"head"}""",
        """{"id":"home__fresh","screen":"home","state":"fresh","route":""" +
            """{"screen":"home","slot":null,"role":null},"view":$VIEW,""" +
            """"ui":${StateJson.write(fresh)},"elements":[]}""",
        """{"id":"field-2__filled","screen":"field","state":"filled","route":""" +
            """{"screen":"field","slot":2,"role":null},"view":$VIEW,""" +
            """"ui":${StateJson.write(filled)},"elements":[]}""",
    )

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private companion object {
        const val SETTINGS = """{"screen":"settings","slot":null,"role":null}"""
        const val FIELD_1 = """{"screen":"field","slot":1,"role":null}"""
        const val VIEW = """{"filter":null,"folded":[],"stripScroll":0}"""
        const val NO_ROLE = """{"screen":"pickValue","slot":1,"role":null}"""
    }
}

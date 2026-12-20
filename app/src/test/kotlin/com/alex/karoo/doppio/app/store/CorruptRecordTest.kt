package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** A record that cannot be decoded: one copy, one line, defaults, nothing else touched. */
class CorruptRecordTest {
    @get:Rule
    val log = StoreLog()

    private val whole = mapOf(
        "schema" to 7,
        "field.1" to """{ "main" : "SPEED" }""",
        "style" to """{ "layout" : "header" }""",
        "app" to """{ "language" : "de" }""",
        "state" to """{ "introDone" : true, "whatsNewSeen" : "1.0.0" }""",
    )

    @Test
    fun theTextIsCopiedOnceAndTheRecordReadsAsDefaults() {
        val kv = file("style" to BAD)
        val store = load(kv)
        assertEquals(whole + mapOf("style" to BAD, "style.bad" to BAD), kv.values)
        assertEquals(listOf("W store.bad key=style"), log.lines)
        assertEquals(StyleSettings(), store.style.value)
        assertEquals(FieldConfig(main = ValueId("SPEED")), store.field(Slot(1)).value)
        assertEquals(AppSettings(language = Lang("de")), store.app.value)
        assertEquals(AppState(introDone = true, whatsNewSeen = "1.0.0"), store.state.value)
    }

    /** The step to schema 7 writes a style; over a corrupt one it would cost the rider the copy. */
    @Test
    fun aCorruptStyleOfAnOlderSchemaIsCopiedAsItWas() {
        val zone = """{"main":"SPEED","second":"HR_ZONE","zoneDetail":"tenths"}"""
        val kv = file("schema" to 6, "field.1" to zone, "style" to BAD)
        assertEquals(StyleSettings(), load(kv).style.value)
        assertEquals(BAD, kv.values["style"])
        assertEquals(BAD, kv.values["style.bad"])
        assertEquals("""{"main":"SPEED","second":"HR_ZONE"}""", kv.values["field.1"])
        assertEquals(listOf("W store.bad key=style"), log.lines)
    }

    @Test
    fun eachRecordFallsBackOnItsOwn() {
        val kv = file("field.1" to "", "field.2" to "7", "app" to BAD)
        val store = load(kv)
        assertEquals(
            listOf("field.1", "field.2", "app").map { "W store.bad key=$it" },
            log.lines,
        )
        assertEquals("", kv.values["field.1.bad"])
        assertEquals("7", kv.values["field.2.bad"])
        assertEquals(BAD, kv.values["app.bad"])
        assertEquals(List(Blends.COUNT) { FieldConfig() }, store.fields.value)
        assertEquals(AppSettings(), store.app.value)
        assertEquals(Layout.HEADER, store.style.value.layout)
    }

    @Test
    fun aSecondLoadMakesNoCopyAndNoLine() {
        val kv = file("style" to BAD)
        load(kv)
        val (values, writes) = kv.values to kv.writes.size
        log.clear()
        assertEquals(StyleSettings(), load(kv).style.value)
        assertEquals(values, kv.values)
        assertEquals(writes, kv.writes.size)
        assertEquals(emptyList<String>(), log.lines)
    }

    @Test
    fun aNewerCorruptTextReplacesTheCopy() {
        val kv = file("style" to "{ newer", "style.bad" to BAD)
        load(kv)
        assertEquals("{ newer", kv.values["style.bad"])
        assertEquals(listOf("W store.bad key=style"), log.lines)
    }

    @Test
    fun anEditReplacesTheCorruptTextAndLeavesTheCopy() {
        val kv = file("style" to BAD)
        load(kv).edit { style { it.copy(secondarySize = SecondarySize.PLUS_1) } }
        assertEquals("""{"secondarySize":"plus_1"}""", kv.values["style"])
        assertEquals(BAD, kv.values["style.bad"])
        log.clear()
        assertEquals(StyleSettings(secondarySize = SecondarySize.PLUS_1), load(kv).style.value)
        assertEquals(emptyList<String>(), log.lines)
    }

    @Test
    fun aCorruptStateStartsTheFirstRunAgainWithoutABadge() {
        val kv = file("state" to BAD)
        assertEquals(AppState(whatsNewSeen = "1.1.0"), load(kv, "1.1.0").state.value)
        assertEquals(BAD, kv.values["state.bad"])
        assertEquals("""{"whatsNewSeen":"1.1.0"}""", kv.values["state"])
    }

    @Test
    fun noStoredTextIsLogged() {
        load(file("field.1" to "{\"main\":\"SECRET", "style" to BAD))
        assertEquals(listOf("W store.bad key=field.1", "W store.bad key=style"), log.lines)
    }

    @Test
    fun aWrongJsonTypeIsNotCorrupt() {
        val kv = file("style" to """{"secondarySize":"4","layout":9}""")
        assertEquals(StyleSettings(), load(kv).style.value)
        assertEquals(emptyList<String>(), log.lines)
        assertEquals(setOf("schema", "field.1", "style", "app", "state"), kv.keys())
    }

    /** A whole file with [records] in the place of its own. */
    private fun file(vararg records: Pair<String, Any>) =
        MemoryKeyValue(*(whole + records).toList().toTypedArray())

    private fun load(kv: MemoryKeyValue, newestRelease: String = "1.0.0") =
        ConfigStore(kv, newestRelease).apply { fields }

    private companion object {
        const val BAD = "{\"layout\":"
    }
}

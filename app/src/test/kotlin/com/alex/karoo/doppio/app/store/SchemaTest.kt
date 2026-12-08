package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.StyleSettings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The number of the stored layout: written when absent or lower, never lowered. */
class SchemaTest {
    @get:Rule
    val log = StoreLog()

    @Test
    fun anAbsentSchemaReadsAsOneAndIsWritten() {
        val kv = MemoryKeyValue("style" to """{"layout":"header"}""", STATE)
        assertEquals(Layout.HEADER, ConfigStore(kv, "1.0.0").style.value.layout)
        assertEquals(3, kv.int("schema"))
        assertEquals(emptyList<String>(), log.lines)
    }

    @Test
    fun aLowerSchemaIsRaised() {
        val kv = MemoryKeyValue("schema" to 0, STATE)
        ConfigStore(kv, "1.0.0").style
        assertEquals(3, kv.int("schema"))
    }

    @Test
    fun aSchemaStoredAsTextReadsAsAbsent() {
        val kv = MemoryKeyValue("schema" to "3", STATE)
        ConfigStore(kv, "1.0.0").style
        assertEquals(3, kv.int("schema"))
        assertEquals(emptyList<String>(), log.lines)
    }

    @Test
    fun thisBuildsSchemaIsNotWrittenAgain() {
        val kv = MemoryKeyValue("schema" to 3, STATE)
        ConfigStore(kv, "1.0.0").style
        assertEquals(emptyList<Any>(), kv.writes)
    }

    @Test
    fun aNewerSchemaIsReadAndNeverWritten() {
        val kv = MemoryKeyValue("schema" to 5, "style" to """{"layout":"header"}""")
        val before = kv.values
        val store = ConfigStore(kv, "1.0.0")
        assertEquals(StyleSettings(Layout.HEADER), store.style.value)
        // The what's-new rule holds in memory, so there is no badge either.
        assertEquals(AppState(whatsNewSeen = "1.0.0"), store.state.value)
        store.edit { app { it.copy(dataIcons = false) } }
        assertEquals(AppSettings(dataIcons = false), store.app.value)
        assertEquals(before, kv.values)
        assertEquals(emptyList<Any>(), kv.writes)
        assertEquals(listOf("W store.newer schema=5"), log.lines)
    }

    @Test
    fun aCorruptRecordOfANewerSchemaGetsItsLineAndNoCopy() {
        val kv = MemoryKeyValue("schema" to 4, "style" to "{")
        val store = ConfigStore(kv, "1.0.0")
        assertEquals(StyleSettings(), store.style.value)
        assertEquals(emptyList<Any>(), kv.writes)
        assertEquals(listOf("W store.newer schema=4", "W store.bad key=style"), log.lines)
    }

    private companion object {
        val STATE = "state" to """{"whatsNewSeen":"1.0.0"}"""
    }
}

package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.withOwn
import com.alex.karoo.doppio.app.core.store.KeyValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
        assertEquals(7, kv.int("schema"))
        assertEquals(emptyList<String>(), log.lines)
    }

    @Test
    fun aLowerSchemaIsRaised() {
        val kv = MemoryKeyValue("schema" to 0, STATE)
        ConfigStore(kv, "1.0.0").style
        assertEquals(7, kv.int("schema"))
    }

    @Test
    fun aSchemaStoredAsTextReadsAsAbsent() {
        val kv = MemoryKeyValue("schema" to "7", STATE)
        ConfigStore(kv, "1.0.0").style
        assertEquals(7, kv.int("schema"))
        assertEquals(emptyList<String>(), log.lines)
    }

    @Test
    fun thisBuildsSchemaIsNotWrittenAgain() {
        val kv = MemoryKeyValue("schema" to 7, STATE)
        ConfigStore(kv, "1.0.0").style
        assertEquals(emptyList<Any>(), kv.writes)
    }

    @Test
    fun aNewerSchemaIsReadAndNeverWritten() {
        val kv = MemoryKeyValue("schema" to 8, "style" to """{"layout":"header"}""")
        val before = kv.values
        val store = ConfigStore(kv, "1.0.0")
        assertEquals(StyleSettings(Layout.HEADER), store.style.value)
        // The what's-new rule holds in memory, so there is no badge either.
        assertEquals(AppState(whatsNewSeen = "1.0.0"), store.state.value)
        store.edit { app { it.copy(dataIcons = false) } }
        assertEquals(AppSettings(dataIcons = false), store.app.value)
        assertEquals(before, kv.values)
        assertEquals(emptyList<Any>(), kv.writes)
        assertEquals(listOf("W store.newer schema=8"), log.lines)
    }

    @Test
    fun aCorruptRecordOfANewerSchemaGetsItsLineAndNoCopy() {
        val kv = MemoryKeyValue("schema" to 8, "style" to "{")
        val store = ConfigStore(kv, "1.0.0")
        assertEquals(StyleSettings(), store.style.value)
        assertEquals(emptyList<Any>(), kv.writes)
        assertEquals(listOf("W store.newer schema=8", "W store.bad key=style"), log.lines)
    }

    /**
     * Zone look (KE-206) on a new install: no step writes a style, so it starts as the bar, on the
     * first start and on every later one.
     */
    @Test
    fun aNewInstallStoresNoStyleAndHasTheZoneBar() {
        val kv = MemoryKeyValue()
        repeat(2) {
            assertEquals(ZoneLook.BAR, ConfigStore(kv, "1.0.0").style.value.zoneLook)
            assertEquals(setOf("schema", "state"), kv.keys())
        }
    }

    /**
     * The process dies between the steps of a file of 1.0.0 and the write of the new number. The
     * next start runs them all again and reads the same: a Blend that kept its text keeps it.
     */
    @Test
    fun aStartThatDiesBeforeTheNumberIsWrittenChangesNothing() {
        val zone = """"main":"HEART_RATE","second":"HR_ZONE""""
        val stored = listOf(
            "schema" to 4, STATE, "field.1" to "{$zone}",
            "field.2" to """{$zone,"style":{"zoneMeter":false}}""",
            "field.3" to """{"main":"POWER","second":"POWER_ZONE"}""",
            "style" to """{"layout":"header","zoneMeter":true}""",
        )
        fun looks(store: ConfigStore) = store.fields.value.take(3)
            .map { store.style.value.withOwn(it.style).zoneLook }
        val kv = MemoryKeyValue(*stored.toTypedArray())
        val dying = object : KeyValue by kv {
            override fun write(changes: Map<String, Any?>) {
                check("schema" !in changes) { "the process is dead" }
                kv.write(changes)
            }
        }
        assertThrows(IllegalStateException::class.java) { ConfigStore(dying, "1.0.0").style }
        assertEquals(4, kv.int("schema"))

        val again = ConfigStore(kv, "1.0.0")
        assertEquals(7, run { again.style; kv.int("schema") })
        assertEquals(listOf(ZoneLook.BAR, ZoneLook.TEXT, ZoneLook.BAR), looks(again))
        val whole = MemoryKeyValue(*stored.toTypedArray())
        assertEquals(looks(ConfigStore(whole, "1.0.0")), looks(again))
        assertEquals(whole.values, kv.values)
    }

    private companion object {
        val STATE = "state" to """{"whatsNewSeen":"1.0.0"}"""
    }
}

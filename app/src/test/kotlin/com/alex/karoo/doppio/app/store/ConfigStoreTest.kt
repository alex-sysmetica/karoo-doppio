package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.store.KeyValue
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** One writer at a time, memory first, and one first read. */
@OptIn(ExperimentalCoroutinesApi::class)
class ConfigStoreTest {
    @get:Rule
    val log = StoreLog()

    // Two threads.

    @Test
    fun noUpdateIsLostBetweenTwoThreads() {
        val kv = MemoryKeyValue("state" to """{"whatsNewSeen":"0"}""")
        val store = ConfigStore(kv, RELEASE)
        val rounds = 2_000
        onTwoThreads { thread ->
            repeat(rounds) { i ->
                store.edit {
                    // Both threads count in one key, and each has a Blend of its own.
                    state { it.copy(whatsNewSeen = "${it.whatsNewSeen!!.toInt() + 1}") }
                    field(Slot(thread + 1)) { FieldConfig(main = ValueId("V$i")) }
                }
            }
        }
        val last = FieldConfig(main = ValueId("V${rounds - 1}"))
        for (read in listOf(store, ConfigStore(kv, RELEASE))) {
            assertEquals("${2 * rounds}", read.state.value.whatsNewSeen)
            assertEquals(listOf(last, last), read.fields.value.take(2))
            assertEquals(last, read.field(Slot(1)).value)
            assertEquals(last, read.field(Slot(2)).value)
        }
    }

    @Test
    fun twoFirstReadersRunTheFirstReadOnce() {
        repeat(200) {
            log.clear()
            val kv = MemoryKeyValue("style" to "{")
            val store = ConfigStore(kv, RELEASE)
            onTwoThreads { thread ->
                if (thread == 0) store.style.value else store.edit { app { it } }
            }
            assertEquals(1, kv.writes.size)
            assertEquals(listOf("W store.bad key=style"), log.lines)
        }
    }

    @Test
    fun theFileIsReadAndWrittenUnderTheLock() {
        val file = MemoryKeyValue("style" to "{")
        val reads = mutableListOf<Boolean>()
        val writes = mutableListOf<Boolean>()
        lateinit var store: ConfigStore
        val kv = object : KeyValue by file {
            override fun string(key: String): String? {
                reads += Thread.holdsLock(store)
                return file.string(key)
            }

            override fun int(key: String): Int? {
                reads += Thread.holdsLock(store)
                return file.int(key)
            }

            override fun write(changes: Map<String, Any?>) {
                writes += Thread.holdsLock(store)
                file.write(changes)
            }
        }
        store = ConfigStore(kv, RELEASE)
        store.style
        store.edit { style { it.copy(headerLapAvgBar = false) } }
        assertEquals(setOf(true), reads.toSet())
        // The first read's own write, and the edit's.
        assertEquals(listOf(true, true), writes)
    }

    // The first read.

    @Test
    fun buildingTheStoreReadsNothing() {
        val reads = AtomicInteger()
        val kv = object : KeyValue {
            override fun string(key: String): String? = null.also { reads.incrementAndGet() }
            override fun int(key: String): Int? = null.also { reads.incrementAndGet() }
            override fun keys(): Set<String> = emptySet<String>().also { reads.incrementAndGet() }
            override fun write(changes: Map<String, Any?>) = Unit
        }
        val store = ConfigStore(kv, RELEASE)
        assertEquals(0, reads.get())
        store.field(Slot(1))
        assertTrue(reads.get() > 0)
    }

    @Test
    fun aColdReadGivesTheStoredRecords() {
        val kv = MemoryKeyValue(
            "schema" to 7,
            "field.7" to """{"main":"SPEED","second":"CADENCE"}""",
            "style" to """{"layout":"header","lapAvgBar":true}""",
            "app" to """{"language":"pl"}""",
            "state" to """{"introDone":true,"whatsNewSeen":"0.9.0"}""",
        )
        val pair = FieldConfig(ValueId("SPEED"), ValueId("CADENCE"))
        val store = ConfigStore(kv, RELEASE)
        assertEquals(pair, store.field(Slot(7)).value)
        assertEquals(pair, store.fields.value[6])
        assertEquals(15, store.fields.value.size)
        assertEquals(FieldConfig(), store.field(Slot(15)).value)
        assertEquals(StyleSettings(Layout.HEADER, lapAvgBar = true), store.style.value)
        assertEquals(Lang("pl"), store.app.value.language)
        assertTrue(store.state.value.introDone)
    }

    @Test
    fun aStoredColourIsCheckedAgainstTheTableOfThisBuild() {
        for (row in ColourTableGen.rows) {
            val kv = MemoryKeyValue("style" to """{"colour":"${row.id.value}"}""")
            assertEquals(row.id, ConfigStore(kv, RELEASE).style.value.colour)
        }
        val kv = MemoryKeyValue("schema" to 7, "style" to """{"colour":"oat_milk"}""")
        assertEquals(StyleSettings(), ConfigStore(kv, RELEASE).style.value)
    }

    // Edits.

    @Test
    fun anEditReachesTheFlowsAndTheFile() {
        val kv = MemoryKeyValue()
        val store = ConfigStore(kv, RELEASE)
        store.edit {
            field(Slot(2)) { it.copy(main = ValueId("SPEED")) }
            style { it.copy(zoneTint = ZoneTint.FOLLOW_HIGHLIGHT) }
            app { it.copy(language = Lang("ja")) }
            state { it.copy(kitSeen = true) }
        }
        for (read in listOf(store, ConfigStore(kv, RELEASE))) {
            assertEquals(FieldConfig(main = ValueId("SPEED")), read.field(Slot(2)).value)
            assertEquals(ZoneTint.FOLLOW_HIGHLIGHT, read.style.value.zoneTint)
            assertEquals(Lang("ja"), read.app.value.language)
            assertTrue(read.state.value.kitSeen)
        }
    }

    /** The setup's bold picks are stored: a new store on the same file, as after a restart. */
    @Test
    fun theBoldPicksSurviveARestart() {
        val kv = MemoryKeyValue()
        ConfigStore(kv, RELEASE).edit {
            style { it.copy(mainBold = Bold.PLUS_3, secondBold = Bold.PLUS_1) }
        }
        assertEquals("""{"mainBold":"plus_3","secondBold":"plus_1"}""", kv.values["style"])
        val restarted = ConfigStore(kv, RELEASE).style.value
        assertEquals(Bold.PLUS_3 to Bold.PLUS_1, restarted.mainBold to restarted.secondBold)
    }

    @Test
    fun theSecondCallOfABlockSeesTheFirst() {
        val store = ConfigStore(MemoryKeyValue(), RELEASE)
        store.edit {
            style { it.copy(secondarySize = SecondarySize.PLUS_1) }
            style { it.copy(secondarySize = SecondarySize.entries[it.secondarySize.ordinal + 1]) }
        }
        assertEquals(SecondarySize.PLUS_2, store.style.value.secondarySize)
    }

    @Test
    fun oneEditIsOneWriteOfTheRecordsItChanged() {
        val kv = MemoryKeyValue()
        val store = ConfigStore(kv, RELEASE)
        store.style
        val before = kv.writes.size
        store.edit {
            field(Slot(1)) { it.copy(main = ValueId("SPEED")) }
            style { it }
            app { it.copy(dataIcons = false) }
        }
        assertEquals(
            listOf(mapOf("field.1" to """{"main":"SPEED"}""", "app" to """{"dataIcons":false}""")),
            kv.writes.drop(before),
        )
    }

    @Test
    fun anEditThatChangesNothingWritesNothing() {
        val kv = MemoryKeyValue()
        val store = ConfigStore(kv, RELEASE)
        store.style
        val before = kv.writes.size
        store.edit { style { it.copy(layout = Layout.BASELINE) } }
        assertEquals(before, kv.writes.size)
    }

    @Test
    fun anUnknownKeySurvivesAnEdit() {
        val kv = MemoryKeyValue("schema" to 7, "style" to """{"colourMode":"custom"}""")
        ConfigStore(kv, RELEASE).edit { style { it.copy(headerLapAvgBar = false) } }
        assertEquals("""{"colourMode":"custom","headerLapAvgBar":false}""", kv.values["style"])
    }

    @Test
    fun theMemoryIsWrittenBeforeTheFile() {
        val memory = MemoryKeyValue()
        val seen = mutableListOf<Layout>()
        lateinit var store: ConfigStore
        val kv = object : KeyValue by memory {
            override fun write(changes: Map<String, Any?>) {
                if ("style" in changes) seen += store.style.value.layout
                memory.write(changes)
            }
        }
        store = ConfigStore(kv, RELEASE)
        store.edit { style { it.copy(layout = Layout.HEADER) } }
        assertEquals(listOf(Layout.HEADER), seen)
    }

    @Test
    fun aBlockThatThrowsChangesNothing() {
        val kv = MemoryKeyValue()
        val store = ConfigStore(kv, RELEASE)
        val (fields, writes) = store.fields.value to kv.writes
        assertThrows(IllegalStateException::class.java) {
            store.edit {
                field(Slot(1)) { it.copy(main = ValueId("SPEED")) }
                error("the block failed")
            }
        }
        assertEquals(fields, store.fields.value)
        assertEquals(writes, kv.writes)
    }

    // What emits.

    @Test
    fun aWriteToOneBlendMakesNoOtherBlendEmit() = runTest {
        val store = ConfigStore(MemoryKeyValue(), RELEASE)
        val first = collected(store.field(Slot(1)))
        val third = collected(store.field(Slot(3)))
        store.edit { field(Slot(3)) { it.copy(main = ValueId("SPEED")) } }
        assertEquals(listOf(FieldConfig()), first)
        assertEquals(listOf(FieldConfig(), FieldConfig(main = ValueId("SPEED"))), third)
    }

    @Test
    fun aFlowEmitsOnlyWhenItsPartChanged() = runTest {
        val store = ConfigStore(MemoryKeyValue(), RELEASE)
        val all = listOf(store.fields, store.style, store.app, store.state).map { collected(it) }
        store.edit { style { it.copy(headerLapAvgBar = false) } }
        store.edit { field(Slot(1)) { it } }
        assertEquals(listOf(1, 2, 1, 1), all.map { it.size })
    }

    @Test
    fun anEditOfACollectorThatRunsInPlaceIsKept() = runTest {
        val kv = MemoryKeyValue()
        val store = ConfigStore(kv, RELEASE)
        backgroundScope.launch(Dispatchers.Unconfined) {
            store.style.collect { style ->
                if (style.secondarySize != SecondarySize.PLUS_1) return@collect
                store.edit {
                    style { it.copy(secondarySize = SecondarySize.PLUS_2) }
                    state { it.copy(seenOnRide = true) }
                }
            }
        }
        store.edit {
            style { it.copy(secondarySize = SecondarySize.PLUS_1) }
            state { it.copy(introDone = true) }
        }
        for (read in listOf(store, ConfigStore(kv, RELEASE))) {
            assertEquals(SecondarySize.PLUS_2, read.style.value.secondarySize)
            assertTrue(read.state.value.introDone)
            assertTrue(read.state.value.seenOnRide)
        }
    }

    /** Every value [flow] emits from now on, in place. */
    private fun <T> TestScope.collected(flow: Flow<T>): List<T> {
        val values = mutableListOf<T>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            flow.collect { values += it }
        }
        return values
    }

    /** Runs [block] on two real threads, started together, and rethrows what one threw. */
    private fun onTwoThreads(block: (Int) -> Unit) {
        val start = CyclicBarrier(2)
        val failure = AtomicReference<Throwable>()
        val threads = List(2) { thread ->
            Thread {
                start.await()
                runCatching { block(thread) }.onFailure(failure::set)
            }
        }
        threads.forEach(Thread::start)
        threads.forEach(Thread::join)
        failure.get()?.let { throw it }
    }

    private companion object {
        const val RELEASE = "1.0.0"
    }
}

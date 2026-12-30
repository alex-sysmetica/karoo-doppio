package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.store.KeyValue
import com.alex.karoo.doppio.app.core.values.derived.ClimbStart
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The ride memory over a process restart. */
class RuntimeStoreTest {
    @get:Rule
    val log = StoreLog()

    private val memory = RideMemory(batteryPct = 92.0, rideTimeMs = 60_000, wallMs = 1_000_000)

    @Test
    fun theMemorySurvivesARestart() {
        val kv = MemoryKeyValue()
        RuntimeStore(kv).setRide(memory)
        assertEquals(memory, RuntimeStore(kv).ride.value)
    }

    /** A no to a capture (KE-216) is kept until the yes, which leaves nothing in the file. */
    @Test
    fun aNoToACaptureSurvivesARestartUntilTheYes() {
        val kv = MemoryKeyValue()
        assertFalse(RuntimeStore(kv).captureDeclined.value)
        RuntimeStore(kv).setCaptureDeclined(true)
        val next = RuntimeStore(kv)
        assertTrue(next.captureDeclined.value)
        next.setCaptureDeclined(false)
        assertFalse(next.captureDeclined.value)
        assertFalse(RuntimeStore(kv).captureDeclined.value)
        assertEquals(emptySet<String>(), kv.keys())
    }

    /** A restart on a climb goes on with its average (KE-233). The end of the ride clears it. */
    @Test
    fun theStartOfAClimbSurvivesARestartUntilTheRideEnds() {
        val kv = MemoryKeyValue()
        val start = ClimbStart(distanceM = 40_008.5, movingMs = 7_203_000)
        assertNull(RuntimeStore(kv).climb)
        RuntimeStore(kv).setClimb(start)
        val next = RuntimeStore(kv)
        assertEquals(start, next.climb)
        next.setClimb(null)
        assertNull(next.climb)
        assertNull(RuntimeStore(kv).climb)
        assertEquals(emptySet<String>(), kv.keys())
    }

    @Test
    fun theSameMemoryAgainSurvivesARestartToo() {
        val kv = MemoryKeyValue()
        val store = RuntimeStore(kv)
        repeat(2) { store.setRide(memory) }
        assertEquals(memory, RuntimeStore(kv).ride.value)
    }

    @Test
    fun setRideWritesTheMemoryBeforeTheFile() {
        val file = MemoryKeyValue()
        val seen = mutableListOf<RideMemory?>()
        lateinit var store: RuntimeStore
        val kv = object : KeyValue by file {
            override fun write(changes: Map<String, Any?>) {
                seen += store.ride.value
                file.write(changes)
            }
        }
        store = RuntimeStore(kv)
        store.setRide(memory)
        store.setRide(null)
        assertEquals(listOf(memory, null), seen)
    }

    @Test
    fun theFileIsReadAndWrittenUnderTheLock() {
        val file = MemoryKeyValue("ride" to RIDE)
        val locked = mutableListOf<Boolean>()
        lateinit var store: RuntimeStore
        val kv = object : KeyValue by file {
            override fun string(key: String): String? {
                locked += Thread.holdsLock(store)
                return file.string(key)
            }

            override fun write(changes: Map<String, Any?>) {
                locked += Thread.holdsLock(store)
                file.write(changes)
            }
        }
        store = RuntimeStore(kv)
        store.ride
        store.setRide(null)
        assertEquals(listOf(true, true), locked)
    }

    @Test
    fun aMemorySetByACollectorThatRunsInPlaceIsKept() = runTest {
        val kv = MemoryKeyValue("ride" to RIDE.replace("}", ""","since":"start"}"""))
        val store = RuntimeStore(kv)
        val outer = memory.copy(batteryPct = 90.0, wallMs = 1_060_000)
        val next = memory.copy(batteryPct = 91.0)
        setOnEmit(outer, next, store)
        store.setRide(outer)
        for (read in listOf(store, RuntimeStore(kv))) assertEquals(next, read.ride.value)
        assertEquals(
            RIDE.replace("92.0", "91.0").replace("}", ""","since":"start"}"""),
            kv.values["ride"],
        )
    }

    @Test
    fun aRemovalByACollectorThatRunsInPlaceIsKept() = runTest {
        val kv = MemoryKeyValue("ride" to RIDE, "same" to "kept")
        val store = RuntimeStore(kv)
        val outer = memory.copy(batteryPct = 90.0)
        setOnEmit(outer, null, store)
        store.setRide(outer)
        for (read in listOf(store, RuntimeStore(kv))) assertNull(read.ride.value)
        assertEquals(mapOf("same" to "kept"), kv.values)
    }

    @Test
    fun setRideNullRemovesTheKey() {
        val kv = MemoryKeyValue("ride" to RIDE, "same" to "kept")
        val store = RuntimeStore(kv)
        store.setRide(null)
        assertNull(store.ride.value)
        assertEquals(mapOf("same" to "kept"), kv.values)
    }

    @Test
    fun anAbsentRideIsNoMemory() {
        val kv = MemoryKeyValue()
        assertNull(RuntimeStore(kv).ride.value)
        assertEquals(emptyList<Any>(), kv.writes)
        assertEquals(emptyList<String>(), log.lines)
    }

    @Test
    fun anUnreadableRideIsNoMemoryWithOneLineAndNoCopy() {
        val notFinite = listOf("NaN", "Infinity", "1e999").map { RIDE.replace("92.0", it) }
        val texts = listOf("{", "[]", """{"batteryPct":92.0}""", RIDE.replace("60000", "\"a\""))
        for (text in texts + notFinite) {
            log.clear()
            val kv = MemoryKeyValue("ride" to text)
            val store = RuntimeStore(kv)
            repeat(2) { assertNull(text, store.ride.value) }
            assertEquals(listOf("W store.bad key=ride"), log.lines)
            assertEquals(mapOf("ride" to text), kv.values)
        }
    }

    @Test
    fun theNextMemoryReplacesAnUnreadableOne() {
        val kv = MemoryKeyValue("ride" to """{"batteryPct":true,"since":"start"}""")
        RuntimeStore(kv).setRide(memory)
        assertEquals(mapOf("ride" to RIDE), kv.values)
    }

    @Test
    fun anUnknownKeySurvivesUntilTheMemoryIsRemoved() {
        val kv = MemoryKeyValue("ride" to RIDE.replace("}", ""","since":"start"}"""))
        val store = RuntimeStore(kv)
        store.setRide(memory.copy(batteryPct = 91.0))
        assertEquals(
            RIDE.replace("92.0", "91.0").replace("}", ""","since":"start"}"""),
            kv.values["ride"],
        )
        store.setRide(null)
        store.setRide(memory)
        assertEquals(RIDE, kv.values["ride"])
    }

    @Test
    fun buildingTheStoreReadsNothing() {
        val reads = AtomicInteger()
        val kv = object : KeyValue by MemoryKeyValue() {
            override fun string(key: String): String? = null.also { reads.incrementAndGet() }
        }
        val store = RuntimeStore(kv)
        assertEquals(0, reads.get())
        store.ride
        assertEquals(1, reads.get())
    }

    /** Sets [next] as soon as [store] emits [outer], in a collector that runs in place. */
    private fun TestScope.setOnEmit(outer: RideMemory, next: RideMemory?, store: RuntimeStore) {
        backgroundScope.launch(Dispatchers.Unconfined) {
            store.ride.collect { if (it == outer) store.setRide(next) }
        }
    }

    private companion object {
        const val RIDE = """{"batteryPct":92.0,"rideTimeMs":60000,"wallMs":1000000}"""
    }
}

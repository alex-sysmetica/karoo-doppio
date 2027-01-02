package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.store.KeyValue
import com.alex.karoo.doppio.app.core.values.derived.AirMemory
import com.alex.karoo.doppio.app.core.values.derived.AirSpan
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

    /** The air temperatures change all through a ride, and the file does not (KE-240). */
    @Test
    fun theAirIsWrittenWhenARestartWouldTellAndElseOnceAMinute() {
        val kv = MemoryKeyValue()
        val store = RuntimeStore(kv)
        fun writes(air: AirMemory?): Int {
            val before = kv.writes.size
            store.setAir(air)
            assertEquals(air, store.air)
            return kv.writes.size - before
        }
        val first = AirMemory(0, 1_000_000, 1, 0, distanceM = 0.0, distanceMs = 0, 12.0, 12.0)
        assertEquals("the first", 1, writes(first))
        val second = first.copy(wallMs = 1_001_000, distanceM = 7.0, stillMs = 1_000)
        assertEquals("a second later", 0, writes(second))
        assertEquals("the same again", 0, writes(second))
        val minute = second.copy(wallMs = 1_060_000, stillMs = 60_000)
        assertEquals("a minute later", 1, writes(minute))
        val all = AirSpan(12.0, 12.0, 12.0, 5_000)
        val counts = minute.copy(all = all)
        assertEquals("the first number", 1, writes(counts))
        val average = counts.copy(all = all.copy(average = 12.1, countedMs = 10_000))
        assertEquals("another average", 0, writes(average))
        val lowest = average.copy(all = average.all.copy(lowest = 11.0))
        assertEquals("a new lowest", 1, writes(lowest))
        val trimmed = lowest.copy(trimmed = all)
        assertEquals("the first number with the trim", 1, writes(trimmed))
        val highest = trimmed.copy(trimmed = all.copy(highest = 13.0))
        assertEquals("a new highest with it", 1, writes(highest))
        assertEquals("a new wait", 1, writes(highest.copy(stillMs = 0)))
        assertEquals(store.air, RuntimeStore(kv).air)
        assertEquals("the end of the ride", 1, writes(null))
        assertNull(RuntimeStore(kv).air)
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

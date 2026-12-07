package com.alex.karoo.doppio.app.values

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Hold
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import com.alex.karoo.doppio.app.core.values.derived.DerivedSdkIds
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import com.alex.karoo.doppio.app.karoo.FakeKarooLink
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.karoo.StreamHub
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import com.alex.karoo.doppio.app.store.RuntimeStore
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The readings of [ValueHub] over [FakeKarooLink], in virtual time: its clock is the test's. */
@OptIn(ExperimentalCoroutinesApi::class)
class ValueHubTest {
    private val link = FakeKarooLink()
    private val kv = MemoryKeyValue()
    private val runtime = RuntimeStore(kv)
    private val catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

    @Test
    fun theFirstReadingIsNoDataYet() = runTest {
        val hub = hub()
        assertEquals(listOf(NOT_YET), watch(hub, ValueIds.SPEED))
        assertEquals(listOf(NOT_YET), watch(hub, ValueIds.DOPPIO_TO_POI))
        assertEquals(listOf(NOT_YET), watch(hub, ValueId("NOT_A_VALUE")))
        advanceTimeBy(600_000)
        assertEquals(listOf(NOT_YET), watch(hub, ValueIds.SPEED))
    }

    /** SPEED is a live reading: its gap is held for a minute from its first sample, then ends. */
    @Test
    fun aLiveReadingIsHeldThenStopsAtTheDeadline() = runTest {
        val seen = watch(hub(), ValueIds.SPEED)
        send(ValueIds.SPEED, 7.0)
        assertEquals(Reading.Live(7.0), seen.last())

        advanceTimeBy(1_000)
        sendState(ValueIds.SPEED, StreamSample.Searching)
        val until = 1_000 + Hold.HOLD_MS
        assertEquals(Reading.Held(Reading.Live(7.0), Reading.Searching, until), seen.last())

        // A later sample inside the gap changes what the stream says, not the deadline.
        advanceTimeBy(30_000)
        sendState(ValueIds.SPEED, StreamSample.Idle)
        assertEquals(Reading.Held(Reading.Live(7.0), IDLE, until), seen.last())

        advanceTimeBy(until - testScheduler.currentTime - 1)
        runCurrent()
        assertEquals(Reading.Held(Reading.Live(7.0), IDLE, until), seen.last())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(Reading.Stopped(IDLE), seen.last())

        send(ValueIds.SPEED, 8.0)
        assertEquals(Reading.Live(8.0), seen.last())
    }

    @Test
    fun aPairReadsItsSecondKeyAsTheTotal() = runTest {
        val seen = watch(hub(), ValueIds.WORKOUT_INTERVAL_COUNT)
        val pair = row(ValueIds.WORKOUT_INTERVAL_COUNT).source as SourceDef.StreamPair
        link.send(pair.typeId, point(pair.aId to 3.0, pair.bId to 8.0))
        runCurrent()
        assertEquals(Reading.Live(3.0, extra = 8.0), seen.last())

        // Without the total it is a point without the key. The value keeps its last number.
        link.send(pair.typeId, point(pair.aId to 4.0))
        runCurrent()
        assertEquals(
            Reading.Held(Reading.Live(3.0, 8.0), Reading.NoData(Why.NO_KEY), null),
            seen.last(),
        )
    }

    /** AVERAGE SPEED LAST LAP: nothing before lap 2, and only what the stream says from then. */
    @Test
    fun aLastLapValueHasNoDataBeforeLapTwo() = runTest {
        val seen = watch(hub(), ValueIds.AVERAGE_SPEED_LAST_LAP)
        assertEquals(listOf(NOT_YET, NO_LAP_YET), seen)

        send(ValueIds.AVERAGE_SPEED_LAST_LAP, 9.0)
        send(ValueIds.LAP_NUMBER, 1.0)
        assertEquals(NO_LAP_YET, seen.last())

        send(ValueIds.LAP_NUMBER, 2.0)
        assertEquals(Reading.Live(9.0), seen.last())

        // A lap stream without a number keeps the gate open.
        sendState(ValueIds.LAP_NUMBER, StreamSample.Searching)
        send(ValueIds.AVERAGE_SPEED_LAST_LAP, 8.5)
        assertEquals(Reading.Live(8.5), seen.last())

        link.ride.value = RidePhase.RECORDING
        runCurrent()
        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertEquals(NO_LAP_YET, seen.last())
    }

    /** Before lap 2 the samples do not count: the value has had no number this ride. */
    @Test
    fun theSamplesBeforeLapTwoDoNotCount() = runTest {
        val seen = watch(hub(), ValueIds.AVERAGE_SPEED_LAST_LAP)
        send(ValueIds.LAP_NUMBER, 1.0)
        send(ValueIds.AVERAGE_SPEED_LAST_LAP, 0.0)
        sendState(ValueIds.AVERAGE_SPEED_LAST_LAP, StreamSample.Idle)
        send(ValueIds.LAP_NUMBER, 2.0)

        assertEquals(IDLE, seen.last())
    }

    /** AVERAGE SPEED keeps its last number for the ride, whatever ends its data. */
    @Test
    fun aKeptValueIsHeldWithNoDeadlineUntilTheRideGoesIdle() = runTest {
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.AVERAGE_SPEED)
        send(ValueIds.AVERAGE_SPEED, 7.0)
        sendState(ValueIds.AVERAGE_SPEED, StreamSample.Idle)
        val kept = Reading.Held(Reading.Live(7.0), IDLE, null)
        assertEquals(kept, seen.last())

        sendState(ValueIds.AVERAGE_SPEED, StreamSample.NotAvailable)
        advanceTimeBy(3_600_000)
        runCurrent()
        assertEquals(Reading.Held(Reading.Live(7.0), Reading.NoSensor, null), seen.last())

        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertEquals(Reading.NoSensor, seen.last())
    }

    /** A live reading that stopped had a number this ride; after the ride it never had one. */
    @Test
    fun theRideGoingIdleEndsWhatALiveReadingRemembers() = runTest {
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.SPEED)
        send(ValueIds.SPEED, 7.0)
        sendState(ValueIds.SPEED, StreamSample.Searching)
        advanceTimeBy(Hold.HOLD_MS + 1)
        assertEquals(Reading.Stopped(Reading.Searching), seen.last())

        link.ride.value = RidePhase.PAUSED
        runCurrent()
        assertEquals(Reading.Stopped(Reading.Searching), seen.last())
        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertEquals(Reading.Searching, seen.last())
    }

    /** TO POI: 12.6 km to the next POI, then its input drops, then the rider leaves the route. */
    @Test
    fun aDerivedValueKeepsItsNumberWhileAnInputDropsAndPassesItsOwnReasons() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(12_600.0), seen.last())

        link.send(DESTINATION.typeId, StreamSample.Searching)
        runCurrent()
        val kept = Reading.Held(Reading.Live(12_600.0), Reading.Searching, null)
        assertEquals(kept, seen.last())
        advanceTimeBy(3_600_000)
        assertEquals(kept, seen.last())

        link.send(DESTINATION.typeId, destination(59_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(11_600.0), seen.last())

        // Off the route: the calculation's own reason, from live inputs, with no last number.
        link.send(DESTINATION.typeId, destination(59_000.0, onRoute = 0.0))
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
        link.send(DESTINATION.typeId, StreamSample.Searching)
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
    }

    @Test
    fun aDerivedValueForgetsItsNumberWhenTheRideGoesIdle() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        link.send(DESTINATION.typeId, StreamSample.Idle)
        runCurrent()
        assertEquals(Reading.Held(Reading.Live(12_600.0), IDLE, null), seen.last())

        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
    }

    /** CLIMB HEIGHT and TIME TO TOP between two climbs keep the last climb's, for now. */
    @Test
    fun anIdleClimbStreamKeepsTheLastClimbsNumbers() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val height = watch(hub, ValueIds.DOPPIO_CLIMB_HEIGHT)
        val toTop = watch(hub, ValueIds.DOPPIO_TIME_TO_TOP)
        link.send(DerivedSdkIds.TYPE_CLIMB, point(DerivedSdkIds.FIELD_CLIMB_ELEVATION to 120.0))
        send(ValueIds.DISTANCE_TO_TOP, 2_400.0)
        send(ValueIds.AVERAGE_SPEED, 8.0)
        assertEquals(Reading.Live(120.0), height.last())
        assertEquals(Reading.Live(300_000.0), toTop.last())

        link.send(DerivedSdkIds.TYPE_CLIMB, StreamSample.Idle)
        sendState(ValueIds.DISTANCE_TO_TOP, StreamSample.Idle)
        assertEquals(Reading.Held(Reading.Live(120.0), IDLE, null), height.last())
        assertEquals(Reading.Held(Reading.Live(300_000.0), IDLE, null), toTop.last())
        advanceTimeBy(600_000)
        assertEquals(Reading.Held(Reading.Live(120.0), IDLE, null), height.last())

        // A point of zeros off a climb is shown as it is sent.
        link.send(DerivedSdkIds.TYPE_CLIMB, point(DerivedSdkIds.FIELD_CLIMB_ELEVATION to 0.0))
        send(ValueIds.DISTANCE_TO_TOP, 0.0)
        assertEquals(Reading.Live(0.0), height.last())
        assertEquals(Reading.Live(0.0), toTop.last())
    }

    /**
     * A POI and a climb value that never had a number, with an input that does not stream. The
     * ride's navigation decides: without a route, the input's own reading (it draws `No Route`);
     * with a route, what the calculation says (`--`).
     */
    @Test
    fun beforeItsFirstNumberTheNavigationDecides() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val toPoi = watch(hub, ValueIds.DOPPIO_TO_POI)
        val etaAtPoi = watch(hub, ValueIds.DOPPIO_ETA_AT_POI)
        val gradeToTop = watch(hub, ValueIds.DOPPIO_GRADE_TO_TOP)
        link.send(DESTINATION.typeId, StreamSample.Idle)
        sendState(ValueIds.AVERAGE_SPEED, StreamSample.Searching)
        send(ValueIds.CLOCK_TIME, 61_200_000.0)
        sendState(ValueIds.DISTANCE_TO_TOP, StreamSample.Idle)
        sendState(ValueIds.ELEVATION_TO_TOP, StreamSample.Idle)

        // Without a route or a destination.
        assertEquals(IDLE, toPoi.last())
        assertEquals(IDLE, etaAtPoi.last())
        assertEquals(IDLE, gradeToTop.last())

        // On a loaded route.
        link.nav.value = ROUTE
        runCurrent()
        assertEquals(NO_POI_AHEAD, toPoi.last())
        assertEquals(NO_POI_AHEAD, etaAtPoi.last())
        assertEquals(Reading.NoData(Why.OFF_CLIMB), gradeToTop.last())

        // The route is there and the distance streams, but no speed yet: `--`, never No Route.
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(12_600.0), toPoi.last())
        assertEquals(NO_POI_AHEAD, etaAtPoi.last())

        // Without a route, inputs that stream: the calculation says why.
        link.nav.value = NO_ROUTE_NAV
        runCurrent()
        assertEquals(Reading.NoData(Why.NO_ROUTE), toPoi.last())
    }

    /** DRAIN: the memory is stored when it changes, and only then. */
    @Test
    fun theRideMemoryIsStoredOnlyWhenItDiffers() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val drain = watch(hub, ValueIds.DOPPIO_DRAIN)
        val left = watch(hub, ValueIds.DOPPIO_BATTERY_LEFT)
        send(ValueIds.BATTERY_PERCENT, 80.0)
        assertEquals(0, kv.writes.size)
        send(ValueIds.RIDE_TIME, 60_000.0)
        val taken = RideMemory(80.0, rideTimeMs = 60_000, wallMs = testScheduler.currentTime)
        assertEquals(taken, runtime.ride.value)
        assertEquals(1, kv.writes.size)

        send(ValueIds.RIDE_TIME, 120_000.0)
        send(ValueIds.BATTERY_PERCENT, 79.0)
        assertEquals(1, kv.writes.size)
        assertEquals(60.0, (drain.last() as Reading.Live).value, 1e-9)
        assertTrue(left.last() is Reading.Live)

        // Charged on the way: taken again at the new level.
        send(ValueIds.BATTERY_PERCENT, 85.0)
        assertEquals(85.0, runtime.ride.value?.batteryPct)
        assertEquals(2, kv.writes.size)

        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertNull(runtime.ride.value)
        assertEquals(3, kv.writes.size)
    }

    /**
     * A restart in the middle of a ride: the link says IDLE until the Karoo's first ride event,
     * and the stored memory must outlive that.
     */
    @Test
    fun theMemoryIsNotAskedBeforeTheFirstRideEvent() = runTest {
        val stored = RideMemory(batteryPct = 82.0, rideTimeMs = 0, wallMs = 0)
        runtime.setRide(stored)
        val hub = hub()
        hub.pin(setOf(ValueIds.DOPPIO_DRAIN))
        runCurrent()
        send(ValueIds.BATTERY_PERCENT, 80.0)
        send(ValueIds.RIDE_TIME, 600_000.0)
        assertEquals(stored, runtime.ride.value)
        assertEquals(1, kv.writes.size)

        link.ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(stored, runtime.ride.value)
        assertEquals(1, kv.writes.size)
        val drain = watch(hub, ValueIds.DOPPIO_DRAIN)
        assertEquals(12.0, (drain.last() as Reading.Live).value, 1e-9)
    }

    @Test
    fun aPinKeepsTheMemoryInputsOpenWithNoReader() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        hub.pin(setOf(ValueIds.DOPPIO_DRAIN, ValueIds.SPEED, ValueIds.DOPPIO_TO_POI))
        runCurrent()
        assertEquals(1, collectors(ValueIds.BATTERY_PERCENT))
        assertEquals(1, collectors(ValueIds.RIDE_TIME))
        assertEquals(0, collectors(ValueIds.SPEED))
        assertEquals(0, collectors(ValueIds.DISTANCE_TO_DESTINATION))

        send(ValueIds.BATTERY_PERCENT, 80.0)
        send(ValueIds.RIDE_TIME, 60_000.0)
        assertEquals(80.0, runtime.ride.value?.batteryPct)

        hub.pin(emptySet())
        advanceTimeBy(StreamHub.STOP_AFTER_MS - 1)
        runCurrent()
        assertEquals(1, collectors(ValueIds.BATTERY_PERCENT))
        advanceTimeBy(2)
        assertEquals(0, collectors(ValueIds.BATTERY_PERCENT))
        assertEquals(0, collectors(ValueIds.RIDE_TIME))
    }

    /**
     * BATTERY LEFT joins mid-ride while DRAIN runs. The link replays the last samples to the new
     * loop before it hears the ride: they are judged by the ride as the link knows it, so the
     * stored memory stays.
     */
    @Test
    fun aMemoryValueThatJoinsMidRideKeepsTheStoredMemory() = runTest {
        val stored = RideMemory(batteryPct = 82.0, rideTimeMs = 0, wallMs = 0)
        runtime.setRide(stored)
        link.ride.value = RidePhase.RECORDING
        val replaying = Replaying(link)
        val hub = ValueHub(
            replaying,
            catalogue,
            runtime,
            now = { testScheduler.currentTime },
            backgroundScope,
        )
        hub.pin(setOf(ValueIds.DOPPIO_DRAIN))
        runCurrent()
        replaying.send(stream(ValueIds.BATTERY_PERCENT), 80.0)
        replaying.send(stream(ValueIds.RIDE_TIME), 600_000.0)
        runCurrent()
        assertEquals(stored, runtime.ride.value)

        val left = watch(hub, ValueIds.DOPPIO_BATTERY_LEFT)
        assertEquals(stored, runtime.ride.value)
        assertEquals(1, kv.writes.size)
        assertTrue(left.last() is Reading.Live)
    }

    /** A session that collects again at once, as a Blend's edit makes it, finds the value kept. */
    @Test
    fun aReadingOutlivesItsLastCollectorAsLongAsItsStreams() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val first = backgroundScope.launch { hub.reading(ValueIds.AVERAGE_SPEED).collect() }
        runCurrent()
        send(ValueIds.AVERAGE_SPEED, 7.0)
        sendState(ValueIds.AVERAGE_SPEED, StreamSample.Idle)
        first.cancel()
        advanceTimeBy(StreamHub.STOP_AFTER_MS - 1)

        val kept = Reading.Held(Reading.Live(7.0), IDLE, null)
        val again = watch(hub, ValueIds.AVERAGE_SPEED)
        assertEquals(listOf(kept), again)
    }

    @Test
    fun aReadingWithNoCollectorForLongerStartsAgain() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val first = backgroundScope.launch { hub.reading(ValueIds.AVERAGE_SPEED).collect() }
        runCurrent()
        send(ValueIds.AVERAGE_SPEED, 7.0)
        first.cancel()
        advanceTimeBy(StreamHub.STOP_AFTER_MS + 1)

        assertEquals(listOf(NOT_YET), watch(hub, ValueIds.AVERAGE_SPEED))
    }

    @Test
    fun collectorsOfOneValueShareItsReading() = runTest {
        val hub = hub()
        val a = watch(hub, ValueIds.SPEED)
        send(ValueIds.SPEED, 7.0)
        val b = watch(hub, ValueIds.SPEED)

        assertEquals(1, collectors(ValueIds.SPEED))
        assertEquals(listOf(Reading.Live(7.0)), b)
        assertEquals(listOf(NOT_YET, Reading.Live(7.0)), a)
    }

    /**
     * The four sun values get their numbers from points shaped as a Karoo sends them: the time
     * under `FIELD_SUN_TIME_ID` or `FIELD_TIME_TO_SUN_TIME_ID`, beside `FIELD_SUN_TYPE_ID`
     * (0 sunrise, 1 sunset). The keys the SDK's KDoc gives (`FIELD_SUNSET_ID` …) are in none.
     */
    @Test
    fun theSunValuesReadAKaroosPoints() = runTest {
        val hub = hub()
        val sunrise = watch(hub, ValueIds.SUNRISE)
        val sunset = watch(hub, ValueIds.SUNSET)
        val toSunrise = watch(hub, ValueIds.TIME_TO_SUNRISE)
        val toSunset = watch(hub, ValueIds.TIME_TO_SUNSET)

        link.send("TYPE_SUNRISE_ID", sun("FIELD_SUN_TIME_ID", RISE_MS, type = 0.0))
        link.send("TYPE_SUNSET_ID", sun("FIELD_SUN_TIME_ID", SET_MS, type = 1.0))
        link.send("TYPE_TIME_TO_SUNRISE_ID", sun("FIELD_TIME_TO_SUN_TIME_ID", 9_000_000.0, 0.0))
        link.send("TYPE_TIME_TO_SUNSET_ID", sun("FIELD_TIME_TO_SUN_TIME_ID", 2_400_000.0, 1.0))
        runCurrent()

        assertEquals(Reading.Live(RISE_MS), sunrise.last())
        assertEquals(Reading.Live(SET_MS), sunset.last())
        assertEquals(Reading.Live(9_000_000.0), toSunrise.last())
        assertEquals(Reading.Live(2_400_000.0), toSunset.last())
    }

    private fun TestScope.hub() =
        ValueHub(link, catalogue, runtime, now = { testScheduler.currentTime }, backgroundScope)

    /** The readings of [id] so far, collected from now on. */
    private fun TestScope.watch(hub: ValueHub, id: ValueId): List<Reading> {
        val seen = mutableListOf<Reading>()
        backgroundScope.launch { hub.reading(id).toList(seen) }
        runCurrent()
        return seen
    }

    private fun row(id: ValueId) = requireNotNull(catalogue.byId(id))

    private fun stream(id: ValueId) = row(id).source as SourceDef.Stream

    /** A point of [id]'s stream with its number, as the Karoo sends it. */
    private fun TestScope.send(id: ValueId, value: Double) {
        link.send(stream(id).typeId, point(stream(id).fieldId to value))
        runCurrent()
    }

    private fun TestScope.sendState(id: ValueId, sample: StreamSample) {
        link.send(stream(id).typeId, sample)
        runCurrent()
    }

    /** The collectors of the stream of [id] that the hub holds open. */
    private fun collectors(id: ValueId): Int =
        (link.stream(stream(id).typeId) as MutableSharedFlow<*>).subscriptionCount.value

    /**
     * The link as the real one is for a new collector of an open stream: it gets the last sample
     * at once, before anything else it collects.
     */
    private class Replaying(private val link: FakeKarooLink) : KarooLink by link {
        private val last = ConcurrentHashMap<String, StreamSample>()

        fun send(stream: SourceDef.Stream, value: Double) {
            val sample = point(stream.fieldId to value)
            last[stream.typeId] = sample
            link.send(stream.typeId, sample)
        }

        override fun stream(typeId: String): Flow<StreamSample> =
            link.stream(typeId).onStart { last[typeId]?.let { emit(it) } }
    }

    private fun destination(leftM: Double, onRoute: Double) = point(
        DESTINATION.fieldId to leftM,
        DerivedSdkIds.FIELD_ON_ROUTE to onRoute,
    )

    private companion object {
        val NOT_YET = Reading.NoData(Why.NOT_YET)
        val NO_LAP_YET = Reading.NoData(Why.NO_LAP_YET)
        val NO_POI_AHEAD = Reading.NoData(Why.NO_POI_AHEAD)
        val IDLE = Reading.NoData(Why.IDLE)

        /** A route of 80 km with POIs at 15 km and 32.6 km. */
        val ROUTE = NavSnapshot(NavKind.ROUTE, 80_000.0, false, listOf(15_000.0, 32_600.0))
        val NO_ROUTE_NAV = NavSnapshot(NavKind.IDLE, null, false, emptyList())

        val DESTINATION = ValueTableGen.rows.single { it.id == ValueIds.DISTANCE_TO_DESTINATION }
            .source as SourceDef.Stream

        fun point(vararg values: Pair<String, Double>) =
            StreamSample.Streaming(mapOf("ANOTHER_FIELD_ID" to 3.0, *values))

        /** A sunrise and a sunset, as epoch ms: any two instants of one day will do. */
        const val RISE_MS = 1_800_000_000_000.0
        const val SET_MS = RISE_MS + 8 * 3_600_000.0

        /** A point of a sun stream with exactly the keys a Karoo sends: its time and its type. */
        fun sun(key: String, value: Double, type: Double) =
            StreamSample.Streaming(mapOf(key to value, "FIELD_SUN_TYPE_ID" to type))
    }
}

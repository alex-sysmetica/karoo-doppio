package com.alex.karoo.doppio.app.values

import com.alex.karoo.doppio.app.core.catalogue.Gate
import com.alex.karoo.doppio.app.core.catalogue.Need
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.store.KeyValue
import com.alex.karoo.doppio.app.core.values.Hold
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.NavSnapshot.WayBack
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import com.alex.karoo.doppio.app.core.values.derived.BootTime
import com.alex.karoo.doppio.app.core.values.derived.DerivedSdkIds
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import com.alex.karoo.doppio.app.karoo.FakeKarooLink
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.karoo.StreamHub
import com.alex.karoo.doppio.app.ride.RecordingLog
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
    private val log = RecordingLog()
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

    /** HEART_RATE is a live reading: its gap is held for a minute from its first sample. */
    @Test
    fun aLiveReadingIsHeldThenStopsAtTheDeadline() = runTest {
        val seen = watch(hub(), ValueIds.HEART_RATE)
        send(ValueIds.HEART_RATE, 7.0)
        assertEquals(Reading.Live(7.0), seen.last())

        advanceTimeBy(1_000)
        sendState(ValueIds.HEART_RATE, StreamSample.Searching)
        val until = 1_000 + Hold.HOLD_MS
        assertEquals(Reading.Held(Reading.Live(7.0), Reading.Searching, until), seen.last())

        // A later sample inside the gap changes what the stream says, not the deadline.
        advanceTimeBy(30_000)
        sendState(ValueIds.HEART_RATE, StreamSample.Idle)
        assertEquals(Reading.Held(Reading.Live(7.0), IDLE, until), seen.last())

        advanceTimeBy(until - testScheduler.currentTime - 1)
        runCurrent()
        assertEquals(Reading.Held(Reading.Live(7.0), IDLE, until), seen.last())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(Reading.Stopped(IDLE), seen.last())

        send(ValueIds.HEART_RATE, 8.0)
        assertEquals(Reading.Live(8.0), seen.last())
    }

    /** A stop at a light: SPEED is 0 as long as its stream is idle, in a pause and after it too. */
    @Test
    fun theSpeedOfARiderWhoStandsIsZero() = runTest {
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.SPEED)
        sendState(ValueIds.SPEED, StreamSample.Idle)
        assertEquals("before the first number", Reading.Live(0.0), seen.last())

        send(ValueIds.SPEED, 7.0)
        sendState(ValueIds.SPEED, StreamSample.Idle)
        assertEquals("at once", Reading.Live(0.0), seen.last())
        advanceTimeBy(10 * Hold.HOLD_MS)
        runCurrent()
        assertEquals("ten minutes later", Reading.Live(0.0), seen.last())
        for (phase in listOf(RidePhase.PAUSED, RidePhase.IDLE, RidePhase.RECORDING)) {
            link.ride.value = phase
            runCurrent()
            assertEquals("$phase", Reading.Live(0.0), seen.last())
        }

        send(ValueIds.SPEED, 3.0)
        assertEquals(Reading.Live(3.0), seen.last())
    }

    /** At a stop the meter has nothing to send. Nobody pedals, so power and cadence are 0. */
    @Test
    fun theLegsOfARiderWhoStopsMakeZero() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        for (id in LEGS) {
            val seen = watch(hub, id)
            sendState(id, StreamSample.Idle)
            assertEquals("${id.value} before the first number", Reading.Live(0.0), seen.last())

            send(id, 90.0)
            sendState(id, StreamSample.Idle)
            assertEquals("${id.value} at once", Reading.Live(0.0), seen.last())
            advanceTimeBy(2 * Hold.HOLD_MS)
            runCurrent()
            assertEquals("${id.value} later", Reading.Live(0.0), seen.last())

            send(id, 80.0)
            assertEquals(Reading.Live(80.0), seen.last())
        }
    }

    /** A meter that is gone in mid-ride says nothing about the legs: that is never a 0. */
    @Test
    fun aMeterThatIsLostIsNotZero() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        for (id in LEGS) {
            val seen = watch(hub, id)
            send(id, 90.0)
            sendState(id, StreamSample.Searching)
            val until = testScheduler.currentTime + Hold.HOLD_MS
            val held = Reading.Held(Reading.Live(90.0), Reading.Searching, until)
            assertEquals(id.value, held, seen.last())
            sendState(id, StreamSample.NotAvailable)
            assertEquals(id.value, Reading.Stopped(Reading.NoSensor), seen.last())
        }
    }

    /** The Karoo's service dies in mid-ride: nobody knows the speed, so it is not 0. */
    @Test
    fun aSpeedWhoseStreamIsLostIsNotZero() = runTest {
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.SPEED)
        send(ValueIds.SPEED, 7.0)
        sendState(ValueIds.SPEED, StreamSample.Lost)
        val held = Reading.Held(Reading.Live(7.0), IDLE, Hold.HOLD_MS)
        assertEquals(held, seen.last())
        advanceTimeBy(Hold.HOLD_MS + 1)
        runCurrent()
        assertEquals(Reading.Stopped(IDLE), seen.last())
    }

    /** As a Karoo 3 sent it on a trainer: the placeholder for 30 s, then the number, each lap. */
    @Test
    fun lapNormalizedPowerHasNoNumberInTheFirstHalfMinuteOfEveryLap() = runTest {
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.NORMALIZED_POWER_LAP)
        val none = Reading.NoData(Why.NO_KEY)
        send(ValueIds.NORMALIZED_POWER_LAP, Double.MIN_VALUE)
        assertEquals(none, seen.last())
        send(ValueIds.NORMALIZED_POWER_LAP, 180.5)
        assertEquals(Reading.Live(180.5), seen.last())
        send(ValueIds.NORMALIZED_POWER_LAP, Double.MIN_VALUE)
        assertEquals("the lap before is over", none, seen.last())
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

    /**
     * The climb number (KE-231), as a Karoo 3 sends it: along a route all the time and with the
     * total, 0 before the first climb and the last climb's between two of them, and without a route
     * the number alone, at once. It is what the stream says, whatever the rider navigates.
     */
    @Test
    fun aClimbNumberIsWhatTheStreamSaysWithItsTotalOrWithoutOne() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.CLIMB_NUMBER)
        val pair = row(ValueIds.CLIMB_NUMBER).source as SourceDef.StreamPair
        fun send(n: Double, total: Double?) {
            val values = listOfNotNull(pair.aId to n, total?.let { pair.bId to it })
            link.send(pair.typeId, point(*values.toTypedArray()))
            runCurrent()
            assertEquals(Reading.Live(n, extra = total), seen.last())
        }
        assertEquals(NOT_YET, seen.last())
        send(0.0, total = 9.0)
        send(1.0, total = 9.0)
        send(2.0, total = 9.0)
        link.nav.value = NO_ROUTE_NAV
        runCurrent()
        assertEquals(Reading.Live(2.0, extra = 9.0), seen.last())
        send(2.0, total = null)
        send(3.0, total = null)
        link.nav.value = DESTINATION_NAV
        send(0.0, total = 5.0)

        // A stream that ends leaves the last number.
        link.send(pair.typeId, StreamSample.NotAvailable)
        runCurrent()
        val last = Reading.Live(0.0, extra = 5.0)
        assertEquals(Reading.Held(last, Reading.NoSensor, null), seen.last())
    }

    /** AVERAGE SPEED LAST LAP: nothing before lap 2, and only what the stream says from then. */
    @Test
    fun aLastLapValueHasNoDataBeforeLapTwo() = runTest {
        val seen = watch(hub(), ValueIds.AVERAGE_SPEED_LAST_LAP)
        send(ValueIds.AVERAGE_SPEED_LAST_LAP, 9.0)
        assertEquals("the laps are not known yet", listOf(NOT_YET), seen)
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

    /** TO DEST before the start: the route is cleared, then the rider records without one. */
    @Test
    fun aNumberFromBeforeTheStartIsNotKeptIntoTheRide() = runTest {
        val seen = watch(hub(), ValueIds.DISTANCE_TO_DESTINATION)
        send(ValueIds.DISTANCE_TO_DESTINATION, 42_000.0)
        sendState(ValueIds.DISTANCE_TO_DESTINATION, StreamSample.Idle)

        link.ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(IDLE, seen.last())
    }

    /** The same with a stream that ends only after the ride's start. */
    @Test
    fun aNumberFromBeforeTheStartIsDrawnButNotHeld() = runTest {
        val hub = hub()
        val average = watch(hub, ValueIds.AVERAGE_SPEED)
        val speed = watch(hub, ValueIds.SPEED)
        send(ValueIds.AVERAGE_SPEED, 7.0)
        send(ValueIds.SPEED, 8.0)

        link.ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(Reading.Live(7.0), average.last())
        assertEquals(Reading.Live(8.0), speed.last())
        sendState(ValueIds.AVERAGE_SPEED, StreamSample.Idle)
        sendState(ValueIds.SPEED, StreamSample.Searching)
        assertEquals(IDLE, average.last())
        assertEquals(Reading.Searching, speed.last())

        // From the first number of the ride on, a gap is held as ever.
        send(ValueIds.AVERAGE_SPEED, 6.0)
        sendState(ValueIds.AVERAGE_SPEED, StreamSample.Idle)
        assertEquals(Reading.Held(Reading.Live(6.0), IDLE, null), average.last())
    }

    @Test
    fun aDerivedNumberFromBeforeTheStartIsNotKeptIntoTheRide() = runTest {
        val seen = watch(hub(), ValueIds.DOPPIO_CLIMB_HEIGHT)
        link.send(DerivedSdkIds.TYPE_CLIMB, climbOf(120.0))
        runCurrent()
        assertEquals(Reading.Live(120.0), seen.last())
        link.send(DerivedSdkIds.TYPE_CLIMB, StreamSample.Idle)
        runCurrent()
        assertEquals(Reading.Held(Reading.Live(120.0), IDLE, null), seen.last())

        link.ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(IDLE, seen.last())
    }

    /**
     * The ride's end comes first and the stream's a moment later: the average of the finished ride
     * is drawn as long as the stream gives it, and it is not there in the next ride.
     */
    @Test
    fun theFinishedRidesNumberDoesNotComeBackWhenItsStreamEndsLater() = runTest {
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.AVERAGE_SPEED)
        send(ValueIds.AVERAGE_SPEED, 7.0)

        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertEquals(Reading.Live(7.0), seen.last())
        // One more number of the finished ride, then the stream ends.
        send(ValueIds.AVERAGE_SPEED, 7.1)
        sendState(ValueIds.AVERAGE_SPEED, StreamSample.Idle)
        assertEquals(IDLE, seen.last())

        link.ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(IDLE, seen.last())
    }

    /** Between two rides a blip of a sensor is held as in a ride, and not into the next one. */
    @Test
    fun aLiveNumberIsHeldAfterTheRideToo() = runTest {
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.SPEED)
        send(ValueIds.SPEED, 7.0)
        link.ride.value = RidePhase.IDLE
        runCurrent()

        send(ValueIds.SPEED, 8.0)
        sendState(ValueIds.SPEED, StreamSample.Searching)
        val held = seen.last() as Reading.Held
        assertEquals(Reading.Live(8.0), held.last)
        link.ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(Reading.Searching, seen.last())
    }

    @Test
    fun theFinishedRidesDerivedNumberDoesNotComeBackEither() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()

        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertEquals(Reading.Live(12_600.0), seen.last())
        link.send(DESTINATION.typeId, StreamSample.Idle)
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
    }

    /**
     * A restart in lap 5: the link says IDLE until the first ride event, and the lap number can
     * come before it. That event must not close the lap gate.
     */
    @Test
    fun theFirstRideEventAfterARestartLeavesTheLapGateOpen() = runTest {
        val seen = watch(hub(), ValueIds.AVERAGE_SPEED_LAST_LAP)
        send(ValueIds.LAP_NUMBER, 5.0)
        send(ValueIds.AVERAGE_SPEED_LAST_LAP, 9.0)

        link.ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(Reading.Live(9.0), seen.last())
    }

    /** The clock comes first: that there is no POI ahead is not known by it. */
    @Test
    fun aDerivedValueHasNoReasonBeforeItsLastInput() = runTest {
        link.nav.value = ROUTE
        val seen = watch(hub(), ValueIds.DOPPIO_ETA_AT_POI)
        send(ValueIds.CLOCK_TIME, 61_200_000.0)
        sendState(ValueIds.AVERAGE_SPEED, StreamSample.Searching)
        assertEquals(listOf(NOT_YET), seen)
        link.send(DESTINATION.typeId, StreamSample.Idle)
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
    }

    /** TO POI: 12.6 km to the next POI. Its input drops, then the rider passes the last POI. */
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

        // Past the last POI: the calculation's own reason, from live inputs, with no last number.
        link.send(DESTINATION.typeId, destination(40_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
        link.send(DESTINATION.typeId, StreamSample.Searching)
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
    }

    /** The Karoo leaves the distance out for a second or two each time it works out a way back. */
    @Test
    fun aPoiValueKeepsItsNumberThroughTheGapOfAReroute() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 0.0))
        runCurrent()
        assertEquals(Reading.Live(12_600.0), seen.last())
        val gap = point(DerivedSdkIds.FIELD_ON_ROUTE to 0.0)
        val noKey = Reading.NoData(Why.NO_KEY)
        link.send(DESTINATION.typeId, gap)
        runCurrent()
        val held = seen.last() as Reading.Held
        assertEquals(Reading.Live(12_600.0) to noKey, held.last to held.now)
        advanceTimeBy(2_000)
        link.send(DESTINATION.typeId, destination(61_000.0, onRoute = 0.0))
        runCurrent()
        assertEquals(Reading.Live(13_600.0), seen.last())
    }

    /**
     * The rider shares a place from the phone in the middle of a route. The navigation says so
     * first, while the distance is still the route's; then the Karoo works out the way.
     */
    @Test
    fun aSharedPlaceIsTheNextPoiUntilTheRiderIsThere() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        fun send(leftM: Double?, state: Double) {
            val left = leftM?.let { DESTINATION.fieldId to it }
            val keys = listOfNotNull(left, DerivedSdkIds.FIELD_NAVIGATION_STATE to state)
            val sample = point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0, *keys.toTypedArray())
            link.send(DESTINATION.typeId, sample)
            runCurrent()
        }
        send(60_000.0, state = 0.0)
        assertEquals(Reading.Live(12_600.0), seen.last())

        link.nav.value = DESTINATION_NAV.copy(onTheWay = true)
        runCurrent()
        val before = "neither the route's 60 km nor its POI"
        assertEquals(before, NO_POI_AHEAD, seen.last())
        send(60_000.0, state = 0.0)
        assertEquals(before, NO_POI_AHEAD, seen.last())
        send(null, state = 1.0)
        assertEquals(before, NO_POI_AHEAD, seen.last())
        send(4_200.0, state = 1.0)
        assertEquals(Reading.Live(4_200.0), seen.last())
        send(3.0, state = 1.0)

        // There: no distance for a minute, then none at all while the Karoo still navigates.
        send(null, state = 1.0)
        assertEquals(Reading.Live(3.0), (seen.last() as Reading.Held).last)
        link.send(DESTINATION.typeId, StreamSample.NotAvailable)
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())

        // On with the route.
        link.nav.value = ROUTE
        runCurrent()
        send(55_000.0, state = 0.0)
        assertEquals(Reading.Live(7_600.0), seen.last())
    }

    /**
     * At the start of a navigation the Karoo sends the last distance of the one before it once
     * more, then none while it works out the way. The old number says nothing of the new way.
     */
    @Test
    fun theDistanceOfAnotherRouteIsNotRead() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        val other = ROUTE.copy(routeDistanceM = 100_000.0, target = 7)
        val none = point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0)
        for (withPause in listOf(false, true)) {
            link.nav.value = ROUTE
            link.send(DESTINATION.typeId, none)
            link.send(DESTINATION.typeId, destination(70_000.0, onRoute = 1.0))
            runCurrent()
            assertEquals(Reading.Live(5_000.0), seen.last())
            if (withPause) {
                link.nav.value = NO_ROUTE_NAV
                link.send(DESTINATION.typeId, StreamSample.NotAvailable)
                runCurrent()
            }
            link.nav.value = other
            runCurrent()
            assertEquals(NO_POI_AHEAD, seen.last())
            link.send(DESTINATION.typeId, destination(70_000.0, onRoute = 1.0))
            runCurrent()
            assertEquals(NO_POI_AHEAD, seen.last())
            link.send(DESTINATION.typeId, none)
            runCurrent()
            assertEquals(NO_POI_AHEAD, seen.last())
            link.send(DESTINATION.typeId, destination(99_000.0, onRoute = 1.0))
            runCurrent()
            assertEquals(Reading.Live(14_000.0), seen.last())
        }
    }

    @Test
    fun theDistanceToAnotherSharedPlaceIsNotRead() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = DESTINATION_NAV.copy(onTheWay = true)
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(4_200.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(4_200.0), seen.last())
        link.nav.value = DESTINATION_NAV.copy(onTheWay = true, target = 7)
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
        // The rider rolls on, and the old way's distance with them.
        for (leftM in listOf(4_193.0, 4_186.0)) {
            link.send(DESTINATION.typeId, destination(leftM, onRoute = 1.0))
            runCurrent()
            assertEquals(NO_POI_AHEAD, seen.last())
        }
        link.send(DESTINATION.typeId, destination(900.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(900.0), seen.last())
    }

    /** It is right for a rider who stood still, but nobody knows whether they did. */
    @Test
    fun theSameRouteOnceMoreWaitsForItsNewDistance() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        for (leftM in listOf(60_000.0, 60_000.0, 59_000.0)) {
            link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
            link.send(DESTINATION.typeId, destination(leftM, onRoute = 1.0))
            runCurrent()
            assertEquals(Reading.Live(leftM - 47_400), seen.last())
            link.nav.value = NO_ROUTE_NAV
            runCurrent()
            link.nav.value = ROUTE
            link.send(DESTINATION.typeId, destination(leftM, onRoute = 1.0))
            runCurrent()
            assertEquals(NO_POI_AHEAD, seen.last())
        }
    }

    /**
     * The rider stands, so the Karoo says the old distance each second until they go on. They
     * choose another place meanwhile, and then one more.
     */
    @Test
    fun theOldDistanceNeverCountsWhileTheRiderStands() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = DESTINATION_NAV.copy(onTheWay = true)
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(4_200.0, onRoute = 1.0))
        runCurrent()
        for (target in listOf(7, 8)) {
            link.nav.value = DESTINATION_NAV.copy(onTheWay = true, target = target)
            runCurrent()
            assertEquals(NO_POI_AHEAD, seen.last())
            repeat(30) {
                advanceTimeBy(1_000)
                link.send(DESTINATION.typeId, destination(4_200.0, onRoute = 1.0))
                runCurrent()
                assertEquals(NO_POI_AHEAD, seen.last())
            }
        }
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        link.send(DESTINATION.typeId, destination(4_190.0, onRoute = 1.0))
        runCurrent()
        assertEquals("a place as far away", Reading.Live(4_190.0), seen.last())
    }

    /** The rider ends the way to one place, so the route is back, and shares another at once. */
    @Test
    fun theOldDistanceDoesNotComeBackOverTheRoute() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = DESTINATION_NAV.copy(onTheWay = true)
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(4_200.0, onRoute = 1.0))
        runCurrent()
        for (nav in listOf(ROUTE, DESTINATION_NAV.copy(onTheWay = true, target = 7))) {
            link.nav.value = nav
            runCurrent()
            for (leftM in listOf(4_100.0, 4_050.0)) {
                link.send(DESTINATION.typeId, destination(leftM, onRoute = 1.0))
                runCurrent()
                assertEquals(NO_POI_AHEAD, seen.last())
            }
        }
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        link.send(DESTINATION.typeId, destination(3_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(3_000.0), seen.last())
    }

    /** The page is opened between two routes. The Karoo sends the first one's distance again. */
    @Test
    fun aFieldThatIsOpenedBetweenTwoRoutesKnowsTheOldDistance() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = ROUTE
        val hub = hub()
        val before = backgroundScope.launch { hub.reading(ValueIds.DOPPIO_TO_POI).collect() }
        runCurrent()
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()
        before.cancel()
        link.nav.value = NO_ROUTE_NAV
        advanceTimeBy(20_000)

        val seen = watch(hub, ValueIds.DOPPIO_TO_POI)
        link.nav.value = ROUTE.copy(target = 7)
        runCurrent()
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        link.send(DESTINATION.typeId, destination(80_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(15_000.0), seen.last())
        assertTrue(seen.none { it == Reading.Live(12_600.0) })
    }

    /** A field that is opened on the way has the distance at once: nothing has started. */
    @Test
    fun aFieldThatIsOpenedOnTheWayHasItsDistanceAtOnce() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = ROUTE
        val hub = hub()
        for (leftM in listOf(60_000.0, 59_990.0)) {
            val seen = mutableListOf<Reading>()
            val field = backgroundScope.launch {
                hub.reading(ValueIds.DOPPIO_TO_POI).toList(seen)
            }
            runCurrent()
            link.send(DESTINATION.typeId, destination(leftM, onRoute = 1.0))
            runCurrent()
            assertEquals(Reading.Live(leftM - 47_400), seen.last())
            field.cancel()
            advanceTimeBy(20_000)
        }
    }

    /** A start can come without a gap: the value must not wait for ever. */
    @Test
    fun aStartWithoutAGapCountsOnceTheRiderIsFurtherOn() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()
        link.nav.value = ROUTE.copy(target = 7)
        for (riddenM in 0..400 step 10) {
            link.send(DESTINATION.typeId, destination(60_000.0 - riddenM, onRoute = 1.0))
            runCurrent()
            val expected = if (riddenM < 200) NO_POI_AHEAD else Reading.Live(12_600.0 - riddenM)
            assertEquals("$riddenM m", expected, seen.last())
        }
    }

    /** The first distance of a way back tells which of two passes it leads to, to its end. */
    @Test
    fun theWayBackKeepsItsEndWhileTheRiderIsOnIt() = runTest {
        // 40 km out and the same road back, with a POI at the turn and one at 60 km. The way back
        // is 6 km long and meets the road at 38 km and at 42 km.
        val nav = ROUTE.copy(poiDistancesM = listOf(40_000.0, 60_000.0))
        link.nav.value = nav
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        for ((endM, poiM) in listOf(38_000.0 to 40_000.0, 42_000.0 to 60_000.0)) {
            link.send(DESTINATION.typeId, destination(50_000.0, onRoute = 1.0))
            link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 0.0))
            link.nav.value = nav.copy(wayBack = WayBack(6_000.0, listOf(38_000.0, 42_000.0)))
            for (leftM in listOf(6_000.0, 4_500.0, 2_500.0, 100.0)) {
                val toEndM = leftM + 80_000.0 - endM
                link.send(DESTINATION.typeId, destination(toEndM, onRoute = 0.0))
                runCurrent()
                assertEquals(Reading.Live(leftM + poiM - endM), seen.last())
            }
            link.nav.value = nav
            runCurrent()
        }
    }

    /** The rider looks at another page for a while, 1 km into the way back of 6 km. */
    @Test
    fun aFieldThatIsOpenedOnTheWayBackKnowsWhereItEnds() = runTest {
        val nav = ROUTE.copy(poiDistancesM = listOf(40_000.0, 60_000.0))
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        link.nav.value = nav.copy(wayBack = WayBack(6_000.0, listOf(38_000.0, 42_000.0)))
        for ((endM, poiM) in listOf(38_000.0 to 40_000.0, 42_000.0 to 60_000.0)) {
            fun left(leftM: Double) = destination(leftM + 80_000.0 - endM, onRoute = 0.0)
            val first = backgroundScope.launch { hub.reading(ValueIds.DOPPIO_TO_POI).collect() }
            runCurrent()
            link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 0.0))
            link.send(DESTINATION.typeId, left(6_000.0))
            runCurrent()
            first.cancel()
            advanceTimeBy(20_000)

            val again = mutableListOf<Reading>()
            val second = backgroundScope.launch {
                hub.reading(ValueIds.DOPPIO_TO_POI).toList(again)
            }
            runCurrent()
            for (leftM in listOf(5_000.0, 3_000.0, 500.0)) {
                link.send(DESTINATION.typeId, left(leftM))
                runCurrent()
                assertEquals(Reading.Live(leftM + poiM - endM), again.last())
            }
            second.cancel()
            advanceTimeBy(20_000)
        }
    }

    /**
     * The café stands 50 m past its place on the route, and the rider's place shakes there. A POI
     * that was left stays left, for all its values alike, also for one that is opened later.
     */
    @Test
    fun aStopPastAPoiDoesNotTurnToTheNextOneAndBack() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = PROFILED_ROUTE
        val hub = hub()
        fun at(m: Double) {
            link.send(DESTINATION.typeId, destination(80_000.0 - m, onRoute = 1.0))
            runCurrent()
        }
        val ids = listOf(ValueIds.DOPPIO_TO_POI, ValueIds.DOPPIO_TIME_TO_POI)
        val seen = ids.associateWith { watch(hub, it) }
        send(ValueIds.AVERAGE_SPEED, 8.0)
        at(15_040.0)
        for (id in ids) assertEquals("$id, there", 0.0, seen.getValue(id).number(), 0.0)
        for (m in listOf(15_052.0, 15_048.0, 15_053.0, 15_047.0, 15_051.0, 15_046.0)) {
            at(m)
            for (id in ids) assertTrue("$id, $m", seen.getValue(id).number() > 0.0)
        }
        val later = watch(hub, ValueIds.DOPPIO_ASCENT_TO_POI)
        at(15_046.0)
        assertTrue("opened there: ${later.last()}", later.number() > 0.0)
        at(15_020.0)
        for (id in ids) assertEquals("$id, back", 0.0, seen.getValue(id).number(), 0.0)
        assertEquals(0.0, later.number(), 0.0)
    }

    /**
     * The place drifts off the route and on again while the rider stands. The distance holds the
     * way back at once, and the navigation says a moment before or after it that there is one.
     */
    @Test
    fun aPoiThatWasLeftStaysLeftOffTheRouteToo() = runTest {
        link.ride.value = RidePhase.RECORDING
        val offRoute = ROUTE.copy(wayBack = NavSnapshot.WayBack(30.0, listOf(15_040.0)))
        fun at(m: Double, onRoute: Double) = {
            link.send(DESTINATION.typeId, destination(80_000.0 - m, onRoute))
        }
        val off = listOf(at(15_010.0, onRoute = 0.0), { link.nav.value = offRoute })
        val on = listOf(at(15_040.0, onRoute = 1.0), { link.nav.value = ROUTE })
        for (leaves in listOf(off, off.reversed())) for (returns in listOf(on, on.reversed())) {
            link.nav.value = ROUTE
            val toPoi = watch(hub(), ValueIds.DOPPIO_TO_POI)
            for (step in listOf(at(15_060.0, onRoute = 1.0)) + on.first() + leaves + returns) {
                step()
                runCurrent()
                assertTrue("${toPoi.last()}", toPoi.number() > 17_000.0)
            }
        }
    }

    /** The clock, the distance and the speed come one after the other, each second. */
    @Test
    fun anArrivalTimeDoesNotShakeBetweenTwoMinutes() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_ETA_AT_POI)
        // 7 m/s, half a second before a minute's end at the POI.
        val ways = 12_600.0 / 7
        val clock = 60 * 60_000.0 - 500 - ways * 1_000
        send(ValueIds.AVERAGE_SPEED, 7.0)
        for (second in 0..60) {
            send(ValueIds.CLOCK_TIME, clock + second * 1_000)
            link.send(DESTINATION.typeId, destination(60_000.0 - second * 7, onRoute = 1.0))
            runCurrent()
        }
        val instants = seen.filterIsInstance<Reading.Live>().map { it.value }
        assertEquals(listOf(60 * 60_000.0 - 500), instants.distinct().map { Math.rint(it) })

        // A minute at a café: the arrival moves with the clock, in small steps.
        for (second in 61..120) send(ValueIds.CLOCK_TIME, clock + second * 1_000)
        val late = (seen.last() as Reading.Live).value - instants.last()
        assertEquals(60_000.0, late, 5_000.0)
    }

    /** The Karoo works on a new way for longer than any hold, and the rider rides on meanwhile. */
    @Test
    fun aPoiValueCountsDownThroughALongGap() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val distance = watch(hub, ValueIds.DOPPIO_TO_POI)
        val time = watch(hub, ValueIds.DOPPIO_TIME_TO_POI)
        send(ValueIds.DISTANCE, 20_000.0)
        send(ValueIds.AVERAGE_SPEED, 7.0)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        val gap = point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0)
        link.send(DESTINATION.typeId, gap)
        runCurrent()
        for (second in 1..200) {
            advanceTimeBy(1_000)
            send(ValueIds.DISTANCE, 20_000.0 + 7 * second)
            link.send(DESTINATION.typeId, gap)
            runCurrent()
            assertEquals("$second s", 12_600.0 - 7 * second, distance.number(), 1e-6)
            assertEquals("$second s", (1_800.0 - second) * 1_000, time.number(), 1e-3)
        }
        val counted = distance.dropWhile { it !is Reading.Live }
        assertTrue(counted.none { it is Reading.Stopped || it == NO_POI_AHEAD })
        // The rider stands: nothing gets shorter.
        advanceTimeBy(10 * Hold.HOLD_MS)
        runCurrent()
        assertEquals(11_200.0, distance.number(), 1e-6)
        // Further than the POI was: the way is 0, and not the way to the POI after it.
        send(ValueIds.DISTANCE, 40_000.0)
        assertEquals(0.0, distance.number(), 0.0)
        link.send(DESTINATION.typeId, destination(59_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(11_600.0), distance.last())
    }

    @Test
    fun theWayToTheDestinationCountsDownWhileTheKarooWorksOutANewOne() = runTest {
        link.nav.value = DESTINATION_NAV
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val distance = watch(hub, ValueIds.DISTANCE_TO_DESTINATION)
        val time = watch(hub, ValueIds.TIME_TO_DESTINATION)
        send(ValueIds.DISTANCE, 1_000.0)
        send(ValueIds.DISTANCE_TO_DESTINATION, 10_000.0)
        send(ValueIds.TIME_TO_DESTINATION, 1_500_000.0)
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        link.send(stream(ValueIds.TIME_TO_DESTINATION).typeId, point())
        runCurrent()
        assertEquals(10_000.0, distance.number(), 0.0)
        for (riddenM in 100..1_000 step 100) {
            advanceTimeBy(10_000)
            send(ValueIds.DISTANCE, 1_000.0 + riddenM)
            assertEquals(10_000.0 - riddenM, distance.number(), 1e-6)
            assertEquals(150.0 * (10_000 - riddenM), time.number(), 1e-3)
        }
        // The distance of the new way comes first: the time does not wait with the old one.
        send(ValueIds.DISTANCE_TO_DESTINATION, 8_000.0)
        assertEquals(Reading.Live(8_000.0), distance.last())
        assertEquals(1_200_000.0, time.number(), 1e-3)
        send(ValueIds.TIME_TO_DESTINATION, 1_100_000.0)
        assertEquals(Reading.Live(1_100_000.0), time.last())
    }

    /**
     * What the rider rides on the way to a new place was not of the way to the one before, and the
     * number from there is not shown on the new way (KE-224).
     */
    @Test
    fun theWayToAnotherPlaceIsNotCountedFromTheOldOne() = runTest {
        link.nav.value = DESTINATION_NAV
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DISTANCE_TO_DESTINATION)
        send(ValueIds.DISTANCE, 1_000.0)
        send(ValueIds.DISTANCE_TO_DESTINATION, 10_000.0)
        link.nav.value = DESTINATION_NAV.copy(target = 2)
        runCurrent()
        assertEquals(NOT_YET, seen.last())
        // The Karoo gives the old number once more before it works on the new way.
        send(ValueIds.DISTANCE_TO_DESTINATION, 9_990.0)
        assertEquals(NOT_YET, seen.last())
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        send(ValueIds.DISTANCE, 1_500.0)
        assertEquals(NOT_YET, seen.last())
        send(ValueIds.DISTANCE_TO_DESTINATION, 3_000.0)
        assertEquals(Reading.Live(3_000.0), seen.last())
        // From here on it is the new way's number that counts down.
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        send(ValueIds.DISTANCE, 1_700.0)
        assertEquals(2_800.0, seen.number(), 1e-6)
    }

    /** The numbers of one way, by value. */
    private fun TestScope.sendWay(numbers: Map<ValueId, Double>) =
        numbers.forEach { (id, number) -> send(id, number) }

    private fun TestScope.sendNone(ids: Collection<ValueId>) =
        ids.forEach { sendState(it, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0)) }

    /**
     * Another way starts as the Karoo starts one: the old numbers once more, a point without them
     * from some of the streams, and the new ones a second later, those of the time first. No value
     * of the way shows an old number on the new one, whether the rider ended the old one before
     * that or not (KE-224).
     */
    @Test
    fun noNumberOfTheOldWayIsShownOnTheNewOne() = runTest {
        for (endsFirst in listOf(true, false)) for (next in listOf(ROUTE, DESTINATION_NAV)) {
            link.nav.value = if (next == ROUTE) DESTINATION_NAV else ROUTE
            link.ride.value = RidePhase.RECORDING
            val hub = hub()
            val seen = OLD_WAY.keys.associateWith { watch(hub, it) }
            send(ValueIds.DISTANCE, 20_000.0)
            sendWay(OLD_WAY)
            for ((id, number) in OLD_WAY) assertEquals(Reading.Live(number), seen[id]?.last())
            if (endsFirst) {
                link.nav.value = NO_ROUTE_NAV
                for (id in OLD_WAY.keys) sendState(id, StreamSample.NotAvailable)
                advanceTimeBy(10_000)
            }
            val before = seen.mapValues { it.value.size }

            link.nav.value = next
            runCurrent()
            sendWay(OLD_WAY)
            sendNone(listOf(ValueIds.DISTANCE_TO_DESTINATION))
            // The arrival has no gap: one more of the old way comes.
            send(ValueIds.TIME_OF_ARRIVAL, OLD_WAY.getValue(ValueIds.TIME_OF_ARRIVAL) + 1_000)
            sendNone(listOf(ValueIds.ELEVATION_REMAINING, ValueIds.DESCENT_REMAINING))
            send(ValueIds.DISTANCE, 20_007.0)
            advanceTimeBy(1_000)
            for (id in OLD_WAY.keys) assertTrue("$id", seen.getValue(id).last() is Reading.NoData)
            // What had its gap counts at once, also before the new distance.
            val down = NEW_WAY.getValue(ValueIds.DESCENT_REMAINING)
            send(ValueIds.DESCENT_REMAINING, down)
            assertEquals(Reading.Live(down), seen.getValue(ValueIds.DESCENT_REMAINING).last())
            // The time has no gap either, and its new number is there before the distance's.
            send(ValueIds.TIME_TO_DESTINATION, NEW_WAY.getValue(ValueIds.TIME_TO_DESTINATION))
            sendWay(NEW_WAY - ValueIds.TIME_TO_DESTINATION)
            advanceTimeBy(1_000)
            sendWay(NEW_WAY)

            for ((id, number) in NEW_WAY) {
                val after = seen.getValue(id).drop(before.getValue(id))
                assertEquals("$id", Reading.Live(number), after.last())
                val numbers = after.filterNot { it is Reading.NoData }.distinct()
                assertEquals("$id", listOf(Reading.Live(number)), numbers)
            }
            // From here on a gap is one of this way: they keep their numbers in it.
            sendNone(NEW_WAY.keys)
            for (id in NEW_WAY.keys) assertTrue("$id", seen.getValue(id).last() is Reading.Held)
        }
    }

    /**
     * The rider leaves the ride view, loads another way and comes back while they stand. The fields
     * are new and never heard of the start. The old numbers are none of theirs either, not even
     * where a value that stays open heard them on the new way.
     */
    @Test
    fun aFieldThatIsOpenedAfterTheStartKnowsTheOldNumbers() = runTest {
        for (stays in listOf(false, true)) {
            link.nav.value = DESTINATION_NAV
            link.ride.value = RidePhase.RECORDING
            val hub = hub()
            if (stays) hub.pin(setOf(ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST))
            val first = backgroundScope.launch {
                for (id in OLD_WAY.keys) launch { hub.reading(id).collect() }
            }
            runCurrent()
            send(ValueIds.DISTANCE, 20_000.0)
            sendWay(OLD_WAY)
            first.cancel()
            advanceTimeBy(30_000)
            link.nav.value = ROUTE
            runCurrent()
            sendWay(OLD_WAY)
            advanceTimeBy(1_000)
            val seen = OLD_WAY.keys.associateWith { watch(hub, it) }
            val poi = watch(hub, ValueIds.DOPPIO_TO_POI)
            repeat(60) {
                sendWay(OLD_WAY)
                advanceTimeBy(1_000)
            }
            sendNone(OLD_WAY.keys)
            send(ValueIds.DISTANCE, 20_290.0)
            for ((id, readings) in seen + (ValueIds.DOPPIO_TO_POI to poi)) {
                assertTrue("$id $readings", readings.all { it is Reading.NoData })
            }
            sendWay(NEW_WAY)
            for ((id, readings) in seen) {
                assertEquals("$id", Reading.Live(NEW_WAY.getValue(id)), readings.last())
            }
        }
    }

    /** Opened in the middle of a way that nobody saw start, a field takes what the Karoo gives. */
    @Test
    fun aFieldThatIsOpenedFurtherOnTakesTheNewNumbers() = runTest {
        link.nav.value = DESTINATION_NAV
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val first = backgroundScope.launch {
            hub.reading(ValueIds.DISTANCE_TO_DESTINATION).collect()
        }
        runCurrent()
        sendWay(OLD_WAY)
        first.cancel()
        link.nav.value = ROUTE
        advanceTimeBy(30_000)
        val seen = NEW_WAY.keys.associateWith { watch(hub, it) }
        sendWay(NEW_WAY)
        val distance = seen.getValue(ValueIds.DISTANCE_TO_DESTINATION)
        assertEquals(Reading.Live(73_000.0), distance.last())
        advanceTimeBy(1_000)
        sendWay(NEW_WAY)
        for ((id, readings) in seen) {
            assertEquals("$id", Reading.Live(NEW_WAY.getValue(id)), readings.last())
        }
    }

    /** The Karoo goes on with the old numbers for as long as the rider stands: so does `--`. */
    @Test
    fun theOldNumbersNeverCountWhileTheRiderStands() = runTest {
        link.nav.value = DESTINATION_NAV
        link.ride.value = RidePhase.PAUSED
        val hub = hub()
        val seen = OLD_WAY.keys.associateWith { watch(hub, it) }
        val turns = watchShown(hub, ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST)
        send(ValueIds.DISTANCE, 20_000.0)
        sendWay(OLD_WAY)
        link.nav.value = ROUTE.copy(poiDistancesM = emptyList())
        repeat(120) {
            advanceTimeBy(1_000)
            sendWay(OLD_WAY)
            // The arrival goes on with the clock.
            send(ValueIds.TIME_OF_ARRIVAL, OLD_WAY.getValue(ValueIds.TIME_OF_ARRIVAL) + it * 1_000)
            for (id in OLD_WAY.keys) assertTrue("$id", seen.getValue(id).last() is Reading.NoData)
            assertTrue("$it s: ${turns.last()}", turns.last().reading is Reading.NoData)
        }
        // No gap at all: they count once the rider is well on.
        send(ValueIds.DISTANCE_TO_DESTINATION, OLD_WAY.values.first() - 250)
        assertTrue(seen.getValue(ValueIds.DISTANCE_TO_DESTINATION).last() is Reading.Live)
    }

    /** A field on a page that is opened between two ways never saw the old number itself. */
    @Test
    fun aFieldThatIsOpenedBetweenTwoWaysKnowsTheOldNumbers() = runTest {
        link.nav.value = DESTINATION_NAV
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        watch(hub, ValueIds.DISTANCE_TO_DESTINATION)
        sendWay(OLD_WAY)
        link.nav.value = NO_ROUTE_NAV
        runCurrent()
        val seen = (OLD_WAY.keys - ValueIds.DISTANCE_TO_DESTINATION).associateWith {
            watch(hub, it)
        }
        link.nav.value = ROUTE
        runCurrent()
        sendWay(OLD_WAY)
        for ((id, readings) in seen) assertTrue("$id", readings.last() is Reading.NoData)
        sendNone(listOf(ValueIds.DISTANCE_TO_DESTINATION))
        sendWay(NEW_WAY)
        sendWay(NEW_WAY)
        for ((id, readings) in seen) {
            assertEquals("$id", Reading.Live(NEW_WAY.getValue(id)), readings.last())
        }
    }

    /**
     * The first way since the app started: nobody knows whether the first number is an old one. It
     * is shown, but nothing counts on from it when the Karoo starts to work out the way.
     */
    @Test
    fun aFirstNumberIsShownAndNotHeldInTheGapOfItsStart() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val seen = OLD_WAY.keys.associateWith { watch(hub, it) }
        send(ValueIds.DISTANCE, 20_000.0)
        link.nav.value = ROUTE
        runCurrent()
        sendWay(OLD_WAY)
        for ((id, number) in OLD_WAY) assertEquals("$id", Reading.Live(number), seen[id]?.last())
        sendNone(OLD_WAY.keys)
        send(ValueIds.DISTANCE, 20_100.0)
        for (id in OLD_WAY.keys) assertTrue("$id", seen.getValue(id).last() is Reading.NoData)
        sendWay(NEW_WAY)
        // From here on a gap is one of this way: they keep their numbers in it.
        sendNone(NEW_WAY.keys)
        for (id in NEW_WAY.keys) assertTrue("$id", seen.getValue(id).last() is Reading.Held)
    }

    /** On a page just opened the streams come in any order, and the gap can follow at once. */
    @Test
    fun aNumberFromBeforeTheRidesDistanceCountsDownToo() = runTest {
        link.nav.value = DESTINATION_NAV
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val distance = watch(hub, ValueIds.DISTANCE_TO_DESTINATION)
        val time = watch(hub, ValueIds.TIME_TO_DESTINATION)
        send(ValueIds.TIME_TO_DESTINATION, 1_500_000.0)
        send(ValueIds.DISTANCE_TO_DESTINATION, 10_000.0)
        send(ValueIds.DISTANCE, 20_000.0)
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        link.send(stream(ValueIds.TIME_TO_DESTINATION).typeId, point())
        send(ValueIds.DISTANCE, 21_000.0)
        assertEquals(9_000.0, distance.number(), 1e-6)
    }

    /** Between two rides the distance of the last one stands still: it says nothing of a gap. */
    @Test
    fun aGapAfterTheRideIsNotHeldForever() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        send(ValueIds.DISTANCE, 40_000.0)
        link.ride.value = RidePhase.IDLE
        runCurrent()
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(12_600.0), seen.last())
        val gap = point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0)
        link.send(DESTINATION.typeId, gap)
        advanceTimeBy(Hold.HOLD_MS + 1_000)
        link.send(DESTINATION.typeId, gap)
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
    }

    /** The speed ends while the distance goes on, and comes back in a gap. */
    @Test
    fun metresFromBeforeTheGapCountToo() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TIME_TO_POI)
        send(ValueIds.AVERAGE_SPEED, 7.0)
        send(ValueIds.DISTANCE, 20_000.0)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(1_800_000.0, seen.number(), 1e-3)
        sendState(ValueIds.AVERAGE_SPEED, StreamSample.Searching)
        send(ValueIds.DISTANCE, 20_210.0)
        link.send(DESTINATION.typeId, destination(59_790.0, onRoute = 1.0))
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        send(ValueIds.AVERAGE_SPEED, 7.0)
        assertEquals(1_770_000.0, seen.number(), 1e-3)
    }

    /** Turn-by-turn is off, so the Karoo works out no way back: the distance stays away. */
    @Test
    fun offABreadcrumbRouteNothingCountsDown() = runTest {
        link.nav.value = ROUTE.copy(breadcrumb = true)
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val poi = watch(hub, ValueIds.DOPPIO_TO_POI)
        val end = watch(hub, ValueIds.DISTANCE_TO_DESTINATION)
        send(ValueIds.DISTANCE, 20_000.0)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(12_600.0), poi.last())
        for (riddenM in 1_000..15_000 step 1_000) {
            link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 0.0))
            send(ValueIds.DISTANCE, 20_000.0 + riddenM)
            assertEquals("$riddenM m", NO_POI_AHEAD, poi.last())
            assertEquals("$riddenM m", 60_000.0, end.number(), 0.0)
        }
        link.send(DESTINATION.typeId, destination(59_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(11_600.0), poi.last())
        assertEquals(59_000.0, end.number(), 0.0)
    }

    /**
     * The time to a POI is a distance over an average speed, which come one after the other: the
     * countdown steps no second back while the average falls by a little (KE-224).
     */
    @Test
    fun aTimeThatIsLeftStepsNoSecondBack() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TIME_TO_POI)
        for (second in 0..60) {
            send(ValueIds.AVERAGE_SPEED, 7.0 - 0.001 * (second % 2))
            link.send(DESTINATION.typeId, destination(60_000.0 - second * 7, onRoute = 1.0))
            runCurrent()
        }
        val times = seen.filterIsInstance<Reading.Live>().map { it.value }
        assertTrue("$times", times.size > 50)
        for ((a, b) in times.zipWithNext()) assertTrue("$a to $b", b <= a)
        assertTrue(times.first() - times.last() > 55_000)
        // A time that really gets longer does so at once: by 1.2 s it is a shake, by 2.5 s not.
        send(ValueIds.AVERAGE_SPEED, 7.0)
        assertEquals(1_740_000.0, seen.number(), 1e-6)
        send(ValueIds.AVERAGE_SPEED, 6.995)
        assertEquals(1_740_000.0, seen.number(), 1e-6)
        send(ValueIds.AVERAGE_SPEED, 6.99)
        assertEquals((12_600 - 420) / 6.99 * 1_000, seen.number(), 1e-6)
        send(ValueIds.AVERAGE_SPEED, 6.5)
        assertEquals((12_600 - 420) / 6.5 * 1_000, seen.number(), 1e-6)
    }

    /**
     * The Karoo repeats the distance of the route before, and no POI value was there to see it. It
     * is read until the gap, as nobody knows it for an old one, but nothing counts on from it.
     */
    @Test
    fun anOldDistanceThatNobodySawIsNotHeldInTheGapOfTheNewRoute() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = NO_ROUTE_NAV
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        send(ValueIds.DISTANCE, 20_000.0)
        link.nav.value = ROUTE
        runCurrent()
        link.send(DESTINATION.typeId, destination(50_000.0, onRoute = 1.0))
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        runCurrent()
        for (riddenM in listOf(10.0, 20.0)) {
            send(ValueIds.DISTANCE, 20_000.0 + riddenM)
            assertEquals(NO_POI_AHEAD, seen.last())
        }
        link.send(DESTINATION.typeId, destination(80_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(15_000.0), seen.last())
        // From here on a gap is one of this route.
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        send(ValueIds.DISTANCE, 20_120.0)
        assertEquals(14_900.0, seen.number(), 0.0)
    }

    /**
     * The first navigation after a restart of the app counts as a start too, and the Karoo knows
     * its way already. The first gap comes much later, and is one like any other.
     */
    @Test
    fun aStartWithoutAGapCountsDownInItsFirstGap() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = NO_ROUTE_NAV
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        send(ValueIds.DISTANCE, 20_000.0)
        link.nav.value = ROUTE
        runCurrent()
        for (riddenM in listOf(0.0, 100.0, 200.0)) {
            send(ValueIds.DISTANCE, 20_000.0 + riddenM)
            link.send(DESTINATION.typeId, destination(60_000.0 - riddenM, onRoute = 1.0))
            runCurrent()
        }
        assertEquals(Reading.Live(12_400.0), seen.last())
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 0.0))
        runCurrent()
        assertEquals(12_400.0, seen.number(), 0.0)
        send(ValueIds.DISTANCE, 20_300.0)
        assertEquals(12_300.0, seen.number(), 0.0)
    }

    /** The new way to a shared place can have no profile. The climb of the old one ends then. */
    @Test
    fun theClimbToASharedPlaceDoesNotWaitForAProfileForEver() = runTest {
        val way = DESTINATION_NAV.copy(onTheWay = true)
        link.ride.value = RidePhase.RECORDING
        link.nav.value = way.copy(routeElevation = listOf(0.0 to 100.0, 4_000.0 to 180.0))
        val seen = watch(hub(), ValueIds.DOPPIO_ASCENT_TO_POI)
        send(ValueIds.DISTANCE, 20_000.0)
        link.send(DESTINATION.typeId, destination(4_000.0, onRoute = 1.0))
        runCurrent()
        link.nav.value = way
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        advanceTimeBy(30_000)
        for (s in 0..12) {
            send(ValueIds.DISTANCE, 20_000.0 + 10 * s)
            link.send(DESTINATION.typeId, destination(9_000.0 - 10 * s, onRoute = 1.0))
            runCurrent()
            if (s < 10) {
                assertEquals("$s s", 80 - 0.2 * s, seen.number(), 1e-6)
            } else {
                assertEquals("$s s", NO_POI_AHEAD, seen.last())
            }
            advanceTimeBy(1_000)
        }
    }

    /** The Karoo takes the old profile away first, before the distance, and brings the new last. */
    @Test
    fun theClimbToASharedPlaceGoesOnUntilTheNewProfileIsThere() = runTest {
        fun way(vararg profile: Pair<Double, Double>) =
            DESTINATION_NAV.copy(onTheWay = true, routeElevation = profile.toList())
        link.ride.value = RidePhase.RECORDING
        link.nav.value = way(0.0 to 100.0, 4_000.0 to 180.0)
        val seen = watch(hub(), ValueIds.DOPPIO_ASCENT_TO_POI)
        send(ValueIds.DISTANCE, 20_000.0)
        link.send(DESTINATION.typeId, destination(4_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(80.0, seen.number(), 1e-6)
        link.nav.value = way()
        runCurrent()
        assertEquals("no profile", 80.0, seen.number(), 1e-6)
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        send(ValueIds.DISTANCE, 20_500.0)
        assertEquals("no distance", 70.0, seen.number(), 1e-6)
        link.send(DESTINATION.typeId, destination(5_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals("the new distance", 70.0, seen.number(), 1e-6)
        link.nav.value = way(0.0 to 100.0, 5_000.0 to 150.0)
        runCurrent()
        assertEquals(Reading.Live(50.0), seen.last())
    }

    /** The end of a navigation, and a destination that is reached, are no gaps. */
    @Test
    fun aDestinationThatIsReachedCountsNoFurther() = runTest {
        link.nav.value = DESTINATION_NAV
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DISTANCE_TO_DESTINATION)
        send(ValueIds.DISTANCE, 1_000.0)
        send(ValueIds.DISTANCE_TO_DESTINATION, 30.0)
        sendState(ValueIds.DISTANCE_TO_DESTINATION, StreamSample.NotAvailable)
        send(ValueIds.DISTANCE, 1_020.0)
        assertEquals(30.0, seen.number(), 0.0)
    }

    /** The distance of the ride says nothing about the number from before its start. */
    @Test
    fun theRidesDistanceDoesNotMakeAnOldNumberOneOfTheRide() = runTest {
        link.nav.value = DESTINATION_NAV
        val seen = watch(hub(), ValueIds.DISTANCE_TO_DESTINATION)
        send(ValueIds.DISTANCE_TO_DESTINATION, 10_000.0)
        link.ride.value = RidePhase.RECORDING
        send(ValueIds.DISTANCE, 0.0)
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        runCurrent()
        assertEquals(NOT_YET, seen.last())
    }

    /** Without the distance of the ride a gap that does not end is none: `--` after the hold. */
    @Test
    fun aPoiValueLosesItsNumberWhenTheDistanceStaysAway() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.DOPPIO_TO_POI)
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 0.0))
        runCurrent()
        val gap = point(DerivedSdkIds.FIELD_ON_ROUTE to 0.0)
        link.send(DESTINATION.typeId, gap)
        runCurrent()
        advanceTimeBy(Hold.HOLD_MS - 1_000)
        runCurrent()
        assertTrue(seen.last() is Reading.Held)
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
        link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
        runCurrent()
        assertEquals(NO_POI_AHEAD, seen.last())
        link.send(DESTINATION.typeId, destination(59_000.0, onRoute = 1.0))
        runCurrent()
        assertEquals(Reading.Live(11_600.0), seen.last())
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
        link.send(DerivedSdkIds.TYPE_CLIMB, climbOf(120.0))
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
        link.send(DerivedSdkIds.TYPE_CLIMB, climbOf(0.0))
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
        link.send(DerivedSdkIds.TYPE_CLIMB, StreamSample.Idle)
        runCurrent()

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

    /**
     * The stream values that need a route, on a loaded one and before their first number: no data
     * yet (`--`), whatever the stream says. Before a route the stream's own reading (`No Route`).
     */
    @Test
    fun aRouteValueWithoutANumberIsNotWithoutARouteOnALoadedOne() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        assertEquals(7, ROUTE_VALUES.size)
        val states = listOf(
            StreamSample.Idle to IDLE,
            StreamSample.Searching to Reading.Searching,
            StreamSample.NotAvailable to Reading.NoSensor,
            point() to Reading.NoData(Why.NO_KEY),
        )
        for (id in ROUTE_VALUES) {
            val seen = watch(hub, id)
            for ((sample, own) in states) {
                sendState(id, sample)
                assertEquals("$id $sample", own, seen.last())
            }
            for ((sample, _) in states) for (nav in listOf(ROUTE, DESTINATION_NAV)) {
                link.nav.value = nav
                sendState(id, sample)
                assertEquals("$id $sample ${nav.kind}", NOT_YET, seen.last())
            }

            // A number is kept as ever while the route is there.
            send(id, 900.0)
            sendState(id, StreamSample.Idle)
            assertEquals("$id", Reading.Held(Reading.Live(900.0), IDLE, null), seen.last())
            link.nav.value = NO_ROUTE_NAV
            runCurrent()
        }
    }

    /**
     * The rider ends the route in the middle of the ride: every value of the way to a POI or to
     * the destination says so, in whichever order the two ends come, what is left to climb and to
     * descend too. A climb value keeps its number.
     */
    @Test
    fun aRouteThatEndedLeavesNoNumberInEitherOrder() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val ways = ValueTableGen.rows.filter { it.gate == Gate.ROUTE }.map { it.id }
        assertEquals(14, ways.size)
        val kept = listOf(ValueIds.DISTANCE_TO_TOP, ValueIds.ELEVATION_TO_TOP)
        val seen = (ways + kept).associateWith { watch(hub, it) }
        val endOfStreams = {
            for (id in ROUTE_VALUES) link.send(stream(id).typeId, StreamSample.Idle)
        }
        val endOfRoute = { link.nav.value = NO_ROUTE_NAV }

        for (ends in listOf(listOf(endOfStreams, endOfRoute), listOf(endOfRoute, endOfStreams))) {
            link.nav.value = PROFILED_ROUTE
            runCurrent()
            // The Karoo works out the way.
            link.send(DESTINATION.typeId, point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0))
            sendRoute()
            // An auto-switch value waits for the numbers of both its sides.
            advanceTimeBy(150)
            runCurrent()
            for (id in ways + kept) {
                assertTrue("$id ${seen[id]?.last()}", seen.getValue(id).last() is Reading.Live)
            }
            ends.first()()
            runCurrent()
            ends.last()()
            // An auto-switch value waits a moment before it says that its number is gone.
            advanceTimeBy(150)
            runCurrent()
            for (id in ways) assertEquals("$id", NO_ROUTE, seen.getValue(id).last())
            for (id in kept) {
                assertTrue("$id", (seen.getValue(id).last() as Reading.Held).last is Reading.Live)
            }

            // The next route is there before its first number: not the last route's.
            link.nav.value = PROFILED_ROUTE
            runCurrent()
            for (id in ways) assertTrue("$id", seen.getValue(id).last() is Reading.NoData)
        }
    }

    /** A route can be loaded and taken away with no ride at all. */
    @Test
    fun aRouteThatEndedBeforeTheRideLeavesNoNumber() = runTest {
        val hub = hub()
        val ids = listOf(ValueIds.DISTANCE_TO_DESTINATION, UP, DOWN)
        val seen = ids.associateWith { watch(hub, it) }
        link.nav.value = ROUTE
        runCurrent()
        for (id in ids) send(id, 900.0)
        for (id in ids) assertEquals("$id", Reading.Live(900.0), seen.getValue(id).last())
        for (id in ids) sendState(id, StreamSample.NotAvailable)
        link.nav.value = NO_ROUTE_NAV
        runCurrent()
        for (id in ids) assertEquals("$id", NO_ROUTE, seen.getValue(id).last())
    }

    /** The first number of the next route can come before the navigation says there is one. */
    @Test
    fun theNextRoutesNumberIsThereAsSoonAsTheRouteIs() = runTest {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = ROUTE
        val seen = watch(hub(), ValueIds.DISTANCE_TO_DESTINATION)
        send(ValueIds.DISTANCE_TO_DESTINATION, 60_000.0)
        link.nav.value = NO_ROUTE_NAV
        runCurrent()
        // The last sample of the old route is late, and the stream ends after it.
        send(ValueIds.DISTANCE_TO_DESTINATION, 59_990.0)
        assertEquals(NO_ROUTE, seen.last())
        sendState(ValueIds.DISTANCE_TO_DESTINATION, StreamSample.Idle)
        assertEquals(NO_ROUTE, seen.last())

        link.nav.value = DESTINATION_NAV
        runCurrent()
        assertEquals(NOT_YET, seen.last())
        link.nav.value = NO_ROUTE_NAV
        runCurrent()
        send(ValueIds.DISTANCE_TO_DESTINATION, 5_000.0)
        assertEquals(NO_ROUTE, seen.last())
        link.nav.value = ROUTE
        runCurrent()
        assertEquals(Reading.Live(5_000.0), seen.last())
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
        val time = testScheduler.currentTime
        val taken = RideMemory(80.0, rideTimeMs = 60_000, wallMs = time, boot = BOOT, upMs = time)
        assertEquals(taken, runtime.ride.value)
        assertEquals(1, kv.writes.size)

        send(ValueIds.RIDE_TIME, 120_000.0)
        assertEquals(1, kv.writes.size)
        send(ValueIds.BATTERY_PERCENT, 78.0)
        assertEquals(2, kv.writes.size)
        send(ValueIds.RIDE_TIME, 150_000.0)
        assertEquals("the level is the same", 2, kv.writes.size)
        assertEquals(120.0, (drain.last() as Reading.Live).value, 1e-9)
        assertTrue(left.last() is Reading.Live)

        // Charged on the way: taken again at the new level.
        send(ValueIds.BATTERY_PERCENT, 85.0)
        assertEquals(85.0, runtime.ride.value?.batteryPct)
        assertNull(runtime.ride.value?.stepPct)
        assertEquals(3, kv.writes.size)

        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertNull(runtime.ride.value)
        assertEquals(4, kv.writes.size)
    }

    /** The first GPS fix sets the clock by three hours: DRAIN goes on from the ride's start. */
    @Test
    fun aClockThatIsSetDuringTheRideKeepsTheMemory() = runTest {
        var setBy = 0L
        link.ride.value = RidePhase.RECORDING
        val drain = watch(hub { testScheduler.currentTime + setBy }, ValueIds.DOPPIO_DRAIN)
        send(ValueIds.BATTERY_PERCENT, 80.0)
        send(ValueIds.RIDE_TIME, 0.0)
        val taken = runtime.ride.value

        advanceTimeBy(600_000)
        setBy = 3 * 3_600_000
        send(ValueIds.RIDE_TIME, 600_000.0)
        send(ValueIds.BATTERY_PERCENT, 78.0)
        assertEquals(taken?.copy(stepPct = 78.0, stepRideMs = 600_000), runtime.ride.value)
        assertEquals(12.0, (drain.last() as Reading.Live).value, 1e-9)
    }

    /**
     * A failure inside a value's loop: no old number stays as live, the log names it once, and
     * the next number is there again. A stream value fails on its sample, DRAIN on the store.
     */
    @Test
    fun aFailureLeavesNoDataAndTheReadingsGoOn() = runTest {
        val speed = watch(hub(), ValueIds.SPEED)
        send(ValueIds.SPEED, 7.0)
        repeat(2) {
            sendState(ValueIds.SPEED, StreamSample.Streaming(Unreadable))
            assertEquals(NOT_YET, speed.last())
            send(ValueIds.SPEED, 8.0)
            assertEquals(Reading.Live(8.0), speed.last())
        }
        assertEquals(listOf("E value.failed id=SPEED"), log.lines)
    }

    @Test
    fun aStoreThatFailsLeavesTheMemorysValuesRunning() = runTest {
        var fails = true
        val broken = object : KeyValue by kv {
            override fun write(changes: Map<String, Any?>) {
                if (fails) throw IllegalStateException("no store")
                kv.write(changes)
            }
        }
        link.ride.value = RidePhase.RECORDING
        val hub = ValueHub(
            link,
            catalogue,
            RuntimeStore(broken),
            now = { testScheduler.currentTime },
            sinceBoot = { BootTime(BOOT, testScheduler.currentTime) },
            backgroundScope,
            log,
        )
        val drain = watch(hub, ValueIds.DOPPIO_DRAIN)
        send(ValueIds.BATTERY_PERCENT, 80.0)
        send(ValueIds.RIDE_TIME, 0.0)
        assertEquals(NOT_YET, drain.last())
        assertEquals(1, log.lines.size)

        fails = false
        advanceTimeBy(600_000)
        send(ValueIds.RIDE_TIME, 600_000.0)
        send(ValueIds.BATTERY_PERCENT, 78.0)
        assertEquals(12.0, (drain.last() as Reading.Live).value, 1e-9)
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
        advanceTimeBy(600_000)
        send(ValueIds.BATTERY_PERCENT, 80.0)
        send(ValueIds.RIDE_TIME, 600_000.0)
        assertEquals(stored, runtime.ride.value)
        assertEquals(1, kv.writes.size)

        link.ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(stored.copy(stepPct = 80.0, stepRideMs = 600_000), runtime.ride.value)
        assertEquals(2, kv.writes.size)
        val drain = watch(hub, ValueIds.DOPPIO_DRAIN)
        assertEquals(12.0, (drain.last() as Reading.Live).value, 1e-9)
    }

    /**
     * The average on a climb (KE-233) counts from the foot, also where its field starts higher up,
     * as in the climb drawer: the pin saw the foot. Between two climbs the last one's stays.
     */
    @Test
    fun aClimbsAverageCountsFromItsFootBeforeItsFieldIsThere() = runTest {
        val hub = hub()
        hub.pin(setOf(ValueIds.DOPPIO_CLIMB_AVG_SPEED))
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        runCurrent()
        fun ride(metres: Double, seconds: Int, onClimb: Double?) {
            val foot = point(DerivedSdkIds.FIELD_DISTANCE_FROM_BOTTOM to (onClimb ?: 0.0))
            link.send(
                DerivedSdkIds.TYPE_CLIMB,
                if (onClimb == null) StreamSample.NotAvailable else foot,
            )
            send(ValueIds.ELAPSED_TIME, seconds * 1_000.0)
            send(ValueIds.DISTANCE, metres)
        }
        ride(9_000.0, seconds = 1_200, onClimb = null)
        assertNull(runtime.climb)
        ride(10_000.0, seconds = 1_400, onClimb = 0.0)
        ride(11_000.0, seconds = 1_600, onClimb = 1_000.0)

        val seen = watch(hub, ValueIds.DOPPIO_CLIMB_AVG_SPEED)
        assertEquals(5.0, (seen.last() as Reading.Live).value, 0.05)
        ride(14_000.0, seconds = 1_700, onClimb = null)
        val held = seen.last() as Reading.Held
        assertEquals(5.0, held.last.value, 0.05)
        ride(15_000.0, seconds = 1_800, onClimb = 0.0)
        ride(15_400.0, seconds = 2_000, onClimb = 400.0)
        assertEquals(2.0, (seen.last() as Reading.Live).value, 0.05)

        link.ride.value = RidePhase.IDLE
        runCurrent()
        assertNull(runtime.climb)
        assertTrue(seen.last() is Reading.NoData)
    }

    /**
     * The lowest, highest and average temperature (KE-240) follow the whole ride while no page
     * shows them, the three from one memory, and a restart of the app goes on with them.
     */
    @Test
    fun theTemperaturesOfTheRideAreFollowedWithoutTheirFields() = runTest {
        val ids = listOf(
            ValueIds.DOPPIO_MIN_TEMPERATURE, ValueIds.DOPPIO_MAX_TEMPERATURE,
            ValueIds.DOPPIO_AVG_TEMPERATURE,
        )
        link.ride.value = RidePhase.RECORDING
        var metres = 0.0
        var seconds = 0
        fun ride(steps: Int, air: Double, step: Double = 70.0) = repeat(steps) {
            advanceTimeBy(10_000)
            seconds += 10
            metres += step
            send(ValueIds.TEMPERATURE, air)
            send(ValueIds.RIDE_TIME, seconds * 1_000.0)
            send(ValueIds.DISTANCE, metres)
        }
        val first = hub()
        first.pin(ids.toSet())
        runCurrent()
        ride(30, air = 20.0)
        assertEquals("it waits", Reading.NoData(Why.NOT_YET), watch(first, ids[1], true).last())
        assertEquals(Reading.Live(20.0), watch(first, ids[1]).last())
        ride(10, air = 20.0)
        ride(10, air = 15.0)
        first.pin(emptySet())

        val next = ValueHub(
            link, catalogue, RuntimeStore(kv), { testScheduler.currentTime }, { null },
            backgroundScope, log,
        )
        next.pin(ids.toSet())
        runCurrent()
        val watched = listOf(false, true).associateWith { trimmed ->
            ids.map { watch(next, it, trimmed) to watchShown(next, it, trimmed) }
        }
        fun seen(trimmed: Boolean) = watched.getValue(trimmed).map { (readings, shown) ->
            assertEquals(readings.last(), shown.last().reading)
            (readings.last() as Reading.Live).value
        }
        ride(10, air = 10.0)
        assertEquals(listOf(10.0, 20.0), seen(trimmed = true).take(2))
        assertEquals(15.0, seen(trimmed = true)[2], 0.4)
        assertEquals("the first five minutes count too", 17.5, seen(trimmed = false)[2], 0.2)

        // Half an hour in a warm room that nobody paused: one field counts it, the other does not.
        ride(1, air = 10.0, step = 0.0)
        ride(180, air = 24.0, step = 0.0)
        assertEquals(listOf(10.0, 20.0), seen(trimmed = true).take(2))
        assertEquals(listOf(10.0, 24.0), seen(trimmed = false).take(2))

        link.ride.value = RidePhase.IDLE
        runCurrent()
        for ((readings, _) in watched.values.flatten()) {
            assertEquals(Reading.NoData(Why.NOT_YET), readings.last())
        }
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
            sinceBoot = { BootTime(BOOT, testScheduler.currentTime) },
            backgroundScope,
            log,
        )
        hub.pin(setOf(ValueIds.DOPPIO_DRAIN))
        advanceTimeBy(600_000)
        replaying.send(stream(ValueIds.BATTERY_PERCENT), 80.0)
        replaying.send(stream(ValueIds.RIDE_TIME), 600_000.0)
        runCurrent()
        val stepped = stored.copy(stepPct = 80.0, stepRideMs = 600_000)
        assertEquals(stepped, runtime.ride.value)

        val left = watch(hub, ValueIds.DOPPIO_BATTERY_LEFT)
        assertEquals(stepped, runtime.ride.value)
        assertEquals(2, kv.writes.size)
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

    /**
     * The Karoo sends the time to the next day's sunset for a few seconds after this one, then
     * nothing for an hour. The countdown goes on, second by second.
     */
    @Test
    fun theTimeToTheSunRunsOnWhileItsStreamIsSilent() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val seen = watch(hub, ValueIds.TIME_TO_SUNSET)
        send(ValueIds.TIME_TO_SUNSET, 86_372_000.0)
        advanceTimeBy(10_000)
        sendState(ValueIds.TIME_TO_SUNSET, StreamSample.Idle)
        assertEquals(heldAt(86_362_000.0), seen.last())
        advanceTimeBy(600_000)
        runCurrent()
        assertEquals(heldAt(85_762_000.0), seen.last())

        // The Karoo's own number is back.
        send(ValueIds.TIME_TO_SUNSET, 85_000_000.0)
        assertEquals(Reading.Live(85_000_000.0), seen.last())
    }

    /** The rider turns the page in that hour: the new field goes on from the old one's number. */
    @Test
    fun aNewFieldTakesTheSunsCountdownOver() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val first = backgroundScope.launch { hub.reading(ValueIds.TIME_TO_SUNRISE).collect() }
        runCurrent()
        send(ValueIds.TIME_TO_SUNRISE, 9_000_000.0)
        first.cancel()
        advanceTimeBy(1_000_000)

        val second = watch(hub, ValueIds.TIME_TO_SUNRISE)
        sendState(ValueIds.TIME_TO_SUNRISE, StreamSample.Idle)
        assertEquals(heldAt(8_000_000.0), second.last())
    }

    /** The sun goes down after the last number, and the rider sees the value again after that. */
    @Test
    fun theCountdownGoesOnToTheNextDaysSunset() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val first = backgroundScope.launch { hub.reading(ValueIds.TIME_TO_SUNSET).collect() }
        runCurrent()
        send(ValueIds.TIME_TO_SUNSET, 7_200_000.0)
        first.cancel()
        advanceTimeBy(3 * 3_600_000)

        val second = watch(hub, ValueIds.TIME_TO_SUNSET)
        sendState(ValueIds.TIME_TO_SUNSET, StreamSample.Idle)
        assertEquals(heldAt(23.0 * 3_600_000), second.last())
    }

    @Test
    fun aRideThatStartsOrEndsLeavesTheSunsCountdown() = runTest {
        val seen = watch(hub(), ValueIds.TIME_TO_SUNSET)
        send(ValueIds.TIME_TO_SUNSET, 80_000_000.0)
        sendState(ValueIds.TIME_TO_SUNSET, StreamSample.Idle)
        for ((k, phase) in listOf(RidePhase.RECORDING, RidePhase.IDLE).withIndex()) {
            link.ride.value = phase
            advanceTimeBy(600_000)
            runCurrent()
            assertEquals("$phase", heldAt(80_000_000.0 - (k + 1) * 600_000), seen.last())
        }
    }

    /** The first GPS fix sets the clock by hours. The time since the device's start goes on. */
    @Test
    fun aClockThatIsSetDoesNotMoveTheSunsCountdown() = runTest {
        var setBy = 0L
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub { testScheduler.currentTime + setBy }, ValueIds.TIME_TO_SUNSET)
        send(ValueIds.TIME_TO_SUNSET, 80_000_000.0)
        sendState(ValueIds.TIME_TO_SUNSET, StreamSample.Idle)
        advanceTimeBy(500)
        setBy = 3 * 3_600_000
        advanceTimeBy(599_500)
        runCurrent()
        assertEquals(heldAt(79_400_000.0), seen.last())
    }

    /** The Karoo's silence lasts an hour. A number from half a day ago is no start. */
    @Test
    fun aNewFieldTakesNoOldCountdownOver() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val first = backgroundScope.launch { hub.reading(ValueIds.TIME_TO_SUNRISE).collect() }
        runCurrent()
        send(ValueIds.TIME_TO_SUNRISE, 9_000_000.0)
        first.cancel()
        advanceTimeBy(12 * 3_600_000)

        val second = watch(hub, ValueIds.TIME_TO_SUNRISE)
        sendState(ValueIds.TIME_TO_SUNRISE, StreamSample.Idle)
        assertEquals(IDLE, second.last())
    }

    /** Only a countdown to the sun runs by the clock: the way to the destination is ridden. */
    @Test
    fun aKeptTimeToTheDestinationStandsStill() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watch(hub(), ValueIds.TIME_TO_DESTINATION)
        send(ValueIds.TIME_TO_DESTINATION, 9_000_000.0)
        sendState(ValueIds.TIME_TO_DESTINATION, StreamSample.Idle)
        advanceTimeBy(600_000)
        assertEquals(heldAt(9_000_000.0), seen.last())
    }

    // The auto-switch values (KE-184).

    /** The side turns, and with it the value that is shown: its id, so its name and icon too. */
    @Test
    fun anAutoSwitchValueShowsTheSideItsRulePicks() = runTest {
        link.ride.value = RidePhase.RECORDING
        val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_CLIMB_LEFT)
        assertEquals(listOf(UP to NOT_YET), seen.pairs())

        send(UP, 600.0)
        send(DOWN, 640.0)
        assertEquals("not from one of them", listOf(UP to NOT_YET), seen.pairs())
        advanceTimeBy(150)
        assertEquals(UP to Reading.Live(600.0), seen.pairs().last())
        send(UP, 40.0)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(DOWN to Reading.Live(640.0), seen.pairs().last())
        send(DOWN, 639.0)
        val at = "at once on the side that shows"
        assertEquals(at, DOWN to Reading.Live(639.0), seen.pairs().last())
    }

    /**
     * Another route, or the next stop, sends its two numbers one after the other. In between, a
     * new number stands beside an old one: no side shows from such a pair, and none is remembered,
     * whichever number is first and whichever side is on.
     */
    @Test
    fun aSideFromTwoWaysNeverShows() = runTest {
        // What is left before, and on the next way. The next way starts with its climb.
        val ways = listOf(
            // 45 up beside the old 640 down is a descent.
            (600.0 to 640.0) to (45.0 to 300.0),
            // 40 up beside the new 700 down is a descent.
            (40.0 to 100.0) to (200.0 to 700.0),
            // Down at one stop: no climb is left beside the new descent.
            (0.0 to 60.0) to (310.0 to 120.0),
            // The climb is too small to be another way by itself.
            (0.0 to 60.0) to (29.0 to 200.0),
        )
        for ((old, new) in ways) for (first in listOf(UP, DOWN)) {
            val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_CLIMB_LEFT)
            send(UP, old.first)
            send(DOWN, old.second)
            advanceTimeBy(1_000)
            runCurrent()
            val before = seen.size
            if (first == UP) send(UP, new.first) else send(DOWN, new.second)
            advanceTimeBy(20)
            runCurrent()
            if (first == UP) send(DOWN, new.second) else send(UP, new.first)
            advanceTimeBy(5_000)
            runCurrent()
            val after = seen.pairs().drop(before)
            val at = "$old to $new, $first first: $after"
            assertTrue(at, after.isNotEmpty() && after.all { it.first == UP })
            assertEquals(at, UP to Reading.Live(new.first), after.last())
        }
    }

    /**
     * The old way ended on its descent, and the next one starts with a climb. Its first number is
     * that of the descent again: it waits for the climb's, as at the start of a field.
     */
    @Test
    fun theNextWayDoesNotStartOnTheSideOfTheOldOne() = runTest {
        link.nav.value = ROUTE
        link.ride.value = RidePhase.RECORDING
        val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_CLIMB_LEFT)
        send(UP, 5.0)
        send(DOWN, 200.0)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(DOWN to Reading.Live(200.0), seen.pairs().last())

        link.nav.value = DESTINATION_NAV
        for (id in listOf(UP, DOWN)) sendState(id, point())
        advanceTimeBy(1_000)
        runCurrent()
        val before = seen.size
        send(DOWN, 900.0)
        advanceTimeBy(16)
        runCurrent()
        send(UP, 600.0)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(UP to Reading.Live(600.0)), seen.pairs().drop(before))
    }

    /** The numbers a gap counts on by itself are not the way's: a real one after it may be more. */
    @Test
    fun aGapDoesNotTurnTheSideOfTheWayToAPoi() = runTest {
        // Up 8 m and down 90 m to the POI at 5 km: all of the drop is in the first 2 km.
        val heights = listOf(0.0 to 100.0, 2_000.0 to 10.0, 4_000.0 to 10.0, 5_000.0 to 18.0)
        link.nav.value = NavSnapshot(
            NavKind.ROUTE, 10_000.0, false, listOf(5_000.0), routeElevation = heights,
        )
        link.ride.value = RidePhase.RECORDING
        val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_CLIMB_TO_POI)
        suspend fun leftM(m: Double?) {
            link.send(
                DESTINATION.typeId,
                if (m == null) point(DerivedSdkIds.FIELD_ON_ROUTE to 1.0) else destination(m, 1.0),
            )
            advanceTimeBy(150)
            runCurrent()
        }
        send(ValueIds.DISTANCE, 0.0)
        leftM(10_000.0)
        assertEquals(ValueIds.DOPPIO_DESCENT_TO_POI, seen.last().id)
        // 72 m: too little to take the field, enough to keep it.
        leftM(9_600.0)
        assertEquals(ValueIds.DOPPIO_DESCENT_TO_POI, seen.last().id)
        leftM(null)
        send(ValueIds.DISTANCE, 1_400.0)
        advanceTimeBy(150)
        runCurrent()
        leftM(9_550.0)
        assertEquals(ValueIds.DOPPIO_DESCENT_TO_POI, seen.last().id)
    }

    /** A side alone shows after the short wait: nothing waits for one that stays silent. */
    @Test
    fun oneSideAloneShows() = runTest {
        val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_CLIMB_LEFT)
        send(DOWN, 200.0)
        advanceTimeBy(150)
        runCurrent()
        assertEquals(DOWN to Reading.Live(200.0), seen.pairs().last())
        send(UP, 500.0)
        advanceTimeBy(150)
        runCurrent()
        assertEquals(UP to Reading.Live(500.0), seen.pairs().last())
    }

    /**
     * The sunset passes in the middle of a ride with nothing new from its stream: the sunrise shows
     * by itself, and the sunset again once its stream has tomorrow's.
     */
    @Test
    fun aClockValueTurnsWhenItsEventIsOver() = runTest {
        val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_SUN)
        val sunset = 3_600_000.0
        val sunrise = 40_000_000.0
        send(ValueIds.SUNSET, sunset)
        send(ValueIds.SUNRISE, sunrise)
        advanceTimeBy(150)
        assertEquals(ValueIds.SUNSET to Reading.Live(sunset), seen.pairs().last())
        advanceTimeBy(3_600_000 - testScheduler.currentTime)
        runCurrent()
        assertEquals("not before", ValueIds.SUNSET, seen.last().id)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(ValueIds.SUNRISE to Reading.Live(sunrise), seen.pairs().last())

        send(ValueIds.SUNSET, sunset + DAY_MS)
        advanceTimeBy(1_000)
        assertEquals("the sunrise is first", ValueIds.SUNRISE, seen.last().id)
        send(ValueIds.SUNRISE, sunrise + DAY_MS)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(ValueIds.SUNSET to Reading.Live(sunset + DAY_MS), seen.pairs().last())
    }

    /**
     * In the evening the sunrise can still be this morning's: it is the next one, and the time to
     * it is counted to tomorrow's, not below 0.
     */
    @Test
    fun aSunriseThatIsOverIsTomorrows() = runTest {
        val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_TIME_TO_SUN)
        send(ValueIds.TIME_TO_SUNSET, 70_000_000.0)
        send(ValueIds.TIME_TO_SUNRISE, -44_000_000.0)
        advanceTimeBy(150)
        runCurrent()
        assertEquals(ValueIds.TIME_TO_SUNRISE to Reading.Live(42_400_000.0), seen.pairs().last())
        sendState(ValueIds.TIME_TO_SUNRISE, StreamSample.Idle)
        advanceTimeBy(10_150)
        runCurrent()
        val held = seen.last().reading as Reading.Held
        val passed = 42_400_000.0 - held.last.value
        assertTrue("a kept one runs on, by $passed ms", passed in 10_000.0..11_000.0)
    }

    /** With nothing new from either stream all night, the field turns at the sunrise too. */
    @Test
    fun theClockTurnsAtTheEventOfTheNextDay() = runTest {
        val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_SUN)
        val sunrise = 1_000.0
        val sunset = 40_000_000.0
        send(ValueIds.SUNRISE, sunrise)
        send(ValueIds.SUNSET, sunset)
        val times = mapOf(
            sunrise + 1_000 to ValueIds.SUNSET,
            sunset + 1_000 to ValueIds.SUNRISE,
            sunrise + DAY_MS - 1_000 to ValueIds.SUNRISE,
            sunrise + DAY_MS + 1_000 to ValueIds.SUNSET,
        )
        for ((at, side) in times) {
            advanceTimeBy(at.toLong() - testScheduler.currentTime)
            runCurrent()
            assertEquals("at $at", side, seen.last().id)
        }
    }

    /** What the last ride showed is no reason for this one. */
    @Test
    fun aRideThatStartsChoosesAgain() = runTest {
        val seen = watchShown(hub(), ValueIds.DOPPIO_AUTO_CLIMB_LEFT)
        send(UP, 40.0)
        send(DOWN, 400.0)
        advanceTimeBy(1_000)
        send(DOWN, 300.0)
        advanceTimeBy(1_000)
        assertEquals("the descent keeps the field", DOWN, seen.last().id)
        link.ride.value = RidePhase.RECORDING
        send(UP, 40.0)
        send(DOWN, 300.0)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(UP to Reading.Live(40.0), seen.pairs().last())
    }

    /**
     * The ride ends on the way down, and its last numbers are still there for a moment. They choose
     * no side for what comes next.
     */
    @Test
    fun aRideThatEndsForgetsTheSide() = runTest {
        link.ride.value = RidePhase.RECORDING
        val hub = hub()
        val seen = watchShown(hub, ValueIds.DOPPIO_AUTO_CLIMB_LEFT)
        send(UP, 10.0)
        send(DOWN, 300.0)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(DOWN, seen.last().id)
        link.ride.value = RidePhase.IDLE
        runCurrent()
        for (id in listOf(UP, DOWN)) link.send(stream(id).typeId, StreamSample.Idle)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals("as if nothing had shown", UP, seen.last().id)
    }

    /**
     * The rider looks at another page for a minute. The field comes back on its side: from these
     * numbers alone it would be the climb. Another ride in between has a choice of its own.
     */
    @Test
    fun aFieldThatWasOffScreenComesBackOnItsSide() = runTest {
        for (anotherRide in listOf(false, true)) {
            link.ride.value = RidePhase.RECORDING
            val hub = hub()
            val seen = mutableListOf<ShownReading>()
            val page = launch { hub.shown(ValueIds.DOPPIO_AUTO_CLIMB_LEFT).toList(seen) }
            runCurrent()
            send(UP, 40.0)
            send(DOWN, 400.0)
            advanceTimeBy(1_000)
            send(DOWN, 300.0)
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(DOWN, seen.last().id)
            page.cancel()
            advanceTimeBy(60_000)
            runCurrent()
            assertEquals("the streams are closed", 0, collectors(UP))
            if (anotherRide) {
                link.ride.value = RidePhase.IDLE
                runCurrent()
                link.ride.value = RidePhase.RECORDING
                runCurrent()
            }
            val back = mutableListOf<ShownReading>()
            val again = launch { hub.shown(ValueIds.DOPPIO_AUTO_CLIMB_LEFT).toList(back) }
            runCurrent()
            if (!anotherRide) assertEquals("at once", listOf(DOWN to NOT_YET), back.pairs())
            send(UP, 39.0)
            send(DOWN, 290.0)
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(if (anotherRide) UP else DOWN, back.last().id)
            again.cancel()
            advanceTimeBy(60_000)
            runCurrent()
        }
    }

    /** Two fields with one auto-switch value share its choice and its streams. */
    @Test
    fun fieldsWithOneAutoSwitchValueShareItsSide() = runTest {
        val hub = hub()
        val a = watchShown(hub, ValueIds.DOPPIO_AUTO_CLIMB_LEFT)
        send(UP, 40.0)
        send(DOWN, 400.0)
        advanceTimeBy(1_000)
        send(DOWN, 300.0)
        advanceTimeBy(1_000)
        val b = watchShown(hub, ValueIds.DOPPIO_AUTO_CLIMB_LEFT)
        assertEquals(1, collectors(UP))
        assertEquals(a.last(), b.last())
        assertEquals(DOWN, b.last().id)
        assertEquals(Reading.Live(300.0), watch(hub, ValueIds.DOPPIO_AUTO_CLIMB_LEFT).last())
    }

    /** Any other value is shown as itself. */
    @Test
    fun aValueThatDoesNotSwitchIsShownAsItself() = runTest {
        val seen = watchShown(hub(), ValueIds.SPEED)
        send(ValueIds.SPEED, 7.0)
        assertEquals(
            listOf(ValueIds.SPEED to NOT_YET, ValueIds.SPEED to Reading.Live(7.0)),
            seen.pairs(),
        )
    }

    /** What [id] shows, collected from now on. */
    private fun TestScope.watchShown(
        hub: ValueHub,
        id: ValueId,
        trimmed: Boolean = false,
    ): List<ShownReading> {
        val seen = mutableListOf<ShownReading>()
        backgroundScope.launch { hub.shown(id, trimmed).toList(seen) }
        runCurrent()
        return seen
    }

    private fun List<ShownReading>.pairs() = map { it.id to it.reading }

    /** [now] is the wall clock: by default it runs with the test's time, as the device's does. */
    private fun TestScope.hub(now: () -> Long = { testScheduler.currentTime }) = ValueHub(
        link,
        catalogue,
        runtime,
        now,
        sinceBoot = { BootTime(BOOT, testScheduler.currentTime) },
        backgroundScope,
        log,
    )

    /** The readings of [id] so far, collected from now on. */
    private fun TestScope.watch(
        hub: ValueHub,
        id: ValueId,
        trimmed: Boolean = false,
    ): List<Reading> {
        val seen = mutableListOf<Reading>()
        backgroundScope.launch { hub.reading(id, trimmed).toList(seen) }
        runCurrent()
        return seen
    }

    /** The number the last reading shows, live or kept. */
    private fun List<Reading>.number(): Double = when (val last = last()) {
        is Reading.Live -> last.value
        is Reading.Held -> last.last.value
        else -> throw AssertionError("$last")
    }

    private fun row(id: ValueId) = requireNotNull(catalogue.byId(id))

    private fun stream(id: ValueId) = row(id).source as SourceDef.Stream

    /** A point of [id]'s stream with its number, as the Karoo sends it. */
    private fun TestScope.send(id: ValueId, value: Double) {
        link.send(stream(id).typeId, point(stream(id).fieldId to value))
        runCurrent()
    }

    /** One point of every stream a value of a route or a climb reads. */
    private fun TestScope.sendRoute() {
        link.send(DESTINATION.typeId, destination(60_000.0, onRoute = 1.0))
        for (id in ROUTE_VALUES - ValueIds.DISTANCE_TO_DESTINATION) send(id, 900.0)
        send(ValueIds.AVERAGE_SPEED, 8.0)
        send(ValueIds.CLOCK_TIME, 61_200_000.0)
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

    /** The values of a data point that cannot be read. */
    private object Unreadable : AbstractMap<String, Double>() {
        override val entries: Set<Map.Entry<String, Double>>
            get() = throw IllegalStateException("no values")
    }

    private fun destination(leftM: Double, onRoute: Double) = point(
        DESTINATION.fieldId to leftM,
        DerivedSdkIds.FIELD_ON_ROUTE to onRoute,
    )

    private companion object {
        /** What the rider's legs make: 0 when they rest. */
        val LEGS = listOf(
            ValueIds.POWER,
            ValueIds.SMOOTHED_3S_AVERAGE_POWER,
            ValueIds.SMOOTHED_10S_AVERAGE_POWER,
            ValueIds.POWER_TO_WEIGHT,
            ValueIds.CADENCE,
        )

        /** The values of the way to its end, on one way and on the next. */
        val OLD_WAY = mapOf(
            ValueIds.DISTANCE_TO_DESTINATION to 14_000.0,
            ValueIds.TIME_TO_DESTINATION to 2_000_000.0,
            ValueIds.TIME_OF_ARRIVAL to 1_800_002_000_000.0,
            ValueIds.ELEVATION_REMAINING to 5.0,
            ValueIds.DESCENT_REMAINING to 9.0,
        )
        val NEW_WAY = mapOf(
            ValueIds.DISTANCE_TO_DESTINATION to 73_000.0,
            ValueIds.TIME_TO_DESTINATION to 9_000_000.0,
            ValueIds.TIME_OF_ARRIVAL to 1_800_009_000_000.0,
            ValueIds.ELEVATION_REMAINING to 640.0,
            ValueIds.DESCENT_REMAINING to 610.0,
        )

        /** The two sides of what is left to climb. */
        val UP = ValueIds.ELEVATION_REMAINING
        val DOWN = ValueIds.DESCENT_REMAINING
        const val DAY_MS = 86_400_000.0

        /** The device's start all tests are in. */
        const val BOOT = 7L

        val NOT_YET = Reading.NoData(Why.NOT_YET)
        val NO_LAP_YET = Reading.NoData(Why.NO_LAP_YET)
        val NO_POI_AHEAD = Reading.NoData(Why.NO_POI_AHEAD)
        val NO_ROUTE = Reading.NoData(Why.NO_ROUTE)
        val IDLE = Reading.NoData(Why.IDLE)

        /** A route of 80 km with POIs at 15 km and 32.6 km. */
        val ROUTE = NavSnapshot(NavKind.ROUTE, 80_000.0, false, listOf(15_000.0, 32_600.0))

        /** The same one with its profile, for the ascent and the descent to a POI. */
        val PROFILED_ROUTE = ROUTE.copy(routeElevation = listOf(0.0 to 100.0, 80_000.0 to 900.0))
        val NO_ROUTE_NAV = NavSnapshot(NavKind.IDLE, null, false, emptyList())
        val DESTINATION_NAV = NavSnapshot(NavKind.DESTINATION, null, false, emptyList())

        val DESTINATION = ValueTableGen.rows.single { it.id == ValueIds.DISTANCE_TO_DESTINATION }
            .source as SourceDef.Stream

        /** The stream values that need a route: TO DEST and its kind, and two of a climb. */
        val ROUTE_VALUES = ValueTableGen.rows
            .filter { it.needs == Need.ROUTE && it.source is SourceDef.Stream }
            .map { it.id }

        fun point(vararg values: Pair<String, Double>) =
            StreamSample.Streaming(mapOf("ANOTHER_FIELD_ID" to 3.0, *values))

        /** A number that is kept while its stream says it is idle. */
        fun heldAt(value: Double) = Reading.Held(Reading.Live(value), IDLE, null)

        /** A point of the climb's stream 20 m above the bottom of a climb of [height] metres. */
        fun climbOf(height: Double) = point(
            DerivedSdkIds.FIELD_ELEVATION_FROM_BOTTOM to 20.0,
            "FIELD_ELEVATION_TO_TOP_ID" to height - 20.0,
        )

        /** A sunrise and a sunset, as epoch ms: any two instants of one day will do. */
        const val RISE_MS = 1_800_000_000_000.0
        const val SET_MS = RISE_MS + 8 * 3_600_000.0

        /** A point of a sun stream with exactly the keys a Karoo sends: its time and its type. */
        fun sun(key: String, value: Double, type: Double) =
            StreamSample.Streaming(mapOf(key to value, "FIELD_SUN_TYPE_ID" to type))
    }
}

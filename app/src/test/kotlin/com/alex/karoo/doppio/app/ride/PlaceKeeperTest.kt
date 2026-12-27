package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.NightIdle
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.sun.LastPlace
import com.alex.karoo.doppio.app.core.sun.Place
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.karoo.FakeKarooLink
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import com.alex.karoo.doppio.app.store.RuntimeStore
import io.hammerhead.karooext.models.DataType
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where the last ride was, for Doppio's own sunset (KE-176): when it is asked and what is kept. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlaceKeeperTest {
    private val link = FakeKarooLink()
    private val app = MutableStateFlow(AppSettings())
    private val locale = FakeLocale().apply { timeZone = ZoneId.of("Europe/Warsaw") }
    private val runtime = RuntimeStore(MemoryKeyValue())

    private fun TestScope.start() {
        backgroundScope.launch { PlaceKeeper(link, app, locale, runtime).run() }
        runCurrent()
    }

    private fun TestScope.ride(phase: RidePhase) {
        link.ride.value = phase
        runCurrent()
    }

    private fun TestScope.at(lat: Double?, lng: Double?) {
        val values = listOfNotNull(
            lat?.let { DataType.Field.LOC_LATITUDE to it },
            lng?.let { DataType.Field.LOC_LONGITUDE to it },
        ).toMap()
        link.send(DataType.Type.LOCATION, StreamSample.Streaming(values))
        runCurrent()
    }

    @Test
    fun aRidesFirstPlaceIsKeptAsAWholeDegreeWithTheZone() = runTest {
        start()
        ride(RidePhase.RECORDING)
        at(49.84, 24.03)
        assertEquals(LastPlace(Place(50, 24), "Europe/Warsaw"), runtime.place)
        at(10.0, 10.0)
        assertEquals("once a ride", Place(50, 24), runtime.place?.place)
        ride(RidePhase.PAUSED)
        at(10.0, 10.0)
        assertEquals("a pause is the same ride", Place(50, 24), runtime.place?.place)
        ride(RidePhase.IDLE)
        ride(RidePhase.RECORDING)
        at(-33.9, 18.4)
        assertEquals("the next ride has its own", Place(-34, 18), runtime.place?.place)
    }

    /** After a flight the Karoo may learn its new zone only once the ride has begun. */
    @Test
    fun aNewZoneInTheRideAsksForThePlaceAgain() = runTest {
        start()
        ride(RidePhase.RECORDING)
        at(28.3, -16.4)
        assertEquals(LastPlace(Place(28, -16), "Europe/Warsaw"), runtime.place)
        locale.timeZone = ZoneId.of("Atlantic/Canary")
        locale.tell()
        runCurrent()
        at(28.6, -17.8)
        assertEquals(LastPlace(Place(29, -18), "Atlantic/Canary"), runtime.place)
        locale.tell()
        runCurrent()
        at(10.0, 10.0)
        assertEquals("the clock setting alone asks nothing", Place(29, -18), runtime.place?.place)
    }

    /** No fix, half a place, one off the globe and the empty 0, 0 are no places. */
    @Test
    fun itWaitsForARealPlace() = runTest {
        start()
        ride(RidePhase.RECORDING)
        link.send(DataType.Type.LOCATION, StreamSample.Searching)
        at(null, null)
        at(49.8, null)
        at(200.0, 24.0)
        at(0.0, 0.0)
        assertNull(runtime.place)
        at(0.2, 24.0)
        assertEquals(Place(0, 24), runtime.place?.place)
    }

    /** A rider whose app does not go by the sun is never asked where they are. */
    @Test
    fun nothingIsKeptWithoutARideOrWithoutTheSun() = runTest {
        start()
        at(49.8, 24.0)
        ride(RidePhase.RECORDING)
        for (other in listOf(
            AppSettings(nightMode = NightMode.LIGHT),
            AppSettings(nightMode = NightMode.DARK),
            AppSettings(nightIdle = NightIdle.LIGHT),
            AppSettings(nightIdle = NightIdle.DARK),
        )) {
            app.value = other
            runCurrent()
            at(49.8, 24.0)
            assertNull("$other", runtime.place)
        }
        app.value = AppSettings()
        runCurrent()
        at(49.8, 24.0)
        assertEquals(Place(50, 24), runtime.place?.place)
    }
}

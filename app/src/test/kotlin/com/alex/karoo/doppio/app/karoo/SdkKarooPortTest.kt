package com.alex.karoo.doppio.app.karoo

import android.content.ComponentName
import android.os.DeadObjectException
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.core.values.ZoneLimits
import com.alex.karoo.doppio.app.ride.RecordingLog
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.aidl.IKarooSystem
import io.hammerhead.karooext.internal.KarooSystemListener
import io.hammerhead.karooext.models.DataPoint
import io.hammerhead.karooext.models.OnNavigationState.NavigationState
import io.hammerhead.karooext.models.RideProfile
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.Symbol
import io.hammerhead.karooext.models.UserProfile
import io.hammerhead.karooext.models.UserProfile.PreferredUnit
import io.hammerhead.karooext.models.UserProfile.PreferredUnit.UnitType
import io.hammerhead.karooext.models.UserProfile.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

/** The Karoo's own data, field by field, as the plain types the app reads. */
class SdkKarooPortTest {
    private val log = RecordingLog()

    /**
     * The SDK keeps a consumer before it tells the Karoo of it, and registers all it keeps at the
     * next connection. One whose add threw has no id for its caller: kept, it would send for ever
     * beside the one that is added in its place.
     */
    @Test
    fun aConsumerThatCannotBeAddedIsNotRegisteredAtTheNextConnection() {
        val karoo = FakeKaroo(dead = true)
        val service = KarooSystemService(FakeBinding())
        service.connection().onServiceConnected(ComponentName("", ""), karoo.binder)
        var registered = 0
        val consumer = object : KarooSystemListener("a consumer") {
            override fun register(controller: IKarooSystem?) {
                registered++
                controller?.addEventConsumer(id, null, null)
            }

            override fun unregister(controller: IKarooSystem?) {
                controller?.removeEventConsumer(id)
            }
        }
        // The add's own failure, not that of the removal.
        val failure = assertThrows(DeadObjectException::class.java) { service.addOrDrop(consumer) }
        assertEquals(FakeKaroo.ADD, failure.message)
        assertEquals(1, registered)

        service.connection().onServiceConnected(ComponentName("", ""), karoo.binder)
        assertEquals(1, registered)
    }

    @Test
    fun aStreamKeepsItsWholePointAndItsStates() {
        val values = mapOf("FIELD_A_ID" to 1.5, "FIELD_B_ID" to -2.0)
        val states = mapOf(
            StreamState.Streaming(DataPoint("TYPE_A_ID", values, "a source")) to
                StreamSample.Streaming(values),
            StreamState.Searching to StreamSample.Searching,
            StreamState.Idle to StreamSample.Idle,
            StreamState.NotAvailable to StreamSample.NotAvailable,
        )
        for ((state, sample) in states) assertEquals(sample, state.toSample())
    }

    @Test
    fun bothPausesAreAPause() {
        val phases = mapOf(
            RideState.Idle to RidePhase.IDLE,
            RideState.Recording to RidePhase.RECORDING,
            RideState.Paused(auto = true) to RidePhase.PAUSED,
            RideState.Paused(auto = false) to RidePhase.PAUSED,
        )
        for ((state, phase) in phases) assertEquals("$state", phase, state.toPhase())
    }

    /** A rider who mixes units: miles with metres, and the other way round. */
    @Test
    fun eachUnitAndEachZoneCountComesFromItsOwnField() {
        val miles = profile(UnitType.IMPERIAL, UnitType.METRIC, hr = 5, power = 7)
        assertEquals(
            ProfileSnapshot(
                UnitPrefs(distance = UnitSystem.IMPERIAL, elevation = UnitSystem.METRIC),
                ZoneCounts(hr = 5, power = 7),
                ZoneLimits(
                    hr = listOf(0..9, 10..19, 20..29, 30..39, 40..49),
                    power = List(7) { it * 50..it * 50 + 49 },
                ),
            ),
            miles.toSnapshot(),
        )
        val feet = profile(UnitType.METRIC, UnitType.IMPERIAL, hr = 0, power = 3)
        assertEquals(
            ProfileSnapshot(
                UnitPrefs(
                    distance = UnitSystem.METRIC,
                    elevation = UnitSystem.IMPERIAL,
                    temperature = UnitSystem.IMPERIAL,
                ),
                ZoneCounts(hr = 0, power = 3),
                ZoneLimits(hr = emptyList(), power = listOf(0..49, 50..99, 100..149)),
            ),
            feet.toSnapshot(),
        )
    }

    /** °F with metres: the temperature has a unit of its own in the profile (KE-240). */
    @Test
    fun theTemperatureHasItsOwnUnit() {
        val metric = profile(UnitType.METRIC, UnitType.METRIC, hr = 0, power = 0)
        val fahrenheit = metric.copy(
            preferredUnit = metric.preferredUnit.copy(temperature = UnitType.IMPERIAL),
        )
        val units = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC, UnitSystem.IMPERIAL)
        assertEquals(units, fahrenheit.toSnapshot().units)
    }

    /** The profile's text holds the pairs (100, 6), (150, -2.5) and (200, 5). */
    @Test
    fun aRouteKeepsItsLengthItsDirectionItsPoisAndItsProfile() {
        for (reversed in listOf(false, true)) {
            assertEquals(
                NavSnapshot(
                    kind = NavKind.ROUTE,
                    routeDistanceM = 80_000.0,
                    reversed = reversed,
                    poiDistancesM = listOf(12_000.0, 32_600.0, 58_000.0),
                    routeElevation = listOf(100.0 to 6.0, 150.0 to -2.5, 200.0 to 5.0),
                    target = route(reversed).routePolyline.hashCode(),
                ),
                route(reversed).toSnapshot(log),
            )
        }
        assertTrue(route(reversed = false).copy(breadcrumb = true).toSnapshot(log).breadcrumb)
        assertEquals(emptyList<String>(), log.lines)
    }

    /** The route runs 20 km east; the way back ends 15 km along it. */
    @Test
    fun offTheRouteItKeepsItsPoisAndSaysWhereTheWayBackMeetsIt() {
        val pois = RoutePois()
        val on = route(reversed = false).copy(
            routePolyline = "???owH?oh\\",
            routeDistance = 20_000.0,
        )
        val onRoute = on.toSnapshot(log, pois)
        assertEquals(null, onRoute.wayBack)
        val off = on.copy(
            rejoinPolyline = "_|BokX~{B_|B",
            rejoinDistance = 3_100.0,
            pois = listOf(poi("a", listOf(1.0))),
        ).toSnapshot(log, pois)
        assertEquals(onRoute.poiDistancesM, off.poiDistancesM)
        assertEquals(15_000.0, off.wayBack?.endsM?.single() ?: 0.0, 50.0)
        assertTrue(off.leadsWhere(onRoute))
    }

    /** Only the end counts: the way there changes at each wrong turn. */
    @Test
    fun anotherRouteAndAnotherPlaceAreOtherNavigations() {
        val one = route(reversed = false)
        val other = one.copy(routePolyline = "???owH?oh\\").toSnapshot(log)
        assertFalse(other.leadsWhere(one.toSnapshot(log)))
        val place = NavigationState.NavigatingToDestination(
            Symbol.POI(id = "d", lat = 1.0, lng = 2.0),
            polyline = "a text",
        )
        val rerouted = place.copy(polyline = "another text").toSnapshot(log)
        assertTrue(rerouted.leadsWhere(place.toSnapshot(log)))
        val next = place.copy(destination = Symbol.POI(id = "d", lat = 1.0, lng = 3.0))
        assertFalse(next.toSnapshot(log).leadsWhere(place.toSnapshot(log)))
    }

    @Test
    fun noNavigationAndADestinationHaveNothingOfARoute() {
        assertEquals(
            NavSnapshot(NavKind.IDLE, null, false, emptyList()),
            NavigationState.Idle.toSnapshot(log),
        )
        val destination = NavigationState.NavigatingToDestination(
            Symbol.POI(id = "d", lat = 1.0, lng = 2.0),
            polyline = "a text",
        )
        val target = (1.0 to 2.0).hashCode()
        val place = NavSnapshot(NavKind.DESTINATION, null, false, emptyList(), target = target)
        assertEquals(place, destination.toSnapshot(log))
        // The Karoo sends the way first and its profile a moment later.
        val profile = listOf(0.0 to 6.0, 4_200.0 to 31.5)
        assertEquals(
            place.copy(routeElevation = profile),
            destination.copy(elevationPolyline = "a text").toSnapshot(log) { text ->
                if (text == null) emptyList() else profile
            },
        )
        assertEquals(place, destination.toSnapshot(log) { throw IllegalStateException("bad") })
    }

    /** The route stays loaded, so no field says that there is none. */
    @Test
    fun aProfileThatCannotBeDecodedLeavesTheRouteWithoutOne() {
        val route = route(reversed = false)
        val nav = route.toSnapshot(log) { throw IllegalStateException("bad") }
        assertEquals(route.toSnapshot(log).copy(routeElevation = emptyList()), nav)
        assertEquals(listOf("E nav.profile"), log.lines)
    }

    @Test
    fun aPageGivesTheSizesOfAllItsElementsAndOfEachType() {
        val page = RideProfile.Page(
            mapPage = false,
            elements = listOf(
                RideProfile.Page.Element("TYPE_A_ID", 60 to 15),
                RideProfile.Page.Element("TYPE_B_ID", 30 to 15),
                RideProfile.Page.Element("TYPE_A_ID", 30 to 20),
            ),
        )
        assertEquals(
            PageSnapshot(
                all = listOf(60 to 15, 30 to 15, 30 to 20),
                ofType = mapOf(
                    "TYPE_A_ID" to listOf(60 to 15, 30 to 20),
                    "TYPE_B_ID" to listOf(30 to 15),
                ),
            ),
            page.toSnapshot(),
        )
        assertTrue(page.copy(mapPage = true).toSnapshot().map)
    }

    private fun profile(distance: UnitType, elevation: UnitType, hr: Int, power: Int) = UserProfile(
        weight = 70f,
        preferredUnit = PreferredUnit(
            distance, elevation, temperature = elevation, weight = elevation,
        ),
        maxHr = 190,
        restingHr = 50,
        heartRateZones = List(hr) { Zone(it * 10, it * 10 + 9) },
        ftp = 250,
        powerZones = List(power) { Zone(it * 50, it * 50 + 49) },
    )

    private fun poi(id: String, distancesM: List<Double>) =
        Symbol.POI(id, lat = 1.0, lng = 2.0, distancesAlongRoute = distancesM)

    private fun route(reversed: Boolean) = NavigationState.NavigatingRoute(
        routePolyline = "a text",
        routeDistance = 80_000.0,
        routeElevationPolyline = "_|BcBn}@Sg^hD",
        rejoinPolyline = null,
        rejoinDistance = 1_234.0,
        name = "a route",
        reversed = reversed,
        breadcrumb = false,
        pois = listOf(
            poi("a", listOf(58_000.0, 12_000.0)),
            poi("b", listOf(32_600.0)),
        ),
    )
}

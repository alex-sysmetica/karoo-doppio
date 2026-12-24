package com.alex.karoo.doppio.app.karoo

import android.content.ComponentName
import android.content.ContextWrapper
import android.content.ServiceConnection
import android.os.Bundle
import android.os.DeadObjectException
import android.os.IBinder
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.ride.RecordingLog
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.aidl.IHandler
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
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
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
        val service = KarooSystemService(PackageContext())
        val connection = service.connection()
        connection.onServiceConnected(ComponentName("", ""), DeadKaroo.binder)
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
        assertEquals(ADD, failure.message)
        assertEquals(1, registered)

        connection.onServiceConnected(ComponentName("", ""), DeadKaroo.binder)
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
            ),
            miles.toSnapshot(),
        )
        val feet = profile(UnitType.METRIC, UnitType.IMPERIAL, hr = 0, power = 3)
        assertEquals(
            ProfileSnapshot(
                UnitPrefs(distance = UnitSystem.METRIC, elevation = UnitSystem.IMPERIAL),
                ZoneCounts(hr = 0, power = 3),
            ),
            feet.toSnapshot(),
        )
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
                ),
                route(reversed).toSnapshot(log),
            )
        }
        assertEquals(emptyList<String>(), log.lines)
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
        assertEquals(
            NavSnapshot(NavKind.DESTINATION, null, false, emptyList()),
            destination.toSnapshot(log),
        )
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

    private class PackageContext : ContextWrapper(null) {
        override fun getPackageName(): String = "com.alex.karoo.doppio"
    }

    /** The Karoo's service, dead since the connection: the SDK does not know it yet. */
    private object DeadKaroo : IKarooSystem {
        val binder = Proxy.newProxyInstance(
            IBinder::class.java.classLoader, arrayOf(IBinder::class.java),
        ) { _, method, _ -> if (method.name == "queryLocalInterface") this else null } as IBinder

        override fun asBinder(): IBinder = binder

        override fun libVersion(): String = "1.1.9"

        override fun info(): Bundle? = null

        override fun dispatchEffect(bundle: Bundle?) = throw DeadObjectException()

        override fun addEventConsumer(id: String?, bundle: Bundle?, handler: IHandler?) =
            throw object : DeadObjectException() {
                override val message = ADD
            }

        override fun removeEventConsumer(id: String?) = throw DeadObjectException()
    }

    private companion object {
        const val ADD = "add"

        /** What Android tells of the service. The SDK keeps it to itself. */
        fun KarooSystemService.connection(): ServiceConnection =
            KarooSystemService::class.java.getDeclaredField("serviceConnection")
                .apply { isAccessible = true }.get(this) as ServiceConnection
    }
}

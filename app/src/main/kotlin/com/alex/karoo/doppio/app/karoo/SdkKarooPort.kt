package com.alex.karoo.doppio.app.karoo

import android.content.Context
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.ride.RideLog
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.ActiveRidePage
import io.hammerhead.karooext.models.OnNavigationState
import io.hammerhead.karooext.models.OnNavigationState.NavigationState
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.RideProfile
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.UserProfile
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * The port over the Karoo's system service: the only class that reads data from it. It turns
 * each event of the Karoo into a plain type of `:app-core`, so nothing above it sees the SDK.
 *
 * It adds every consumer with both end callbacks: after an error or a completion the service
 * has removed the consumer, and `onEnd` says so. The callbacks run on a binder thread and only
 * map the event and hand it over. A navigation state is mapped on a thread of the port's own:
 * its route profile is decoded there, so the Karoo never waits for it.
 */
class SdkKarooPort(context: Context, private val log: RideLog) : KarooPort {
    /** The Karoo's system service: for the update notices, the Control Center cards, the bell. */
    val service = KarooSystemService(context)

    /** One thread, so the navigation states keep their order. Started by the first one. */
    private val navMapper: Executor = Executors.newSingleThreadExecutor { work ->
        Thread(work, "karoo-nav").apply { isDaemon = true }
    }

    override fun connect(onState: (Boolean) -> Unit) = service.connect(onState)

    override fun disconnect() = service.disconnect()

    override fun stream(
        typeId: String,
        onSample: (StreamSample) -> Unit,
        onEnd: (String?) -> Unit,
    ): String = service.addConsumer<OnStreamState>(
        OnStreamState.StartStreaming(typeId),
        onError = { onEnd(it) },
        onComplete = { onEnd(null) },
    ) { onSample(it.state.toSample()) }

    override fun events(
        kind: EventKind,
        onEvent: (PortEvent) -> Unit,
        onEnd: (String?) -> Unit,
    ): String {
        val onError = { msg: String -> onEnd(msg) }
        val onComplete = { onEnd(null) }
        return when (kind) {
            EventKind.RIDE -> service.addConsumer<RideState>(onError, onComplete) {
                onEvent(PortEvent.Ride(it.toPhase()))
            }
            EventKind.PROFILE -> service.addConsumer<UserProfile>(onError, onComplete) {
                onEvent(PortEvent.Profile(it.toSnapshot()))
            }
            EventKind.NAV -> service.addConsumer<OnNavigationState>(onError, onComplete) {
                navMapper.execute { onEvent(PortEvent.Nav(it.state.toSnapshot(log))) }
            }
            EventKind.PAGE -> service.addConsumer<ActiveRidePage>(onError, onComplete) {
                onEvent(PortEvent.Page(it.page.toSnapshot()))
            }
        }
    }

    override fun remove(consumerId: String) = service.removeConsumer(consumerId)
}

/** `Streaming` keeps the data point's whole map: a value is read by its key, never alone. */
internal fun StreamState.toSample(): StreamSample = when (this) {
    is StreamState.Streaming -> StreamSample.Streaming(dataPoint.values)
    StreamState.Searching -> StreamSample.Searching
    StreamState.Idle -> StreamSample.Idle
    StreamState.NotAvailable -> StreamSample.NotAvailable
}

/** A pause is a pause, by the rider or by auto-pause. */
internal fun RideState.toPhase(): RidePhase = when (this) {
    RideState.Idle -> RidePhase.IDLE
    RideState.Recording -> RidePhase.RECORDING
    is RideState.Paused -> RidePhase.PAUSED
}

/** Speed follows the distance unit: the profile has no unit of its own for it. */
internal fun UserProfile.toSnapshot() = ProfileSnapshot(
    units = UnitPrefs(
        distance = preferredUnit.distance.toSystem(),
        elevation = preferredUnit.elevation.toSystem(),
    ),
    zones = ZoneCounts(hr = heartRateZones.size, power = powerZones.size),
)

private fun UserProfile.PreferredUnit.UnitType.toSystem(): UnitSystem = when (this) {
    UserProfile.PreferredUnit.UnitType.METRIC -> UnitSystem.METRIC
    UserProfile.PreferredUnit.UnitType.IMPERIAL -> UnitSystem.IMPERIAL
}

/**
 * Only a route has POIs and a profile. A destination has neither, nor a route distance.
 *
 * A profile that [decode] fails on is written to [log] and left out: the route stays loaded, and
 * only the ascent and the descent to a POI have no number. On the port's own thread the failure
 * would end the process, again and again while that route is loaded.
 */
internal fun NavigationState.toSnapshot(
    log: RideLog,
    decode: (String?) -> List<Pair<Double, Double>> = ElevationProfile::decode,
): NavSnapshot = when (this) {
    NavigationState.Idle -> NavSnapshot(NavKind.IDLE, null, false, emptyList())
    is NavigationState.NavigatingRoute -> NavSnapshot(
        kind = NavKind.ROUTE,
        routeDistanceM = routeDistance,
        reversed = reversed,
        poiDistancesM = PoiDistances.along(pois.map { it.distancesAlongRoute }),
        routeElevation = try {
            decode(routeElevationPolyline)
        } catch (e: Exception) {
            log.e("nav.profile", e)
            emptyList()
        },
    )
    is NavigationState.NavigatingToDestination ->
        NavSnapshot(NavKind.DESTINATION, null, false, emptyList())
}

/** The grid sizes of the page's elements, and of each data type's elements, by its full id. */
internal fun RideProfile.Page.toSnapshot() = PageSnapshot(
    all = elements.map { it.gridSize },
    ofType = elements.groupBy({ it.dataTypeId }, { it.gridSize }),
)

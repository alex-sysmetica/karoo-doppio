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
import com.alex.karoo.doppio.app.core.values.ZoneLimits
import com.alex.karoo.doppio.app.ride.RideLog
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.aidl.IKarooSystem
import io.hammerhead.karooext.internal.KarooSystemListener
import io.hammerhead.karooext.internal.bundleWithSerializable
import io.hammerhead.karooext.internal.createConsumer
import io.hammerhead.karooext.models.ActiveRidePage
import io.hammerhead.karooext.models.ActiveRideProfile
import io.hammerhead.karooext.models.KarooEvent
import io.hammerhead.karooext.models.KarooEventParams
import io.hammerhead.karooext.models.Lap
import io.hammerhead.karooext.models.OnNavigationState
import io.hammerhead.karooext.models.OnNavigationState.NavigationState
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.RideProfile
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.UserProfile
import java.util.UUID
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

    /** Only touched on [navMapper]'s thread. */
    private val routePois = RoutePois()

    override fun connect(onState: (Boolean) -> Unit) = service.connect(onState)

    override fun disconnect() = service.disconnect()

    override fun stream(
        typeId: String,
        onSample: (StreamSample) -> Unit,
        onEnd: (String?) -> Unit,
    ): String = add<OnStreamState>(OnStreamState.StartStreaming(typeId), onEnd) {
        onSample(it.state.toSample())
    }

    override fun events(
        kind: EventKind,
        onEvent: (PortEvent) -> Unit,
        onEnd: (String?) -> Unit,
    ): String = when (kind) {
        EventKind.RIDE -> add<RideState>(RideState.Params, onEnd) {
            onEvent(PortEvent.Ride(it.toPhase()))
        }
        EventKind.PROFILE -> add<UserProfile>(UserProfile.Params, onEnd) {
            onEvent(PortEvent.Profile(it.toSnapshot()))
        }
        EventKind.NAV -> add<OnNavigationState>(OnNavigationState.Params, onEnd) {
            navMapper.execute { onEvent(PortEvent.Nav(it.state.toSnapshot(log, routePois))) }
        }
        EventKind.PAGE -> add<ActiveRidePage>(ActiveRidePage.Params, onEnd) {
            onEvent(PortEvent.Page(it.page.toSnapshot()))
        }
        EventKind.PAGES -> add<ActiveRideProfile>(ActiveRideProfile.Params, onEnd) { active ->
            onEvent(PortEvent.Pages(ToldPages(active.profile.pages.map { it.toSnapshot() })))
        }
        EventKind.LAP -> add<Lap>(Lap.Params, onEnd) { onEvent(PortEvent.Lap) }
    }

    override fun remove(consumerId: String) = service.removeConsumer(consumerId)

    /**
     * The SDK's own `addConsumer` with an id that is known before the add: that one makes the id
     * itself and gives it back only when the add worked, so [addOrDrop] could not take it.
     */
    private inline fun <reified T : KarooEvent> add(
        params: KarooEventParams,
        noinline onEnd: (String?) -> Unit,
        noinline onEvent: (T) -> Unit,
    ): String {
        val id = UUID.randomUUID().toString()
        val ended = { msg: String? ->
            onEnd(msg)
            service.removeConsumer(id)
        }
        val handler = createConsumer<T>(onEvent, { ended(it) }, { ended(null) })
        return service.addOrDrop(
            object : KarooSystemListener(id) {
                override fun register(controller: IKarooSystem?) {
                    controller?.addEventConsumer(
                        id, params.bundleWithSerializable(service.packageName), handler,
                    )
                }

                override fun unregister(controller: IKarooSystem?) {
                    controller?.removeEventConsumer(id)
                }
            },
        )
    }
}

/**
 * Adds [listener], and removes it again when that throws. The SDK keeps a consumer before it tells
 * the Karoo of it, which fails while the Karoo's service has just died, and registers all it keeps
 * at the next connection: the one that failed would then send beside the one added in its place.
 */
internal fun KarooSystemService.addOrDrop(listener: KarooSystemListener): String = try {
    addConsumer(listener)
} catch (failure: Exception) {
    // The SDK forgets it first and tells the Karoo then, which fails for the same reason.
    try {
        removeConsumer(listener.id)
    } catch (removal: Exception) {
        failure.addSuppressed(removal)
    }
    throw failure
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
        temperature = preferredUnit.temperature.toSystem(),
    ),
    zones = ZoneCounts(hr = heartRateZones.size, power = powerZones.size),
    limits = ZoneLimits(
        hr = heartRateZones.map { it.min..it.max },
        power = powerZones.map { it.min..it.max },
    ),
)

private fun UserProfile.PreferredUnit.UnitType.toSystem(): UnitSystem = when (this) {
    UserProfile.PreferredUnit.UnitType.METRIC -> UnitSystem.METRIC
    UserProfile.PreferredUnit.UnitType.IMPERIAL -> UnitSystem.IMPERIAL
}

/**
 * Only a route has POIs and a length. A destination has the profile of the way there.
 *
 * A profile that [decode] fails on is written to [log] and left out: the route stays loaded, and
 * only the ascent and the descent to a POI have no number. On the port's own thread the failure
 * would end the process, again and again while that route is loaded.
 *
 * [routePois] remembers the route's own POIs from one state to the next.
 */
internal fun NavigationState.toSnapshot(
    log: RideLog,
    routePois: RoutePois = RoutePois(),
    decode: (String?) -> List<Pair<Double, Double>> = ElevationProfile::decode,
): NavSnapshot = when (this) {
    NavigationState.Idle -> NavSnapshot(NavKind.IDLE, null, false, emptyList())
    is NavigationState.NavigatingRoute -> NavSnapshot(
        kind = NavKind.ROUTE,
        routeDistanceM = routeDistance,
        reversed = reversed,
        poiDistancesM = routePois.of(
            route = routePolyline,
            listed = PoiDistances.along(pois.map { it.distancesAlongRoute }),
            leadsBack = rejoinPolyline != null,
        ),
        routeElevation = profileOf(routeElevationPolyline, log, decode),
        wayBack = RejoinPoint.along(routePolyline, routeDistance, rejoinPolyline),
        target = routePolyline.hashCode(),
        breadcrumb = breadcrumb,
    )
    is NavigationState.NavigatingToDestination -> NavSnapshot(
        kind = NavKind.DESTINATION,
        routeDistanceM = null,
        reversed = false,
        poiDistancesM = emptyList(),
        routeElevation = profileOf(elevationPolyline, log, decode),
        target = (destination.lat to destination.lng).hashCode(),
    )
}

private fun profileOf(
    text: String?,
    log: RideLog,
    decode: (String?) -> List<Pair<Double, Double>>,
): List<Pair<Double, Double>> = try {
    decode(text)
} catch (e: Exception) {
    log.e("nav.profile", e)
    emptyList()
}

/** The grid sizes of the page's elements, and of each data type's elements, by its full id. */
internal fun RideProfile.Page.toSnapshot() = PageSnapshot(
    all = elements.map { it.gridSize },
    ofType = elements.groupBy({ it.dataTypeId }, { it.gridSize }),
    map = mapPage,
)

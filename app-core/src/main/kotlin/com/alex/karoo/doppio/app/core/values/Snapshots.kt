package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.ZoneKind

// The Karoo's state as plain types, so `:app-core` never sees an SDK class.

/**
 * A stream's state. [Streaming.values] is the data point's map, keyed by field id string.
 *
 * [Idle] is the Karoo's own word: the stream is there and has no point to give. [Lost] is the
 * link's: the stream ended, or the Karoo's service went away, so nobody knows what the value is.
 */
sealed interface StreamSample {
    data class Streaming(val values: Map<String, Double>) : StreamSample

    data object Searching : StreamSample

    data object Idle : StreamSample

    data object NotAvailable : StreamSample

    data object Lost : StreamSample
}

/** The rider's units. Speed follows [distance]. [temperature]: °C or °F. */
data class UnitPrefs(
    val distance: UnitSystem,
    val elevation: UnitSystem,
    val temperature: UnitSystem = UnitSystem.METRIC,
)

enum class UnitSystem { METRIC, IMPERIAL }

/** How many heart-rate and power zones the profile has. 0 = no zones in the profile. */
data class ZoneCounts(val hr: Int, val power: Int)

/**
 * The limits of the rider's zones, the first zone first (KE-206): the lowest and the highest whole
 * number of each, both in the zone. They are the rider's own data: [toString] counts them, so a log
 * that prints a profile says nothing of them.
 */
data class ZoneLimits(val hr: List<IntRange>, val power: List<IntRange>) {
    fun of(kind: ZoneKind): List<IntRange> = when (kind) {
        ZoneKind.HR -> hr
        ZoneKind.POWER -> power
    }

    override fun toString(): String = "ZoneLimits(hr=${hr.size}, power=${power.size})"

    companion object {
        val NONE = ZoneLimits(emptyList(), emptyList())
    }
}

/** What Doppio keeps of the Karoo's user profile. */
data class ProfileSnapshot(
    val units: UnitPrefs,
    val zones: ZoneCounts,
    val limits: ZoneLimits = ZoneLimits.NONE,
)

/** The ride state. */
enum class RidePhase { IDLE, RECORDING, PAUSED }

/**
 * What Doppio keeps of the navigation state. [poiDistancesM] holds the distances of the points
 * of interest along the route, sorted. [routeElevation] is the route's profile: pairs of the
 * distance along the route and the elevation there, both in m, sorted by distance. It is empty
 * without a route profile. [wayBack] is there while the Karoo leads the rider back to the route;
 * `null` on the route, and when nobody knows where that way ends.
 *
 * [target] tells one route or one destination from another, and says nothing of where it is. A new
 * way to the same one does not change it.
 *
 * On the way to a destination [routeElevation] is the profile of that way, and [onTheWay] says that
 * the rider chose the destination while a route was loaded ([after]).
 *
 * [breadcrumb]: the rider follows the route's line with the turn-by-turn directions switched off.
 * The Karoo then works out no way back to it.
 */
data class NavSnapshot(
    val kind: NavKind,
    val routeDistanceM: Double?,
    val reversed: Boolean,
    val poiDistancesM: List<Double>,
    val routeElevation: List<Pair<Double, Double>> = emptyList(),
    val wayBack: WayBack? = null,
    val onTheWay: Boolean = false,
    val target: Int = 0,
    val breadcrumb: Boolean = false,
) {
    /**
     * Whether the rider navigates the same route in the same direction, or to the same destination,
     * as in [other].
     */
    fun leadsWhere(other: NavSnapshot): Boolean =
        kind == other.kind && target == other.target && reversed == other.reversed

    /**
     * This state, coming after [before]. A place that is chosen, or shared from the phone, while a
     * route is loaded takes the route's place without a pause, and the Karoo does not say that
     * there was one. It is a point on the way, and so is the next one after it.
     */
    fun after(before: NavSnapshot): NavSnapshot = copy(
        onTheWay = kind == NavKind.DESTINATION && (before.kind == NavKind.ROUTE || before.onTheWay),
    )

    /**
     * The way back to a route: [lengthM] long from where the Karoo worked it out. [endsM]: the
     * distances along the route, in m, of the place where it ends, sorted. There is one for each
     * time the route passes that place.
     */
    data class WayBack(val lengthM: Double, val endsM: List<Double>)
}

/** Only [ROUTE] has points of interest. */
enum class NavKind { IDLE, ROUTE, DESTINATION }

/**
 * A ride page, as the sizes of its elements in columns and rows of the page's grid: of [all], and
 * of those of each data type id ([ofType]). [map]: the page has a map, which is one of its
 * elements.
 */
data class PageSnapshot(
    val all: List<Pair<Int, Int>>,
    val ofType: Map<String, List<Pair<Int, Int>>>,
    val map: Boolean = false,
)
